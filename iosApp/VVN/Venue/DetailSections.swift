import SwiftUI
import UIKit
import VvnKit

/// Secciones del detalle sobre una sola superficie, separadas por una línea.
struct SectionCard<Content: View>: View {
    var topPadding: CGFloat = 20
    var bottomPadding: CGFloat = 20
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, topPadding)
        .padding(.bottom, bottomPadding)
        .padding(.horizontal, 20)
        .overlay(alignment: .bottom) { Divider().overlay(Brand.hairline).padding(.horizontal, 20) }
    }
}

/// Tabla de horario con el día de hoy resaltado. El índice de "hoy" lo decide
/// el núcleo en hora de Guadalajara; aquí no se consulta el reloj del teléfono.
struct HoursTable: View {
    let rows: [HoursRow]
    let todayLabel: String?

    var body: some View {
        SectionCard {
            HStack {
                Text("Horario").font(.headline)
                Spacer()
                if let todayLabel {
                    Text(todayLabel)
                        .font(.caption)
                        .fontWeight(.medium)
                        .foregroundStyle(Brand.secondaryText)
                }
            }
            VStack(spacing: 0) {
                ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                    if index > 0 { Divider().overlay(Brand.hairline) }
                    HStack {
                        Text(row.dayLabel)
                            .fontWeight(row.isToday ? .semibold : .regular)
                        Spacer()
                        Text(row.valueLabel)
                            .fontWeight(row.isToday ? .semibold : .regular)
                            .foregroundStyle(Brand.secondaryText)
                    }
                    .font(.subheadline)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(row.isToday ? Brand.greenWash : .clear)
                }
            }
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(Brand.hairline, lineWidth: 1))
            .clipShape(.rect(cornerRadius: 14))
        }
    }
}

/// Bloque "Esta ficha apenas empieza".
///
/// Sin esto, una ficha capada se ve casi vacía y un vecino nuevo asume que el
/// negocio no sirve. La rejilla de candados comunica el alcance del plan
/// ocupando poco, igual que en la web.
struct LockedFeaturesBlock: View {
    let features: [String]

    private let columns = [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)]

    var body: some View {
        SectionCard {
            HStack {
                Text("Esta ficha apenas empieza")
                    .font(.headline)
                    .foregroundStyle(Brand.secondaryText)
                Spacer()
                Label("Por activar", systemImage: "lock.fill")
                    .font(.caption2)
                    .fontWeight(.semibold)
                    .foregroundStyle(Brand.lockedLabel)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(Brand.surfaceMuted, in: .capsule)
            }
            Text("Cuando el negocio la active, aquí verás:")
                .font(.subheadline)
                .foregroundStyle(Brand.secondaryText)

            LazyVGrid(columns: columns, spacing: 8) {
                ForEach(features, id: \.self) { feature in
                    HStack(spacing: 8) {
                        Text(feature)
                            .font(.footnote)
                            .fontWeight(.medium)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                        Image(systemName: "lock.fill").font(.system(size: 10))
                    }
                    .foregroundStyle(Brand.lockedLabel)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(Brand.surfaceMuted, in: .rect(cornerRadius: 14))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(Brand.hairline, lineWidth: 1))
                }
            }
        }
    }
}

/// Banner "Ubicado en <plaza>".
struct PlazaBanner: View {
    let name: String
    let coverUrl: String?

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            RemoteImage(url: coverUrl) { Brand.surfaceMuted }
            LinearGradient(
                stops: [
                    .init(color: .clear, location: 0),
                    .init(color: .black.opacity(0.32), location: 0.55),
                    .init(color: .black.opacity(0.72), location: 1),
                ],
                startPoint: .top,
                endPoint: .bottom,
            )
            HStack(alignment: .bottom) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("UBICADO EN")
                        .font(.caption2)
                        .fontWeight(.semibold)
                        .foregroundStyle(.white.opacity(0.8))
                    Text(name)
                        .font(.headline)
                        .foregroundStyle(.white)
                        .lineLimit(1)
                }
                Spacer()
                Image(systemName: "chevron.right").foregroundStyle(.white.opacity(0.9))
            }
            .padding(14)
        }
        .frame(height: 104)
        .clipShape(.rect(cornerRadius: 20))
        .padding(20)
    }
}

