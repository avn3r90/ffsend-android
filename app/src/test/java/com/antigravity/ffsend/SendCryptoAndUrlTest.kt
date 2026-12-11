package com.antigravity.ffsend

import com.antigravity.ffsend.api.SendApiClient
import com.antigravity.ffsend.api.SendUrlParser
import com.antigravity.ffsend.crypto.Base64Url
import com.antigravity.ffsend.crypto.EceStreamCrypto
import com.antigravity.ffsend.crypto.SendCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException
import kotlin.random.Random

class SendCryptoAndUrlTest {

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    @Test
    fun base64UrlRoundtripAndStandardCompat() {
        val raw = byteArrayOf(0, -1, 16, 32, -64, -128, 127, 63)
        val encoded = Base64Url.encode(raw)
        assertTrue(!encoded.contains('='))
        assertTrue(!encoded.contains('+'))
        assertTrue(!encoded.contains('/'))
        assertArrayEquals(raw, Base64Url.decode(encoded))
        // Standard base64 with padding should also decode cleanly
        val std = java.util.Base64.getEncoder().encodeToString(raw)
        assertArrayEquals(raw, Base64Url.decode(std))
    }

    @Test
    fun hkdfSha256Rfc5869TestVector1() {
        // RFC 5869 Appendix A.1
        val ikm = hexToBytes("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b")
        val salt = hexToBytes("000102030405060708090a0b0c")
        val info = hexToBytes("f0f1f2f3f4f5f6f7f8f9")
        val expected = hexToBytes(
            "3cb25f25faacd57a90434f64d0362f2a" +
                "2d2d0a90cf1a5a4c5db02d56ecc4c5bf" +
                "34007208d5b887185865"
        )
        val actual = SendCrypto.hkdfSha256(ikm = ikm, salt = salt, info = info, length = 42)
        assertArrayEquals(expected, actual)
    }

    @Test
    fun pbkdf2HmacSha256MatchesJavaReference() {
        val password = "secret-password-ąęć".toByteArray(Charsets.UTF_8)
        val salt = "https://send.vis.ee/download/abc123/#key".toByteArray(Charsets.UTF_8)
        val custom = SendCrypto.pbkdf2HmacSha256(password, salt, iterations = 100, length = 64)

        val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = javax.crypto.spec.PBEKeySpec(
            String(password, Charsets.UTF_8).toCharArray(),
            salt,
            100,
            64 * 8
        )
        val reference = factory.generateSecret(spec).encoded
        assertArrayEquals(reference, custom)
    }

    @Test
    fun metadataEncryptDecryptRoundtrip() {
        val keySet = SendCrypto.KeySet.generate()
        val json = """{"name":"dokument.pdf","type":"application/pdf","size":12345}"""
        val encrypted = SendCrypto.encryptMetadata(json, keySet.metaKey)
        val decrypted = SendCrypto.decryptMetadata(encrypted, keySet.metaKey)
        assertEquals(json, decrypted)
    }

    @Test
    fun eceStreamingRoundtripVariousSizes() {
        val secret = SendCrypto.generateSecret()
        val sizes = listOf(0, 1, 128, 65518, 65519, 65520, 65519 * 2, 200_000)
        for (size in sizes) {
            val plain = ByteArray(size).also { Random(size).nextBytes(it) }
            val cipherOut = ByteArrayOutputStream()

            EceStreamCrypto.encryptStreaming(
                input = ByteArrayInputStream(plain),
                plaintextLength = size.toLong(),
                ikm = secret,
                onHeader = { cipherOut.write(it) },
                onRecord = { chunk, _ -> cipherOut.write(chunk) }
            )

            val encrypted = cipherOut.toByteArray()
            assertEquals(
                "Encrypted size mismatch for plain size $size",
                EceStreamCrypto.encryptedSize(size.toLong()),
                encrypted.size.toLong()
            )

            val decryptedOut = ByteArrayOutputStream()
            val decryptedLen = EceStreamCrypto.decryptStreaming(
                input = ByteArrayInputStream(encrypted),
                output = decryptedOut,
                ikm = secret
            )
            assertEquals(size.toLong(), decryptedLen)
            assertArrayEquals("Roundtrip failed for size $size", plain, decryptedOut.toByteArray())
        }
    }

