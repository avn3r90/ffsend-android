package com.antigravity.ffsend.crypto

import java.io.InputStream
import java.io.OutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Legacy Send v2 single-stream AES-128-GCM encryption/decryption.
 */
object GcmStreamCrypto {
    private const val TAG_BITS = 128

    fun encryptInputStream(input: InputStream, fileKey: ByteArray, iv: ByteArray): InputStream {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(fileKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return CipherInputStream(input, cipher)
    }

    fun decryptToStream(
        input: InputStream,
        output: OutputStream,
        fileKey: ByteArray,
        iv: ByteArray,
        onProgress: (Long) -> Unit = {}
    ): Long {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(fileKey, "AES"), GCMParameterSpec(TAG_BITS, iv))
        val buffer = ByteArray(65536)
        var total = 0L
        CipherOutputStream(output, cipher).use { cos ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                cos.write(buffer, 0, read)
                total += read
                onProgress(total)
            }
            cos.flush()
        }
        return total
    }
}
