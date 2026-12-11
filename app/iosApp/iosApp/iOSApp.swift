import SwiftUI
import Shared

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                // Compose draws behind the bars and pads itself (statusBarsPadding, imePadding).
                .ignoresSafeArea()
        }
    }
}

/// Hosts the shared Compose UI (MainViewController in shared/iosMain).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
