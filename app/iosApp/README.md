# iOS-App

Das gemeinsame Modul `shared` liefert das Framework `Shared` mit dem Einstieg `MainViewController()`. Die iOS-App hier ist nur die Hülle darum (`iosApp/iOSApp.swift`).

- **Kein Mac nötig.** Das Xcode-Projekt entsteht aus `project.yml` per [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`xcodegen generate`). `iosApp.xcodeproj` und `Info.plist` sind erzeugt, nie von Hand ändern und nie committen.
- **CI** (`.github/workflows/ios.yml`, macOS-26-Runner, Xcode 26): alle `commonTest`-Tests im iOS-Simulator (`:shared:iosSimulatorArm64Test`), App bauen, im Simulator starten, nach 25 s muss sie noch laufen, Bildschirmfoto als Artefakt.
- **TestFlight** (nur `main`): signiert und lädt hoch, sobald die Secrets `APPSTORE_API_KEY_ID`, `APPSTORE_API_ISSUER_ID` und `APPSTORE_API_KEY_P8` eingetragen sind. Nur interne Tester, keine Beta-Prüfung. Signatur legt Xcode über den API-Schlüssel selbst an, nichts davon liegt im Repo.
- **Kopplung und Abgleich** (wie Android, ADR 0003/0006): `IosAppHost` baut den `SyncController` mit `IosTcpTransport` (BSD-Sockets, gleiche Grenzen wie Android), `IosSyncCrypto` (CommonCrypto + CryptoKit über `CryptoKitBridge.swift`) und `IosPairing` (QR-Code per CoreImage, Scanner per AVFoundation in `PairingBridge.swift`). Abgleich läuft nur, solange die App im Vordergrund ist. Alle Dateien liegen in `Application Support/FamilyApp`, nicht in der iCloud-Sicherung (GE-3). Noch nicht auf iOS: geteilter Ordner, Suche per Bonjour (Adresse kommt aus dem QR-Code).
- **Swift-Tests** (`iosAppTests/`): CryptoKit mit festen Vektoren, die auch `JcaInteropVectorsTest` auf Android prüft, und der QR-Code. Laufen im CI nach dem Start im Simulator.
- **App-Symbol**: `iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png`, aus dem Android-Symbol (Haus mit Herz) abgeleitet.
- Auf einem Mac geht es lokal genauso: `brew install xcodegen`, `cd app/iosApp && xcodegen generate`, dann `iosApp.xcodeproj` öffnen.

Bekannte Kotlin/Native-Falle: Regex-Klassen wie `\p{N}` gibt es dort nicht, das ganze Objekt scheitert dann beim Start. Der iOS-Testlauf im CI fängt das ab.
