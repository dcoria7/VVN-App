import SwiftUI
import UIKit

/// At normal scale the pager handles horizontal dragging. UIScrollView pans the zoomed-in
/// photo.
struct PhotoZoomView: UIViewRepresentable {
    var active = true
    var onDrag: (CGFloat) -> Void
    var onDismiss: () -> Void
    var onTap: ((Bool) -> Void)? = nil
    var onInteraction: ((Bool) -> Void)? = nil
    var onZoom: ((Bool) -> Void)? = nil
    let photo: ViewerPhoto

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UIScrollView {
        let coordinator = context.coordinator
        let scroll = UIScrollView()
        scroll.minimumZoomScale = 1
        scroll.maximumZoomScale = 3
        scroll.bouncesZoom = false
        scroll.showsHorizontalScrollIndicator = false
        scroll.showsVerticalScrollIndicator = false
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.delegate = coordinator
        scroll.panGestureRecognizer.isEnabled = false
        scroll.pinchGestureRecognizer?.addTarget(coordinator, action: #selector(Coordinator.pinch(_:)))
        coordinator.scroll = scroll

        let view = coordinator.host.view!
        view.backgroundColor = .clear
        view.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(view)
        NSLayoutConstraint.activate([
            view.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor),
            view.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor),
            view.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor),
            view.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor),
            view.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor),
            view.heightAnchor.constraint(equalTo: scroll.frameLayoutGuide.heightAnchor)
        ])

        let swipe = UIPanGestureRecognizer(target: coordinator, action: #selector(Coordinator.drag(_:)))
        swipe.maximumNumberOfTouches = 1
        swipe.delegate = coordinator
        scroll.addGestureRecognizer(swipe)

        let doubleTap = UITapGestureRecognizer(target: coordinator, action: #selector(Coordinator.doubleTap(_:)))
        doubleTap.numberOfTapsRequired = 2
        doubleTap.cancelsTouchesInView = false
        scroll.addGestureRecognizer(doubleTap)

        if onTap != nil {
            let tap = UITapGestureRecognizer(target: coordinator, action: #selector(Coordinator.tap(_:)))
            tap.require(toFail: doubleTap)
            tap.cancelsTouchesInView = false
            scroll.addGestureRecognizer(tap)
        }
        if onInteraction != nil {
            let hold = UILongPressGestureRecognizer(target: coordinator, action: #selector(Coordinator.hold(_:)))
            hold.minimumPressDuration = 0.15
            hold.cancelsTouchesInView = false
            hold.delegate = coordinator
            scroll.addGestureRecognizer(hold)
        }
        return scroll
    }

    func updateUIView(_ scroll: UIScrollView, context: Context) {
        let coordinator = context.coordinator
        let wasActive = coordinator.owner.active
        let previousPhoto = coordinator.owner.photo
        coordinator.owner = self
        if previousPhoto.url != photo.url || previousPhoto.label != photo.label {
            coordinator.host.rootView = coordinator.displayedPhoto()
        }
        if wasActive && !active { scroll.setZoomScale(1, animated: false) }
    }

    final class Coordinator: NSObject, UIScrollViewDelegate, UIGestureRecognizerDelegate {
        lazy var host = UIHostingController(rootView: displayedPhoto())
        weak var scroll: UIScrollView?
        var owner: PhotoZoomView
        private var holding = false
        private var dragging = false
        private var pinching = false
        private var zoomed = false

        init(_ owner: PhotoZoomView) { self.owner = owner }

        func displayedPhoto() -> ViewerPhoto {
            var photo = owner.photo
            photo.onAccessibleZoom = { [weak self] in
                guard let self, let scroll else { return }
                let center = CGPoint(x: scroll.bounds.midX, y: scroll.bounds.midY)
                toggleZoom(scroll, at: scroll.convert(center, to: host.view))
            }
            return photo
        }

        func viewForZooming(in scrollView: UIScrollView) -> UIView? { host.view }

        func scrollViewDidZoom(_ scrollView: UIScrollView) {
            let enlarged = scrollView.zoomScale > 1.01
            guard enlarged != zoomed else { return }
            zoomed = enlarged
            scrollView.panGestureRecognizer.isEnabled = enlarged
            if owner.active { owner.onZoom?(enlarged) }
            updateInteraction()
        }

        func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
            guard owner.active else { return false }
            guard let pan = gestureRecognizer as? UIPanGestureRecognizer,
                  let scroll = pan.view as? UIScrollView else { return true }
            let speed = pan.velocity(in: nil)
            return !zoomed && !scroll.isZooming && speed.y > abs(speed.x)
        }

        func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool {
            // Recognize vertical dismissal by direction, even inside a horizontal page.
            other is UIPanGestureRecognizer || other is UIPinchGestureRecognizer
        }

        @objc func drag(_ gesture: UIPanGestureRecognizer) {
            let distance = max(0, gesture.translation(in: nil).y)
            switch gesture.state {
            case .began:
                dragging = true
                updateInteraction()
                owner.onDrag(distance)
            case .changed:
                owner.onDrag(distance)
            case .ended, .cancelled, .failed:
                dragging = false
                let velocity = gesture.velocity(in: nil).y
                if gesture.state == .ended && (distance > 100 || (distance > 24 && velocity > 800)) {
                    // Keep the photo under the finger until dismissal starts.
                    owner.onDismiss()
                } else {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.85)) { owner.onDrag(0) }
                    updateInteraction()
                }
            default: break
            }
        }

        @objc func hold(_ gesture: UILongPressGestureRecognizer) {
            holding = gesture.state == .began || gesture.state == .changed
            updateInteraction()
        }

        @objc func tap(_ gesture: UITapGestureRecognizer) {
            guard let view = gesture.view, !zoomed, !holding else { return }
            owner.onTap?(gesture.location(in: view).x >= view.bounds.midX)
        }

        @objc func doubleTap(_ gesture: UITapGestureRecognizer) {
            guard let scroll = gesture.view as? UIScrollView else { return }
            toggleZoom(scroll, at: gesture.location(in: host.view))
        }

        func toggleZoom(_ scroll: UIScrollView, at point: CGPoint) {
            if scroll.zoomScale > 1 {
                scroll.setZoomScale(1, animated: true)
            } else {
                let size = CGSize(width: scroll.bounds.width / 3, height: scroll.bounds.height / 3)
                scroll.zoom(to: CGRect(x: point.x - size.width / 2, y: point.y - size.height / 2,
                                      width: size.width, height: size.height), animated: true)
            }
        }

        @objc func pinch(_ gesture: UIPinchGestureRecognizer) {
            pinching = gesture.state == .began || gesture.state == .changed
            updateInteraction()
        }

        private func updateInteraction() { owner.onInteraction?(holding || dragging || pinching || zoomed) }
    }
}

struct ViewerPhoto: View {
    let url: String
    let label: String
    var onLoad: () -> Void = {}
    var onAccessibleZoom: () -> Void = {}
    @State private var attempt = UUID()

    var body: some View {
        AsyncImage(url: URL(string: url), transaction: Transaction(animation: .easeOut(duration: 0.16))) { phase in
            switch phase {
            case .success(let image):
                image.resizable().scaledToFit()
                    .accessibilityLabel(label)
                    .accessibilityAction(named: Text("Ampliar o restablecer foto"), onAccessibleZoom)
                    .onAppear(perform: onLoad)
            case .failure:
                VStack(spacing: 12) {
                    Text("No pudimos cargar la foto")
                    Button("Reintentar") { attempt = UUID() }.frame(minHeight: 44)
                }
                .buttonStyle(.plain)
            default:
                ProgressView().tint(.white)
            }
        }
        .id(attempt)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .foregroundStyle(.white)
        .tint(.white)
    }
}
