package io.github.respawnedguy.familyapp.sync

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.Foundation.NSData
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

/**
 * The parts of [SyncCrypto] that only Swift reaches: CryptoKit's P-256 key agreement and
 * AES-256-GCM (CryptoKit has no C or Objective-C API). The iOS app implements this in
 * CryptoKitBridge.swift. Failures come back as null, never as Swift errors, so Kotlin can turn
 * them into [SyncAuthException] like on Android.
 */
interface NativeCrypto {
    fun newKeyAgreement(): NativeKeyAgreement

    /** Ciphertext with the 16-byte tag at the end, the same layout as javax.crypto. */
    fun aesGcmSeal(key: NSData, nonce: NSData, plaintext: NSData, associatedData: NSData): NSData?

    /** Null if the key is wrong or the data was changed. */
    fun aesGcmOpen(key: NSData, nonce: NSData, ciphertext: NSData, associatedData: NSData): NSData?
}

interface NativeKeyAgreement {
    /** Public key as X.509 SubjectPublicKeyInfo (DER), as Android sends it. */
    val publicKeyDer: NSData

    /** Raw ECDH secret (x coordinate, 32 bytes), as javax.crypto KeyAgreement gives it; null if the key is invalid. */
    fun agree(otherPublicKeyDer: NSData): NSData?
}

/**
 * [SyncCrypto] on iOS: random numbers, SHA-256 and HMAC from the system (Security, CommonCrypto),
 * P-256 and AES-GCM from CryptoKit through [NativeCrypto]. Same algorithms and byte layouts as
 * JcaSyncCrypto, so iPhone and Android pair and sync with each other (ADR 0006).
 */
@OptIn(ExperimentalForeignApi::class)
class IosSyncCrypto(private val native: NativeCrypto) : SyncCrypto {

    override fun randomBytes(size: Int): ByteArray {
        val out = ByteArray(size)
        if (size == 0) return out
        val status = out.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.convert(), it.addressOf(0)) }
        check(status == errSecSuccess) { "Kein sicherer Zufall verfügbar ($status)" }
        return out
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    override fun sha256(data: ByteArray): ByteArray {
        val out = UByteArray(DIGEST_BYTES)
        val d = if (data.isEmpty()) ByteArray(1) else data
        d.usePinned { dp ->
            out.usePinned { op -> CC_SHA256(dp.addressOf(0), data.size.convert(), op.addressOf(0)) }
        }
        return out.asByteArray()
    }

    override fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val out = ByteArray(DIGEST_BYTES)
        // CCHmac reads nothing for length 0, but needs valid pointers: pin one-byte stand-ins.
        val k = if (key.isEmpty()) ByteArray(1) else key
        val d = if (data.isEmpty()) ByteArray(1) else data
        k.usePinned { kp ->
            d.usePinned { dp ->
                out.usePinned { op ->
                    CCHmac(
                        kCCHmacAlgSHA256.convert(),
                        kp.addressOf(0), key.size.convert(),
                        dp.addressOf(0), data.size.convert(),
                        op.addressOf(0),
                    )
                }
            }
        }
        return out
    }

    override fun newEphemeralKey(): EphemeralKey {
        val pair = native.newKeyAgreement()
        return object : EphemeralKey {
            override val publicKey: ByteArray = pair.publicKeyDer.toByteArray()

            override fun agree(otherPublicKey: ByteArray): ByteArray =
                pair.agree(otherPublicKey.toNSData())?.toByteArray()
                    ?: throw SyncAuthException("Ungültiger Schlüssel der Gegenstelle")
        }
    }

    override fun aesGcmSeal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, associatedData: ByteArray) =
        native.aesGcmSeal(key.toNSData(), nonce.toNSData(), plaintext.toNSData(), associatedData.toNSData())
            ?.toByteArray() ?: throw SyncAuthException("Verschlüsseln fehlgeschlagen")

    override fun aesGcmOpen(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, associatedData: ByteArray) =
        native.aesGcmOpen(key.toNSData(), nonce.toNSData(), ciphertext.toNSData(), associatedData.toNSData())
            ?.toByteArray() ?: throw SyncAuthException("Falscher Schlüssel oder veränderte Daten")

    private companion object {
        const val DIGEST_BYTES = 32
    }
}
