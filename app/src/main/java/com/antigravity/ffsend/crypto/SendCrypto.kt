package com.antigravity.ffsend.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Core cryptographic primitives for the Send protocol (HKDF-SHA256, PBKDF2-HMAC-SHA256,
 * HMAC-SHA256 signatures, and AES-128-GCM metadata encryption).
 */
object SendCrypto {

    private const val SECRET_LEN = 16
    private const val FILE_KEY_LEN = 16
    private const val META_KEY_LEN = 16
    private const val AUTH_KEY_LEN = 64
    private const val PBKDF2_ITERATIONS = 100
    private const val GCM_TAG_BITS = 128

    private val random = SecureRandom()

    fun generateSecret(): ByteArray {
        val bytes = ByteArray(SECRET_LEN)
        random.nextBytes(bytes)
        return bytes
    }

    fun generateNonce12(): ByteArray {
        val bytes = ByteArray(12)
        random.nextBytes(bytes)
        return bytes
    }

    /**
     * RFC 5869 HKDF with HMAC-SHA256.
     */
    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray = ByteArray(0),
        info: ByteArray = ByteArray(0),
        length: Int
    ): ByteArray {
        val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
        val prk = hmacSha256(effectiveSalt, ikm)

        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1

        while (offset < length) {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(prk, "HmacSHA256"))
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()

            val toCopy = minOf(t.size, length - offset)
            System.arraycopy(t, 0, result, offset, toCopy)
            offset += toCopy
            counter++
        }
        return result
    }

    /**
     * RFC 2898 PBKDF2-HMAC-SHA256 implemented directly over HmacSHA256 for API 24+ compatibility.
     */
    fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS,
        length: Int = AUTH_KEY_LEN
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hLen = mac.macLength
        val blocks = (length + hLen - 1) / hLen
        val out = ByteArray(blocks * hLen)

        for (block in 1..blocks) {
            val intBlock = byteArrayOf(
                ((block ushr 24) and 0xFF).toByte(),
                ((block ushr 16) and 0xFF).toByte(),
                ((block ushr 8) and 0xFF).toByte(),
                (block and 0xFF).toByte()
            )
            mac.reset()
            mac.update(salt)
            mac.update(intBlock)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (i in 2..iterations) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, out, (block - 1) * hLen, hLen)
        }
        return out.copyOf(length)
    }

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun deriveFileKey(secret: ByteArray): ByteArray =
        hkdfSha256(ikm = secret, info = "encryption".toByteArray(Charsets.UTF_8), length = FILE_KEY_LEN)

    fun deriveMetaKey(secret: ByteArray): ByteArray =
        hkdfSha256(ikm = secret, info = "metadata".toByteArray(Charsets.UTF_8), length = META_KEY_LEN)

    fun deriveAuthKey(secret: ByteArray): ByteArray =
        hkdfSha256(ikm = secret, info = "authentication".toByteArray(Charsets.UTF_8), length = AUTH_KEY_LEN)

    fun derivePasswordAuthKey(password: String, shareUrl: String): ByteArray =
        pbkdf2HmacSha256(
            password = password.toByteArray(Charsets.UTF_8),
            salt = shareUrl.toByteArray(Charsets.UTF_8),
            iterations = PBKDF2_ITERATIONS,
            length = AUTH_KEY_LEN
        )

    fun signNonce(authKey: ByteArray, nonce: ByteArray): String {
        val sig = hmacSha256(authKey, nonce)
        return Base64Url.encode(sig)
    }

    fun encryptMetadata(metaJson: String, metaKey: ByteArray): String {
        val iv = ByteArray(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(metaKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val sealed = cipher.doFinal(metaJson.toByteArray(Charsets.UTF_8))
        return Base64Url.encode(sealed)
    }

    fun decryptMetadata(encryptedMetaB64: String, metaKey: ByteArray, iv: ByteArray = ByteArray(12)): String {
        val payload = Base64Url.decode(encryptedMetaB64)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(metaKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(payload)
        return String(plain, Charsets.UTF_8)
    }

    /**
     * Key bundle for a Send upload/download session.
     */
    class KeySet(
        val secret: ByteArray,
        val v2Iv: ByteArray = ByteArray(12)
    ) {
        val secretEncoded: String = Base64Url.encode(secret)
        val fileKey: ByteArray = deriveFileKey(secret)
        val metaKey: ByteArray = deriveMetaKey(secret)
        var authKey: ByteArray = deriveAuthKey(secret)
            private set

        val authKeyEncoded: String
            get() = Base64Url.encode(authKey)

        fun applyPassword(password: String, shareUrl: String) {
            authKey = derivePasswordAuthKey(password, shareUrl)
        }

        fun resetAuthKey() {
            authKey = deriveAuthKey(secret)
        }

        companion object {
            fun generate(): KeySet = KeySet(generateSecret(), generateNonce12())
        }
    }
}
