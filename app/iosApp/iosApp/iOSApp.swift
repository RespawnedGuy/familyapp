import Shared
import SwiftUI

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var phase
    /// One host for the app's lifetime: family data, sync and the shared Compose UI.
    private let host = IosAppHost(crypto: CryptoKitBridge(), pairing: PairingBridge())

    var body: some Scene {
        WindowGroup {
            ComposeView(host: host)
                // Compose draws behind the bars and pads itself (statusBarsPadding, imePadding).
                .ignoresSafeArea()
        }
        .onChange(of: phase) { newPhase in
            // Direct sync only while on screen: iOS does not let a background app listen.
            switch newPhase {
            case .active: host.onForeground()
            case .background: host.onBackground()
            default: break
            }
        }
    }
}

/// Hosts the shared Compose UI (IosAppHost in shared/iosMain).
struct ComposeView: UIViewControllerRepresentable {
    let host: IosAppHost

    func makeUIViewController(context: Context) -> UIViewController {
        host.viewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