/// Fila nombre ···· precio, estilo carta.
struct PriceRow: View {
    let name: String
    let itemDescription: String?
    let price: Double?
    let meta: String?

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(name).font(.body)
                if let itemDescription {
                    Text(itemDescription)
                        .font(.caption)
                        .foregroundStyle(Brand.secondaryText)
                        .lineLimit(2)
                }
                if let meta {
                    Text(meta).font(.caption).foregroundStyle(Brand.secondaryText.opacity(0.8))
                }
            }
            Spacer(minLength: 0)
            Text(price.map(Self.money) ?? "A consultar")
                .font(.body)
                .fontWeight(price == nil ? .regular : .semibold)
                .foregroundStyle(price == nil ? Brand.secondaryText : Brand.charcoal)
                .monospacedDigit()
        }
        .padding(.vertical, 10)
    }

    private static func money(_ value: Double) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencyCode = "MXN"
        formatter.locale = Locale(identifier: "es_MX")
        formatter.maximumFractionDigits = value.truncatingRemainder(dividingBy: 1) == 0 ? 0 : 2
        return formatter.string(from: NSNumber(value: value)) ?? "$\(Int(value))"
    }
}

/// Chips wrap in reading order, including long labels and Dynamic Type sizes.
struct VenueKeywordLayout: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let naturalWidth = subviews.reduce(CGFloat.zero) { $0 + $1.sizeThatFits(.unspecified).width + spacing }
        let width = proposal.width.flatMap { $0.isFinite ? $0 : nil } ?? naturalWidth
        return CGSize(width: width, height: rows(subviews, width: width).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let layout = rows(subviews, width: bounds.width)
        for (index, view) in subviews.enumerated() {
            let point = layout.positions[index]
            let size = layout.sizes[index]
            view.place(at: CGPoint(x: bounds.minX + point.x, y: bounds.minY + point.y),
                       anchor: .topLeading, proposal: ProposedViewSize(size))
        }
    }

    private func rows(_ subviews: Subviews, width: CGFloat) -> (positions: [CGPoint], sizes: [CGSize], height: CGFloat) {
        var positions: [CGPoint] = []
        var sizes: [CGSize] = []
        var x: CGFloat = 0
        var y: CGFloat = 0
        var rowHeight: CGFloat = 0
        for view in subviews {
            let size = view.sizeThatFits(ProposedViewSize(width: max(1, width), height: nil))
            if x > 0 && x + size.width > width {
                x = 0
                y += rowHeight + spacing
                rowHeight = 0
            }
            positions.append(CGPoint(x: x, y: y))
            sizes.append(size)
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
        return (positions, sizes, y + rowHeight)
    }
}


struct VenuePhotoSelection: Identifiable {
    let index: Int
    var id: Int { index }
}

/// Galería modal: imagen completa, paginación finita y zoom nativo.
struct VenuePhotoPreview: View {
    let urls: [String]
    let venueName: String
    @Environment(\.dismiss) private var dismiss
    @State private var index: Int
    @State private var zoomCommand = 0

