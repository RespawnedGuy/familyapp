package io.github.respawnedguy.familyapp.sync

import platform.Foundation.NSData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The CommonCrypto half of [IosSyncCrypto] against published test vectors (FIPS 180-2, RFC 4231). */
class IosSyncCryptoTest {
    private val crypto = IosSyncCrypto(object : NativeCrypto {
        override fun newKeyAgreement(): NativeKeyAgreement = error("not used")
        override fun aesGcmSeal(key: NSData, nonce: NSData, plaintext: NSData, associatedData: NSData): NSData? = null
        override fun aesGcmOpen(key: NSData, nonce: NSData, ciphertext: NSData, associatedData: NSData): NSData? = null
    })

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    @Test
    fun sha256MatchesFips() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex(crypto.sha256("abc".encodeToByteArray())))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hex(crypto.sha256(ByteArray(0))))
    }

    @Test
    fun hmacMatchesRfc4231() {
        val mac = crypto.hmacSha256("Jefe".encodeToByteArray(), "what do ya want for nothing?".encodeToByteArray())
        assertEquals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843", hex(mac))
    }

    @Test
    fun hkdfMatchesRfc5869() {
        // RFC 5869 test case 1, through the shared hkdf() on top of the iOS HMAC.
        val ikm = ByteArray(22) { 0x0b }
        val salt = ByteArray(13) { it.toByte() }
        val info = ByteArray(10) { (0xf0 + it).toByte() }
        assertEquals(
            "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
            hex(crypto.hkdf(ikm, salt, info, 42)),
        )
    }

    @Test
    fun randomBytesAreFreshEachTime() {
        assertEquals(32, crypto.randomBytes(32).size)
        assertNotEquals(hex(crypto.randomBytes(32)), hex(crypto.randomBytes(32)))
    }
}
