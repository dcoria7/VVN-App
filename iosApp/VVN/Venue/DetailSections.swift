import SwiftUI
import UIKit
import VvnKit

/// Detail sections share one surface and are separated by dividers.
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

/// Hours table with today highlighted. The shared layer computes the index in Guadalajara
/// time.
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

/// "Esta ficha apenas empieza" section.
///
/// A compact grid of locked features shows the scope of the full plan, matching the
/// website.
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

/// Cover with a gradient fallback, shared by venue and plaza.
struct DetailCover: View {
    let name: String
    let url: String?

    var body: some View {
        ZStack {
            RemoteImage(url: url) {
                LinearGradient(
                    colors: [Brand.greenLight, Color(hex: 0x145C14)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing,
                )
                .overlay(
                    Text(name.prefix(1))
                        .font(.system(size: 56, weight: .bold))
                        .foregroundStyle(.white.opacity(0.8)),
                )
            }
            .frame(height: 260)
            .clipped()

            VStack {
                Spacer()
                HStack {
                    Spacer()
                    VvnLogo(size: 13)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Brand.surface, in: .rect(cornerRadius: 14))
                }
                .padding(12)
                .padding(.bottom, 24)
            }
        }
        .frame(height: 260)
        .overlay(alignment: .bottom) {
            UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28)
                .fill(Brand.surface).frame(height: 24).accessibilityHidden(true)
        }
    }
}

/// Venue tags and plaza amenities.
struct KeywordTags: View {
    let tags: [String]

    var body: some View {
        VenueKeywordLayout(spacing: 8) {
            ForEach(tags, id: \.self) { tag in
                Text(tag)
                    .font(.subheadline)
                    .foregroundStyle(Brand.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(Brand.surfaceMuted, in: .capsule)
            }
        }
    }
}

/// Small map that opens the full-size sheet.
struct VenueMapPreview: View {
    let pin: VenueDetailState.MapPin
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VenueMapView(pin: pin)
                .frame(height: 140)
                .clipShape(.rect(cornerRadius: 14))
                .overlay(alignment: .bottom) {
                    Text("Toca para ampliar")
                        .font(.caption)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Brand.surface.opacity(0.92), in: .capsule)
                        .padding(8)
                }
        }
        .buttonStyle(.plain)
    }
}

struct DirectionsButtons: View {
    let pin: VenueDetailState.MapPin
    let googleMapsUrl: String

    var body: some View {
        VStack(spacing: 8) {
            Button {
                DirectionsLauncher.openAppleMaps(pin: pin)
            } label: {
                Label("Cómo llegar", systemImage: "arrow.triangle.turn.up.right.diamond")
                    .frame(maxWidth: .infinity, minHeight: 48)
            }
            .buttonStyle(.borderedProminent)
            .tint(Brand.green)

            Button {
                DirectionsLauncher.openGoogleMaps(url: googleMapsUrl)
            } label: {
                Label("Abrir en Google Maps", systemImage: "arrow.up.right.square")
                    .frame(maxWidth: .infinity, minHeight: 48)
            }
            .buttonStyle(.bordered)
            .tint(Brand.green)
        }
    }
}

struct VenueMapSheet: View {
    let title: String
    let pin: VenueDetailState.MapPin
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            VenueMapView(pin: pin, interactive: true)
                .ignoresSafeArea(edges: .bottom)
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button("Listo") { dismiss() }
                    }
                    ToolbarItem(placement: .bottomBar) {
                        Button {
                            DirectionsLauncher.openAppleMaps(pin: pin)
                        } label: {
                            Label("Cómo llegar", systemImage: "arrow.triangle.turn.up.right.diamond")
                        }
                    }
                }
        }
        .presentationDetents([.large])
    }
}

/// "Ubicado en <plaza>" banner. The parent decides where it leads.
struct PlazaBanner: View {
    let name: String
    let coverUrl: String?

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            RemoteImage(url: coverUrl) { Brand.surfaceMuted }
                // Clipping hides the overflow of the aspect-filled photo but keeps it touchable,
                // so it would swallow taps on the button above.
                .allowsHitTesting(false)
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
        .contentShape(.rect(cornerRadius: 20))
        .accessibilityElement(children: .combine)
    }
}

/// Menu-style name and price row.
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

/// Full-screen gallery with stable page identities while dragging.
struct VenuePhotoPreview: View {
    let urls: [String]
    let venueName: String
    @Environment(\.dismiss) private var dismiss
    @State private var index: Int
    @State private var dragY: CGFloat = 0
    @State private var zoomedPage: Int?

    init(urls: [String], venueName: String, initialIndex: Int) {
        self.urls = urls
        self.venueName = venueName
        _index = State(initialValue: initialIndex)
    }

    var body: some View {
        let close = { dismiss() }
        ZStack(alignment: .top) {
            TabView(selection: $index) {
                ForEach(urls.indices, id: \.self) { position in
                    PhotoZoomView(
                        active: position == index,
                        onDrag: { dragY = $0 },
                        onDismiss: close,
                        onZoom: { zoomed in
                            zoomedPage = zoomed ? position : nil
                        },
                        photo: ViewerPhoto(url: urls[position], label: "Foto \(position + 1) de \(urls.count) de \(venueName)")
                    )
                    .tag(position)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .scrollDisabled(zoomedPage == index)
            .onChange(of: index) { _, _ in zoomedPage = nil }
            .ignoresSafeArea()

            if urls.count > 1 {
                Text("\(index + 1) de \(urls.count)")
                    .font(.footnote.monospacedDigit().weight(.medium))
                    .padding(.horizontal, 12).padding(.vertical, 6)
                    .background(.black.opacity(0.65), in: Capsule())
                    .padding(.top, 8)
                    .allowsHitTesting(false)
                    .accessibilityIdentifier("venue-photo-counter")
                    .accessibilityAdjustableAction { direction in
                        switch direction {
                        case .increment: withAnimation { index = min(index + 1, urls.count - 1) }
                        case .decrement: withAnimation { index = max(index - 1, 0) }
                        @unknown default: break
                        }
                    }
            }
        }
        .offset(y: dragY)
        .foregroundStyle(.white)
        .background(.black)
        .preferredColorScheme(.dark)
        .accessibilityAction(.escape, close)
        .accessibilityAction(named: Text("Cerrar fotos"), close)
    }
}
