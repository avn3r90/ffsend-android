package com.antigravity.ffsend.crypto

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * RFC 8188 / Send v3 Encrypted Content-Encoding (aes128gcm) streaming cipher.
 * Header format (21 bytes): salt (16B) || recordSize (4B big-endian) || keyIdLen (1B = 0).
 */
object EceStreamCrypto {

    const val DEFAULT_RECORD_SIZE = 65536
    const val HEADER_LEN = 21
    private const val SALT_LEN = 16
    private const val KEY_LEN = 16
    private const val NONCE_LEN = 12
    private const val TAG_LEN = 16
    private const val TAG_BITS = 128

    private val KEY_INFO = "Content-Encoding: aes128gcm\u0000".toByteArray(Charsets.UTF_8)
    private val NONCE_INFO = "Content-Encoding: nonce\u0000".toByteArray(Charsets.UTF_8)
    private val random = SecureRandom()

    fun encryptedSize(plaintextSize: Long, recordSize: Int = DEFAULT_RECORD_SIZE): Long {
        val chunkMeta = TAG_LEN + 1
        val chunkData = recordSize - chunkMeta
        val chunks = if (plaintextSize == 0L) 1L else (plaintextSize + chunkData - 1) / chunkData
        return HEADER_LEN + plaintextSize + chunkMeta * chunks
    }

