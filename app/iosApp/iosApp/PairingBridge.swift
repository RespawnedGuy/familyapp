import AVFoundation
import CoreImage
import Shared
import UIKit

/// QR code for the inviting phone (CoreImage) and the camera scanner for the joining phone
/// (AVFoundation, works on every iPhone with iOS 16). The scanned text goes to the shared pairing
/// code unchanged; it checks the format and the secret itself (threat model, pairing).
final class PairingBridge: NativePairing {
    func qrModules(text: String) -> Data? {
        guard let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
        filter.setValue(Data(text.utf8), forKey: "inputMessage")
        filter.setValue("M", forKey: "inputCorrectionLevel")
        guard let image = filter.outputImage,
              let cg = CIContext().createCGImage(image, from: image.extent) else { return nil }
        let width = cg.width, height = cg.height
        var pixels = [UInt8](repeating: 255, count: width * height)
        let drawn = pixels.withUnsafeMutableBytes { buffer -> Bool in
            guard let ctx = CGContext(data: buffer.baseAddress, width: width, height: height, bitsPerComponent: 8,
                                      bytesPerRow: width, space: CGColorSpaceCreateDeviceGray(),
                                      bitmapInfo: CGImageAlphaInfo.none.rawValue) else { return false }
            ctx.interpolationQuality = .none
            ctx.draw(cg, in: CGRect(x: 0, y: 0, width: width, height: height))
            return true
        }
        guard drawn else { return nil }
        // One pixel per module; cut the quiet zone away. The three finder patterns touch the
        // top, left, right and bottom edge of the symbol, so the dark bounding box is the symbol.
        var minX = width, minY = height, maxX = -1, maxY = -1
        for y in 0..<height {
            for x in 0..<width where pixels[y * width + x] < 128 {
                minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
            }
        }
        let size = maxX - minX + 1
        guard size > 0, maxY - minY + 1 == size else { return nil }
        var modules = Data(count: size * size)
        for y in 0..<size {
            for x in 0..<size where pixels[(minY + y) * width + (minX + x)] < 128 {
                modules[y * size + x] = 1
            }
        }
        return modules
    }

    func scanQr(onResult: @escaping (String?) -> Void) {
        AVCaptureDevice.requestAccess(for: .video) { granted in
            DispatchQueue.main.async {
                // A screen in the middle of a transition drops a presentation silently: answer nil instead.
                guard let top = Self.topViewController(), !top.isBeingDismissed, !top.isBeingPresented,
                      !(top is QrScannerViewController) else {
                    return onResult(nil)
                }
                guard granted else { return Self.explainCameraDenied(on: top, then: onResult) }
                let scanner = QrScannerViewController(onResult: onResult)
                guard scanner.isReady else { return onResult(nil) }
                top.present(scanner, animated: true)
            }
        }
    }

    /// Without camera access the scan cannot start; say why instead of doing nothing.
    private static func explainCameraDenied(on top: UIViewController, then onResult: @escaping (String?) -> Void) {
        let alert = UIAlertController(
            title: "Kamera nicht freigegeben",
            message: "Erlaube FamilyApp die Kamera unter Einstellungen › FamilyApp, oder füge den Code ein.",
            preferredStyle: .alert
        )
        alert.addAction(UIAlertAction(title: "OK", style: .cancel) { _ in onResult(nil) })
        alert.addAction(UIAlertAction(title: "Einstellungen", style: .default) { _ in
            if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            onResult(nil)
        })
        top.present(alert, animated: true)
    }

    private static func topViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let windows = scenes.filter { $0.activationState == .foregroundActive }.flatMap(\.windows)
        var top = (windows.first(where: \.isKeyWindow) ?? windows.first)?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}

/// Full-screen camera with a cancel button; closes on the first QR code it reads.
final class QrScannerViewController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    private let session = AVCaptureSession()
    /// Start and stop on one serial queue, so a quick cancel cannot overtake the start.
    private let sessionQueue = DispatchQueue(label: "familyapp.qr-scanner")
    private var onResult: ((String?) -> Void)?
    private(set) var isReady = false

    init(onResult: @escaping (String?) -> Void) {
        self.onResult = onResult
        super.init(nibName: nil, bundle: nil)
        modalPresentationStyle = .fullScreen
        isReady = configure()
    }

    required init?(coder: NSCoder) { nil }

    private func configure() -> Bool {
        guard let camera = AVCaptureDevice.default(for: .video),
              let input = try? AVCaptureDeviceInput(device: camera), session.canAddInput(input) else { return false }
        session.addInput(input)
        let output = AVCaptureMetadataOutput()
        guard session.canAddOutput(output) else { return false }
        session.addOutput(output)
        output.setMetadataObjectsDelegate(self, queue: .main)
        output.metadataObjectTypes = [.qr]
        return true
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        let preview = AVCaptureVideoPreviewLayer(session: session)
        preview.videoGravity = .resizeAspectFill
        preview.frame = view.bounds
        view.layer.addSublayer(preview)

        let hint = UILabel()
        hint.text = String(localized: "QR-Code auf dem anderen Handy scannen")
        hint.textColor = .white
        hint.textAlignment = .center
        hint.numberOfLines = 0
        hint.font = .preferredFont(forTextStyle: .headline)
        hint.adjustsFontForContentSizeCategory = true

        let cancel = UIButton(type: .system)
        cancel.setTitle(String(localized: "Abbrechen"), for: .normal)
        cancel.titleLabel?.font = .preferredFont(forTextStyle: .title3)
        cancel.setTitleColor(.white, for: .normal)
        cancel.addTarget(self, action: #selector(cancelTapped), for: .touchUpInside)

        for v in [hint, cancel] {
            v.translatesAutoresizingMaskIntoConstraints = false
            view.addSubview(v)
        }
        NSLayoutConstraint.activate([
            hint.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 24),
            hint.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24),
            hint.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24),
            cancel.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -24),
            cancel.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            cancel.heightAnchor.constraint(greaterThanOrEqualToConstant: 48),
        ])
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        view.layer.sublayers?.first(where: { $0 is AVCaptureVideoPreviewLayer })?.frame = view.bounds
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        sessionQueue.async { [session] in session.startRunning() }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        sessionQueue.async { [session] in session.stopRunning() }
    }

    /// Closed some other way than a scan or Cancel: still answer, like a cancel.
    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        if let callback = onResult {
            onResult = nil
            callback(nil)
        }
    }

    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject],
                        from connection: AVCaptureConnection) {
        guard let code = objects.compactMap({ $0 as? AVMetadataMachineReadableCodeObject }).first?.stringValue else { return }
        finish(code)
    }

    @objc private func cancelTapped() { finish(nil) }

    private func finish(_ result: String?) {
        guard let callback = onResult else { return }
        onResult = nil
        dismiss(animated: true) { callback(result) }
    }
}
