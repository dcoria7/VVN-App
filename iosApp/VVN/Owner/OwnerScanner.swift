import AVFoundation
import SwiftUI

struct OwnerScanner: UIViewControllerRepresentable {
    let onCode: (String) -> Void
    func makeUIViewController(context: Context) -> ScannerController { ScannerController(onCode: onCode) }
    func updateUIViewController(_ uiViewController: ScannerController, context: Context) { }
}
private final class OwnerCapture: @unchecked Sendable {
    let session = AVCaptureSession()
    let queue = DispatchQueue(label: "vvn.owner.camera")
}
@MainActor
final class ScannerController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    private let capture = OwnerCapture()
    private let onCode: (String) -> Void
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private var found = false
    private var dismissed = false
    init(onCode: @escaping (String) -> Void) { self.onCode = onCode; super.init(nibName: nil, bundle: nil) }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    override func viewDidLoad() {
        super.viewDidLoad(); view.backgroundColor = .black
        Task {
            guard await AVCaptureDevice.requestAccess(for: .video) else { showError("Permite usar la cámara en Ajustes para escanear tu QR."); return }
            guard !dismissed else { return }
            configure()
        }
    }
    private func configure() {
        guard let device = AVCaptureDevice.default(for: .video), let input = try? AVCaptureDeviceInput(device: device), capture.session.canAddInput(input) else { showError("La cámara no está disponible en este dispositivo."); return }
        capture.session.addInput(input)
        let output = AVCaptureMetadataOutput()
        guard capture.session.canAddOutput(output) else { showError("No se pudo iniciar el escáner."); return }
        capture.session.addOutput(output); output.setMetadataObjectsDelegate(self, queue: .main); output.metadataObjectTypes = [.qr]
        let layer = AVCaptureVideoPreviewLayer(session: capture.session); layer.videoGravity = .resizeAspectFill
        view.layer.insertSublayer(layer, at: 0); previewLayer = layer; layer.frame = view.bounds
        let box = capture; box.queue.async { box.session.startRunning() }
    }
    override func viewDidLayoutSubviews() { super.viewDidLayoutSubviews(); previewLayer?.frame = view.bounds }
    override func viewDidDisappear(_ animated: Bool) { super.viewDidDisappear(animated); dismissed = true; let box = capture; box.queue.async { box.session.stopRunning() } }
    nonisolated func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject], from connection: AVCaptureConnection) {
        guard let code = metadataObjects.first as? AVMetadataMachineReadableCodeObject, let value = code.stringValue else { return }
        MainActor.assumeIsolated {
            guard !found else { return }
            found = true; let box = capture; box.queue.async { box.session.stopRunning() }; onCode(value)
        }
    }
    private func showError(_ text: String) {
        let label = UILabel(); label.text = text; label.textColor = .white; label.numberOfLines = 0; label.textAlignment = .center
        let button = UIButton(type: .system); button.setTitle("Abrir Ajustes", for: .normal)
        button.addAction(UIAction { _ in if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) } }, for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [label, button]); stack.axis = .vertical; stack.spacing = 20; stack.translatesAutoresizingMaskIntoConstraints = false; view.addSubview(stack)
        NSLayoutConstraint.activate([stack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24), stack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24), stack.centerYAnchor.constraint(equalTo: view.centerYAnchor)])
    }
}