    @Test
    fun eceWrongSecretFailsDecryption() {
        val secret1 = SendCrypto.generateSecret()
        val secret2 = SendCrypto.generateSecret()
        val plain = "Tajne dane testowe".toByteArray()
        val cipherOut = ByteArrayOutputStream()
        EceStreamCrypto.encryptStreaming(
            input = ByteArrayInputStream(plain),
            plaintextLength = plain.size.toLong(),
            ikm = secret1,
            onHeader = { cipherOut.write(it) },
            onRecord = { chunk, _ -> cipherOut.write(chunk) }
        )
        try {
            EceStreamCrypto.decryptStreaming(
                input = ByteArrayInputStream(cipherOut.toByteArray()),
                output = ByteArrayOutputStream(),
                ikm = secret2
            )
            fail("Expected decryption with wrong secret to fail")
        } catch (_: GeneralSecurityException) {
            // Expected AEADBadTagException
        }
    }

    @Test
    fun urlParserHandlesCanonicalAndNoSlashUrls() {
        val secret = Base64Url.encode(ByteArray(16) { (it + 1).toByte() })
        val parsed = SendUrlParser.parse("https://send.vis.ee/download/a1b2c3d4e5f6/#$secret")
        assertEquals("https://send.vis.ee", parsed.hostUrl)
        assertEquals("a1b2c3d4e5f6", parsed.fileId)
        assertEquals("https://send.vis.ee/download/a1b2c3d4e5f6/#$secret", parsed.canonicalShareUrl)
        assertEquals("https://send.vis.ee/download/a1b2c3d4e5f6#$secret", parsed.alternateShareUrl)
        assertEquals("wss://send.vis.ee/api/ws", SendUrlParser.buildWsUrl(parsed.hostUrl))
        assertEquals("ws://localhost:1443/api/ws", SendUrlParser.buildWsUrl("http://localhost:1443"))
    }

    @Test
    fun extractLinkAndPasswordFromMixedShareText() {
        val text = """
            Plik: dokument.pdf
            Link: https://custom.send.example.org/download/a1b2c3d4e5f6/#AbCdEfGhIjKlMnOpQrStUg
            Hasło: TajneHaslo!99
        """.trimIndent()
        val extracted = SendUrlParser.extractLinkAndPassword(text)
        assertTrue(extracted != null)
        assertEquals("https://custom.send.example.org/download/a1b2c3d4e5f6/#AbCdEfGhIjKlMnOpQrStUg", extracted!!.url)
        assertEquals("TajneHaslo!99", extracted.password)
        assertTrue(SendUrlParser.isSendDownloadUrl(extracted.url))
        assertTrue(!SendUrlParser.isSendDownloadUrl("https://send.vis.ee/"))
    }

    @Test
    fun sendInstancesMarkdownParserExtractsRows() {
        val sample = """
            <img alt="" src="..."> https://send.vis.ee | 2.5GiB | 3 days | 10 | [maintainer](...) | Netherlands 🇳🇱 | v3 | up
            <img alt="" src="..."> https://send.cyberjake.xyz | 10GiB | 30 days | 100 | [contact](...) | United States 🇺🇸 | v3 | up
        """.trimIndent()
        val rows = SendApiClient.parseSendInstancesMarkdown(sample)
        assertEquals(2, rows.size)
        assertEquals("https://send.vis.ee", rows[0].url)
        assertEquals(10, rows[0].dlLimit)
        assertEquals("https://send.cyberjake.xyz", rows[1].url)
        assertEquals(100, rows[1].dlLimit)
    }
}
