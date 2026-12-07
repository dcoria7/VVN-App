@preconcurrency import AVFoundation
import SwiftUI

struct OwnerScanner: UIViewControllerRepresentable {
    let onCode: (String) -> Void
    func makeUIViewController(context: Context) -> ScannerController { ScannerController(onCode: onCode) }
    func updateUIViewController(_ uiViewController: ScannerController, context: Context) { }
}

/// All capture configuration and start/stop operations run on the same serial queue.
private final class OwnerCapture: @unchecked Sendable {
    let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "vvn.owner.camera")
    private var configured = false

    func start(delegate: ScannerController, completion: @escaping @Sendable (String?) -> Void) {
        queue.async { [self] in
            if !configured {
                guard let device = AVCaptureDevice.default(for: .video),
                      let input = try? AVCaptureDeviceInput(device: device) else {
                    completion("La cámara no está disponible en este dispositivo."); return
                }
                session.beginConfiguration()
                guard session.canAddInput(input) else {
                    session.commitConfiguration()
                    completion("No se pudo iniciar la cámara."); return
                }
                session.addInput(input)
                let output = AVCaptureMetadataOutput()
                guard session.canAddOutput(output) else {
                    session.removeInput(input); session.commitConfiguration()
                    completion("No se pudo iniciar el escáner."); return
                }
                session.addOutput(output)
                guard output.availableMetadataObjectTypes.contains(.qr) else {
                    session.removeOutput(output); session.removeInput(input); session.commitConfiguration()
                    completion("Este dispositivo no permite escanear códigos QR."); return
                }
                output.setMetadataObjectsDelegate(delegate, queue: .main)
                output.metadataObjectTypes = [.qr]
                session.commitConfiguration()
                configured = true
            }
            if !session.isRunning { session.startRunning() }
            completion(nil)
        }
    }

    func stop() {
        queue.async { [self] in
            if session.isRunning { session.stopRunning() }
        }
    }
}

@MainActor
final class ScannerController: UIViewController, AVCaptureMetadataOutputObjectsDelegate {
    private let capture = OwnerCapture()
    private let onCode: (String) -> Void
    private var previewLayer: AVCaptureVideoPreviewLayer?
    private var errorView: UIStackView?
    private var found = false
    private var visible = false
    private var checkingPermission = false

    init(onCode: @escaping (String) -> Void) { self.onCode = onCode; super.init(nibName: nil, bundle: nil) }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        let layer = AVCaptureVideoPreviewLayer(session: capture.session)
        layer.videoGravity = .resizeAspectFill
        view.layer.insertSublayer(layer, at: 0)
        previewLayer = layer
        NotificationCenter.default.addObserver(self, selector: #selector(refreshCamera), name: UIApplication.didBecomeActiveNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(pauseCamera), name: UIApplication.willResignActiveNotification, object: nil)
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        visible = true
        refreshCamera()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        visible = false
        capture.stop()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        previewLayer?.frame = view.bounds
    }

    deinit { NotificationCenter.default.removeObserver(self); capture.stop() }

    @objc private func pauseCamera() { capture.stop() }

    @objc private func refreshCamera() {
        guard visible, !found, !checkingPermission, UIApplication.shared.applicationState == .active else { return }
        checkingPermission = true
        Task { @MainActor [weak self] in
            guard let self else { return }
            defer { checkingPermission = false }
            let status = AVCaptureDevice.authorizationStatus(for: .video)
            let allowed: Bool
            if status == .notDetermined {
                allowed = await requestCameraAccess()
            } else {
                allowed = status == .authorized
            }
            guard visible, !found, UIApplication.shared.applicationState == .active else { return }
            guard allowed else {
                capture.stop()
                let restricted = AVCaptureDevice.authorizationStatus(for: .video) == .restricted
                showError(restricted ? "El uso de la cámara está restringido en este dispositivo." : "Permite usar la cámara en Ajustes para escanear tu QR.", settings: !restricted)
                return
            }
            errorView?.removeFromSuperview(); errorView = nil
            capture.start(delegate: self) { [weak self] error in
                Task { @MainActor in
                    guard let self, self.visible, !self.found, UIApplication.shared.applicationState == .active else { return }
                    if let error { self.showError(error, settings: false) }
                }
            }
        }
    }

    private func requestCameraAccess() async -> Bool { await AVCaptureDevice.requestAccess(for: .video) }

    nonisolated func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput metadataObjects: [AVMetadataObject], from connection: AVCaptureConnection) {
        guard let code = metadataObjects.first as? AVMetadataMachineReadableCodeObject, let value = code.stringValue else { return }
        MainActor.assumeIsolated {
            guard visible, !found, UIApplication.shared.applicationState == .active else { return }
            found = true
            capture.stop()
            onCode(value)
        }
    }

    private func showError(_ text: String, settings: Bool) {
        errorView?.removeFromSuperview()
        let label = UILabel()
        label.text = text; label.textColor = .white; label.numberOfLines = 0; label.textAlignment = .center
        label.font = .preferredFont(forTextStyle: .body); label.adjustsFontForContentSizeCategory = true
        let button = UIButton(type: .system)
        button.setTitle(settings ? "Abrir Ajustes" : "Reintentar", for: .normal)
        button.titleLabel?.font = .preferredFont(forTextStyle: .headline)
        button.titleLabel?.adjustsFontForContentSizeCategory = true
        button.heightAnchor.constraint(greaterThanOrEqualToConstant: 44).isActive = true
        button.addAction(UIAction { [weak self] _ in
            if settings, let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
            else { self?.refreshCamera() }
        }, for: .touchUpInside)
        let stack = UIStackView(arrangedSubviews: [label, button])
        stack.axis = .vertical; stack.spacing = 20; stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack); errorView = stack
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.leadingAnchor, constant: 24),
            stack.trailingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.trailingAnchor, constant: -24),
            stack.centerYAnchor.constraint(equalTo: view.safeAreaLayoutGuide.centerYAnchor)
        ])
    }
}