    /**
     * Streams plaintext from [input] into ECE-encrypted frames passed to [onHeader] and [onRecord].
     * Each emitted record has size <= [recordSize] (suitable for direct binary WebSocket frames).
     */
    fun encryptStreaming(
        input: InputStream,
        plaintextLength: Long,
        ikm: ByteArray,
        recordSize: Int = DEFAULT_RECORD_SIZE,
        providedSalt: ByteArray? = null,
        onHeader: (ByteArray) -> Unit,
        onRecord: (encryptedChunk: ByteArray, plaintextBytesRead: Long) -> Unit
    ) {
        val salt = providedSalt ?: ByteArray(SALT_LEN).also { random.nextBytes(it) }
        require(salt.size == SALT_LEN) { "ECE salt must be $SALT_LEN bytes" }

        val key = SendCrypto.hkdfSha256(ikm = ikm, salt = salt, info = KEY_INFO, length = KEY_LEN)
        val baseNonce = SendCrypto.hkdfSha256(ikm = ikm, salt = salt, info = NONCE_INFO, length = NONCE_LEN)
        val keySpec = SecretKeySpec(key, "AES")

        val header = ByteArray(HEADER_LEN)
        System.arraycopy(salt, 0, header, 0, SALT_LEN)
        writeIntBE(header, SALT_LEN, recordSize)
        header[20] = 0
        onHeader(header)

        val maxChunkPlain = recordSize - TAG_LEN - 1
        val buffer = ByteArray(maxChunkPlain)
        var totalRead = 0L
        var seq = 0

        if (plaintextLength == 0L) {
            val padded = byteArrayOf(2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(TAG_BITS, deriveRecordNonce(baseNonce, 0)))
            onRecord(cipher.doFinal(padded), 0L)
            return
        }

        while (totalRead < plaintextLength) {
            val toRead = minOf(maxChunkPlain.toLong(), plaintextLength - totalRead).toInt()
            val actuallyRead = readFully(input, buffer, toRead)
            if (actuallyRead <= 0) {
                throw EOFException("Unexpected end of stream at $totalRead / $plaintextLength bytes")
            }
            totalRead += actuallyRead
            val isLast = totalRead >= plaintextLength

            val padded = if (!isLast) {
                // Non-last chunks are padded with 0x01 followed by zeros up to (rs - TAG_LEN)
                ByteArray(recordSize - TAG_LEN).also { out ->
                    System.arraycopy(buffer, 0, out, 0, actuallyRead)
                    out[actuallyRead] = 1
                }
            } else {
                // Final chunk uses single 0x02 delimiter
                ByteArray(actuallyRead + 1).also { out ->
                    System.arraycopy(buffer, 0, out, 0, actuallyRead)
                    out[actuallyRead] = 2
                }
            }

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(TAG_BITS, deriveRecordNonce(baseNonce, seq)))
            val sealed = cipher.doFinal(padded)
            onRecord(sealed, actuallyRead.toLong())
            seq++
        }
    }

    /**
     * Streams ECE-encrypted ciphertext from [input] and writes decrypted plaintext to [output].
     */
    fun decryptStreaming(
        input: InputStream,
        output: OutputStream,
        ikm: ByteArray,
        onProgress: (ciphertextBytesRead: Long) -> Unit = {}
    ): Long {
        val header = ByteArray(HEADER_LEN)
        val headerRead = readFully(input, header, HEADER_LEN)
        if (headerRead < HEADER_LEN) {
            throw IllegalStateException("Truncated ECE header ($headerRead bytes)")
        }

        val salt = header.copyOfRange(0, SALT_LEN)
        val rs = readIntBE(header, SALT_LEN)
        val idLen = header[20].toInt() and 0xFF
        if (idLen > 0) {
            val skipBuf = ByteArray(idLen)
            if (readFully(input, skipBuf, idLen) < idLen) {
                throw IllegalStateException("Truncated ECE key ID")
            }
        }
        require(rs > TAG_LEN + 1) { "Invalid ECE record size: $rs" }

        val key = SendCrypto.hkdfSha256(ikm = ikm, salt = salt, info = KEY_INFO, length = KEY_LEN)
        val baseNonce = SendCrypto.hkdfSha256(ikm = ikm, salt = salt, info = NONCE_INFO, length = NONCE_LEN)
        val keySpec = SecretKeySpec(key, "AES")

        var cipherBytesTotal = (HEADER_LEN + idLen).toLong()
        var plainBytesTotal = 0L
        var seq = 0

        var currentBuf = ByteArray(rs)
        var currentLen = readFully(input, currentBuf, rs)
        if (currentLen <= 0) {
            throw IllegalStateException("Missing ECE payload records")
        }

        while (true) {
            val nextBuf = ByteArray(rs)
            val nextLen = readFully(input, nextBuf, rs)
            val isLast = nextLen <= 0

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(TAG_BITS, deriveRecordNonce(baseNonce, seq)))
            val decrypted = cipher.doFinal(currentBuf, 0, currentLen)

            val unpaddedLen = unpadLength(decrypted, isLast)
            if (unpaddedLen > 0) {
                output.write(decrypted, 0, unpaddedLen)
                plainBytesTotal += unpaddedLen
            }

            cipherBytesTotal += currentLen
            onProgress(cipherBytesTotal)
            seq++

            if (isLast) break
            currentBuf = nextBuf
            currentLen = nextLen
        }
        output.flush()
        return plainBytesTotal
    }

    private fun unpadLength(block: ByteArray, isLast: Boolean): Int {
        var pos = block.size - 1
        while (pos >= 0 && block[pos].toInt() == 0) {
            pos--
        }
        if (pos < 0) {
            throw IllegalStateException("ECE unpadding failed: all-zero block")
        }
        val delim = block[pos].toInt() and 0xFF
        val expected = if (isLast) 2 else 1
        if (delim != expected) {
            throw IllegalStateException("ECE unpadding failed: expected delimiter $expected, got $delim")
        }
        return pos
    }

    private fun deriveRecordNonce(baseNonce: ByteArray, seq: Int): ByteArray {
        val nonce = baseNonce.copyOf()
        val m = readIntBE(nonce, NONCE_LEN - 4)
        writeIntBE(nonce, NONCE_LEN - 4, m xor seq)
        return nonce
    }

    private fun readFully(input: InputStream, buf: ByteArray, target: Int): Int {
        var offset = 0
        while (offset < target) {
            val read = input.read(buf, offset, target - offset)
            if (read == -1) break
            offset += read
        }
        return offset
    }

    private fun readIntBE(buf: ByteArray, offset: Int): Int {
        return ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)
    }

    private fun writeIntBE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }
}