    init(urls: [String], venueName: String, initialIndex: Int) {
        self.urls = urls
        self.venueName = venueName
        _index = State(initialValue: initialIndex)
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text("\(index + 1) de \(urls.count)").monospacedDigit()
                    .accessibilityIdentifier("venue-photo-counter")
                Spacer()
                Button("Cerrar") { dismiss() }
                    .frame(minWidth: 44, minHeight: 44)
                    .accessibilityIdentifier("venue-photo-close")
            }.padding(.horizontal, 20)
            TabView(selection: $index) {
                ForEach(Array(urls.enumerated()), id: \.offset) { position, url in
                    VenuePhotoZoom(zoomCommand: zoomCommand) {
                        AsyncImage(url: URL(string: url)) { phase in
                            switch phase {
                            case .success(let image):
                                image.resizable().scaledToFit()
                            case .failure:
                                ContentUnavailableView {
                                    Text("No pudimos cargar la foto")
                                } actions: {
                                    Button("Reintentar") { retryID = UUID() }
                                }
                            default: ProgressView().tint(.white)
                            }
                        }.id(retryID)
                    }
                    .accessibilityLabel("Foto \(position + 1) de \(urls.count) de \(venueName)")
                    .id("\(position)-\(index)")
                    .tag(position)
                }
            }.tabViewStyle(.page(indexDisplayMode: .never))
            HStack {
                Button("Anterior") { index -= 1 }
                    .frame(minHeight: 44)
                    .foregroundStyle(index == 0 ? .gray : .white)
                    .disabled(index == 0)
                Spacer()
                Button("Zoom") { zoomCommand += 1 }
                    .frame(minWidth: 44, minHeight: 44)
                    .accessibilityLabel("Ampliar o restablecer foto")
                Spacer()
                Button("Siguiente") { index += 1 }
                    .frame(minHeight: 44)
                    .foregroundStyle(index == urls.count - 1 ? .gray : .white)
                    .disabled(index == urls.count - 1)
            }.padding(.horizontal, 20).frame(minHeight: 48)
        }
        .foregroundStyle(.white)
        .background(.black)
        .preferredColorScheme(.dark)
        .accessibilityAction(.escape) { dismiss() }
    }

    @State private var retryID = UUID()
}

/// UIScrollView arbitra el pinch y el desplazamiento sobre la foto ampliada.
private struct VenuePhotoZoom<Content: View>: UIViewRepresentable {
    let zoomCommand: Int
    @ViewBuilder var content: Content
    func makeCoordinator() -> Coordinator { Coordinator(content: content, zoomCommand: zoomCommand) }
    func makeUIView(context: Context) -> UIScrollView {
        let scroll = UIScrollView()
        scroll.minimumZoomScale = 1
        scroll.maximumZoomScale = 3
        scroll.showsHorizontalScrollIndicator = false
        scroll.showsVerticalScrollIndicator = false
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.delegate = context.coordinator
        let view = context.coordinator.host.view!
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
        let doubleTap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.doubleTap(_:)))
        doubleTap.numberOfTapsRequired = 2
        scroll.addGestureRecognizer(doubleTap)
        return scroll
    }
    func updateUIView(_ scroll: UIScrollView, context: Context) {
        context.coordinator.host.rootView = content
        if context.coordinator.zoomCommand != zoomCommand {
            context.coordinator.zoomCommand = zoomCommand
            scroll.setZoomScale(scroll.zoomScale > 1 ? 1 : 3, animated: true)
        }
    }
    final class Coordinator: NSObject, UIScrollViewDelegate {
        let host: UIHostingController<Content>
        var zoomCommand: Int
        init(content: Content, zoomCommand: Int) {
            host = UIHostingController(rootView: content)
            self.zoomCommand = zoomCommand
        }
        func viewForZooming(in scrollView: UIScrollView) -> UIView? { host.view }
        @objc func doubleTap(_ gesture: UITapGestureRecognizer) {
            guard let scroll = gesture.view as? UIScrollView else { return }
            if scroll.zoomScale > 1 { scroll.setZoomScale(1, animated: true) }
            else {
                let point = gesture.location(in: host.view)
                let size = CGSize(width: scroll.bounds.width / 3, height: scroll.bounds.height / 3)
                scroll.zoom(to: CGRect(x: point.x - size.width / 2, y: point.y - size.height / 2,
                                      width: size.width, height: size.height), animated: true)
            }
        }
    }
}
