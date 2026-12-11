import CryptoKit
import XCTest
@testable import FamilyApp

/// Fixed vectors shared with JcaInteropVectorsTest (Android, javax.crypto): if both pass, an
/// iPhone and an Android phone derive the same keys and read each other's frames.
final class CryptoKitBridgeTests: XCTestCase {
    private let aRaw = "c9afa9d845ba75166b5c215767b1d6934e50c3db36e89b127b8a622b120f6721"
    private let aSpki = "3059301306072a8648ce3d020106082a8648ce3d0301070342000460fed4ba255a9d31c961eb74c6356d68" +
        "c049b8923b61fa6ce669622e60f29fb67903fe1008b8bc99a41ae9e95628bc64f2f1b20c2d7e9f5177a3c294d4462299"
    private let bSpki = "3059301306072a8648ce3d020106082a8648ce3d030107034200041ccbe91c075fc7f4f033bfa248db8fcc" +
        "d3565de94bbfb12f3c59ff46c271bf83ce4014c68811f9a21a1fdb2c0e6113e06db7ca93b7404e78dc7ccd5ca89a4ca9"
    private let shared = "874cc88baf56772eba61b4ccb240ed93d96f2345b346d0e7f9d58a3a555535d0"
    private let sealed = "007ab20a16c910ff530b3381bf4e3172a455774d960fbd461042072697"

    func testP256KeysAndSecretMatchAndroid() throws {
        let a = P256Agreement(key: try P256.KeyAgreement.PrivateKey(rawRepresentation: hex(aRaw)))
        XCTAssertEqual(a.publicKeyDer, hex(aSpki))
        XCTAssertEqual(a.agree(otherPublicKeyDer: hex(bSpki)), hex(shared))
        XCTAssertNil(a.agree(otherPublicKeyDer: Data([1, 2, 3])))
    }

    func testFreshKeysAgreeWithEachOther() throws {
        let bridge = CryptoKitBridge()
        let a = bridge.createKeyAgreement(), b = bridge.createKeyAgreement()
        XCTAssertEqual(a.publicKeyDer.count, 91)
        let ab = try XCTUnwrap(a.agree(otherPublicKeyDer: b.publicKeyDer))
        XCTAssertEqual(ab.count, 32)
        XCTAssertEqual(ab, b.agree(otherPublicKeyDer: a.publicKeyDer))
    }

    func testAesGcmMatchesAndroidAndRejectsChanges() {
        let bridge = CryptoKitBridge()
        let key = Data(0..<32), nonce = Data(100..<112), aad = Data("familyapp-frame-v1".utf8)
        let plain = Data("Hallo Familie".utf8)
        XCTAssertEqual(bridge.aesGcmSeal(key: key, nonce: nonce, plaintext: plain, aad: aad), hex(sealed))
        XCTAssertEqual(bridge.aesGcmOpen(key: key, nonce: nonce, ciphertext: hex(sealed), aad: aad), plain)
        var changed = hex(sealed)
        changed[changed.count - 1] ^= 1
        XCTAssertNil(bridge.aesGcmOpen(key: key, nonce: nonce, ciphertext: changed, aad: aad))
        XCTAssertNil(bridge.aesGcmOpen(key: Data(count: 32), nonce: nonce, ciphertext: hex(sealed), aad: aad))
        XCTAssertNil(bridge.aesGcmOpen(key: key, nonce: nonce, ciphertext: Data(count: 3), aad: aad))
    }

    private func hex(_ text: String) -> Data {
        var data = Data()
        var index = text.startIndex
        while index < text.endIndex {
            let next = text.index(index, offsetBy: 2)
            data.append(UInt8(text[index..<next], radix: 16)!)
            index = next
        }
        return data
    }
}

final class PairingBridgeTests: XCTestCase {
    func testQrModulesAreASquareSymbolWithFinderPatterns() throws {
        let modules = try XCTUnwrap(PairingBridge().qrModules(text: "familyapp-pair:1:192.168.1.20:47231:abcdefghijklmnop"))
        let size = Int(Double(modules.count).squareRoot())
        XCTAssertEqual(size * size, modules.count)
        XCTAssertEqual((size - 17) % 4, 0, "QR sizes are 21, 25, 29 …")
        // Top-left finder pattern: dark 7x7 ring, light ring inside, dark 3x3 core.
        let row0 = (0..<7).map { modules[$0] }
        XCTAssertEqual(row0, [1, 1, 1, 1, 1, 1, 1])
        XCTAssertEqual(modules[1 * size + 1], 0)
        XCTAssertEqual(modules[3 * size + 3], 1)
        // Top-right and bottom-left finder patterns.
        XCTAssertEqual(modules[size - 1], 1)
        XCTAssertEqual(modules[(size - 1) * size], 1)
        XCTAssertEqual(modules[(size - 7) * size + 1], 1)
    }
}
