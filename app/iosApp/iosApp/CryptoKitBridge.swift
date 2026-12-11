import CryptoKit
import Foundation
import Shared

/// P-256 key agreement and AES-256-GCM for the sync handshake (ADR 0006), through CryptoKit.
/// Same byte layouts as JcaSyncCrypto on Android: public keys as X.509 SubjectPublicKeyInfo (DER),
/// the raw ECDH x coordinate as shared secret, ciphertext followed by the 16-byte tag.
/// Every failure is nil; Kotlin (IosSyncCrypto) turns it into SyncAuthException.
final class CryptoKitBridge: NativeCrypto {
    private static let tagBytes = 16
    private static let keyBytes = 32

    func newKeyAgreement() -> NativeKeyAgreement {
        P256Agreement(key: P256.KeyAgreement.PrivateKey())
    }

    func aesGcmSeal(key: Data, nonce: Data, plaintext: Data, associatedData: Data) -> Data? {
        guard key.count == Self.keyBytes, let n = try? AES.GCM.Nonce(data: nonce),
              let box = try? AES.GCM.seal(plaintext, using: SymmetricKey(data: key), nonce: n, authenticating: associatedData)
        else { return nil }
        return box.ciphertext + box.tag
    }

    func aesGcmOpen(key: Data, nonce: Data, ciphertext: Data, associatedData: Data) -> Data? {
        guard key.count == Self.keyBytes, ciphertext.count >= Self.tagBytes,
              let n = try? AES.GCM.Nonce(data: nonce) else { return nil }
        let body = ciphertext.prefix(ciphertext.count - Self.tagBytes)
        let tag = ciphertext.suffix(Self.tagBytes)
        guard let box = try? AES.GCM.SealedBox(nonce: n, ciphertext: body, tag: tag) else { return nil }
        return try? AES.GCM.open(box, using: SymmetricKey(data: key), authenticating: associatedData)
    }
}

final class P256Agreement: NativeKeyAgreement {
    private let key: P256.KeyAgreement.PrivateKey

    init(key: P256.KeyAgreement.PrivateKey) {
        self.key = key
    }

    var publicKeyDer: Data { key.publicKey.derRepresentation }

    func agree(otherPublicKeyDer: Data) -> Data? {
        guard let other = try? P256.KeyAgreement.PublicKey(derRepresentation: otherPublicKeyDer),
              let secret = try? key.sharedSecretFromKeyAgreement(with: other) else { return nil }
        return secret.withUnsafeBytes { Data($0) }
    }
}
