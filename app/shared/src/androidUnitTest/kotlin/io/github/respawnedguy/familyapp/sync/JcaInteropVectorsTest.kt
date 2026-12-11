package io.github.respawnedguy.familyapp.sync

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.KeyAgreement
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The same fixed vectors as BridgeTests.swift (iOS, CryptoKit). Both passing means an iPhone and an
 * Android phone agree on the ECDH secret and on every AES-GCM frame (ADR 0006).
 */
class JcaInteropVectorsTest {
    private val aPrivate = "c9afa9d845ba75166b5c215767b1d6934e50c3db36e89b127b8a622b120f6721"
    private val bSpki = "3059301306072a8648ce3d020106082a8648ce3d030107034200041ccbe91c075fc7f4f033bfa248db8fcc" +
        "d3565de94bbfb12f3c59ff46c271bf83ce4014c68811f9a21a1fdb2c0e6113e06db7ca93b7404e78dc7ccd5ca89a4ca9"
    private val shared = "874cc88baf56772eba61b4ccb240ed93d96f2345b346d0e7f9d58a3a555535d0"
    private val sealed = "007ab20a16c910ff530b3381bf4e3172a455774d960fbd461042072697"

    @Test
    fun ecdhSecretMatchesCryptoKit() {
        val params = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }
            .getParameterSpec(ECParameterSpec::class.java)
        val factory = KeyFactory.getInstance("EC")
        val a = factory.generatePrivate(ECPrivateKeySpec(BigInteger(aPrivate, 16), params))
        val b = factory.generatePublic(X509EncodedKeySpec(hex(bSpki)))
        val secret = KeyAgreement.getInstance("ECDH").run {
            init(a)
            doPhase(b, true)
            generateSecret()
        }
        assertEquals(shared, secret.toHex())
    }

    @Test
    fun aesGcmFrameMatchesCryptoKit() {
        val crypto = JcaSyncCrypto()
        val key = ByteArray(32) { it.toByte() }
        val nonce = ByteArray(12) { (100 + it).toByte() }
        val aad = "familyapp-frame-v1".encodeToByteArray()
        assertEquals(sealed, crypto.aesGcmSeal(key, nonce, "Hallo Familie".encodeToByteArray(), aad).toHex())
        assertEquals("Hallo Familie", crypto.aesGcmOpen(key, nonce, hex(sealed), aad).decodeToString())
    }

    private fun hex(text: String) = ByteArray(text.length / 2) { text.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
}
