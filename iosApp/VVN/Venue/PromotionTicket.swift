import SwiftUI
import ImageIO
import VvnKit

/// Ticket-style offer or coupon card with value stub, perforation and details. Give Pro
/// promotions the same prominence as on the website.
struct PromotionTicket: View {
    let promo: PromotionCard
    let venueName: String
    var venueLogoUrl: String? = nil
    let onCopy: () -> Void

    @State private var copied = false
    @State private var isPreparingShare = false
    @State private var sharePayload: PromotionSharePayload?

    var body: some View {
        HStack(spacing: 0) {
            stub
            detail
        }
        .background(Brand.surface, in: .rect(cornerRadius: 18))
        .clipShape(.rect(cornerRadius: 18))
        .padding(.horizontal, 12)
        .sheet(item: $sharePayload) { payload in
            PromotionShareSheet(payload: payload)
        }
        .task(id: isPreparingShare) {
            if isPreparingShare { await prepareShare() }
        }
    }

    private var stub: some View {
        VStack(spacing: 2) {
            Text(promo.isRedeemableCoupon ? "CUPÓN" : "OFERTA")
                .font(.system(size: 10, weight: .semibold))
                .kerning(1.4)
                .foregroundStyle(
                    promo.isRedeemableCoupon ? .white.opacity(0.75) : Brand.green.opacity(0.65),
                )
            Text(promo.badgeLabel)
                .font(.system(size: 24, weight: .heavy))
                .foregroundStyle(promo.isRedeemableCoupon ? .white : Brand.green)
                .minimumScaleFactor(0.6)
                .lineLimit(1)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 16)
        .frame(width: 100)
        .frame(maxHeight: .infinity)
        .background(promo.isRedeemableCoupon ? Brand.green : Brand.greenWash)
    }

    private var detail: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(promo.title).font(.subheadline).fontWeight(.semibold)
            if let text = promo.description_ {
                Text(text).font(.caption).foregroundStyle(Brand.secondaryText)
            }

            if promo.isRedeemableCoupon, let code = promo.code {
                HStack(spacing: 8) {
                    HStack(spacing: 6) {
                        Text("CÓDIGO")
                            .font(.system(size: 9))
                            .kerning(1)
                            .foregroundStyle(Brand.green.opacity(0.7))
                        Text(code)
                            .font(.system(size: 14, weight: .bold, design: .monospaced))
                            .kerning(1)
                            .foregroundStyle(Brand.green)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(Brand.greenWash, in: .rect(cornerRadius: 10))

                    Button {
                        UIPasteboard.general.string = code
                        copied = true
                        onCopy()
                    } label: {
                        Image(systemName: copied ? "checkmark" : "doc.on.doc")
                            .frame(width: minTouchTarget, height: minTouchTarget)
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(Brand.green)
                    .accessibilityLabel(copied ? "Código copiado" : "Copiar código")
                    // Haptic feedback confirms copying without interrupting the view.
                    .sensoryFeedback(.success, trigger: copied)

                    Button {
                        isPreparingShare = true
                    } label: {
                        Group {
                            if isPreparingShare {
                                ProgressView()
                            } else {
                                Image(systemName: "square.and.arrow.up")
                            }
                        }
                        .frame(width: minTouchTarget, height: minTouchTarget)
                    }
                    .disabled(isPreparingShare)
                    .foregroundStyle(Brand.green)
                    .accessibilityLabel(isPreparingShare ? "Preparando cupón" : "Compartir cupón")
                }
            } else {
                Button {
                    isPreparingShare = true
                } label: {
                    Label(isPreparingShare ? "Preparando…" : "Compartir", systemImage: "square.and.arrow.up")
                        .font(.footnote)
                }
                .disabled(isPreparingShare)
                .buttonStyle(.bordered)
                .tint(Brand.green)
                .frame(minHeight: minTouchTarget)
            }

            if let validity = promo.validityLabel {
                ValidityPill(label: validity, isEndingSoon: promo.isEndingSoon)
            }
            if let terms = promo.terms {
                Text(terms)
                    .font(.system(size: 11))
                    .foregroundStyle(Brand.secondaryText.opacity(0.85))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
    }

    private func prepareShare() async {
        defer { isPreparingShare = false }
        let photo = await PromotionShareArtwork.loadImage(promo.imageUrl)
        guard !Task.isCancelled else { return }
        let logo = photo == nil ? await PromotionShareArtwork.loadImage(venueLogoUrl) : nil
        guard !Task.isCancelled else { return }
        let artwork = PromotionShareArtwork(promo: promo, venueName: venueName, photo: photo, logo: logo)
        let code = promo.code.map { " Código: \($0)." } ?? ""
        sharePayload = PromotionSharePayload(
            file: artwork.makeFile(),
            text: "\(promo.title)\(code) — \(venueName)"
        )
    }
}

private struct PromotionSharePayload: Identifiable {
    let id = UUID()
    let file: URL?
    let text: String
}

private struct PromotionShareSheet: UIViewControllerRepresentable {
    let payload: PromotionSharePayload

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let items: [Any] = payload.file.map { [$0 as Any] } ?? [payload.text]
        let controller = UIActivityViewController(activityItems: items, applicationActivities: nil)
        let file = payload.file
        controller.completionWithItemsHandler = { _, _, _, _ in
            if let file { try? FileManager.default.removeItem(at: file.deletingLastPathComponent()) }
        }
        return controller
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

private struct PromotionShareArtwork: View {
    let promo: PromotionCard
    let venueName: String
    let photo: UIImage?
    let logo: UIImage?

    private let green = Color(red: 26 / 255, green: 122 / 255, blue: 26 / 255)
    private let wash = Color(red: 236 / 255, green: 248 / 255, blue: 236 / 255)
    private let backdrop = Color(red: 232 / 255, green: 228 / 255, blue: 219 / 255)
    private let stubWidth: CGFloat = 88

    var body: some View {
        HStack(spacing: 0) {
            stub
            VStack(alignment: .leading, spacing: 6) {
                if photo != nil {
                    Text(promo.badgeLabel).font(.system(size: 11, weight: .semibold))
                        .padding(4).foregroundStyle(green).background(wash, in: Capsule())
                }
                Text(promo.title).font(.system(size: 15, weight: .semibold))
                if let description = promo.description_ {
                    Text(description).font(.system(size: 13)).foregroundStyle(.secondary)
                }
                if promo.isRedeemableCoupon, let code = promo.code {
                    Text("Código  \(code)").font(.system(size: 13, weight: .bold, design: .monospaced))
                        .padding(6).foregroundStyle(green).background(wash, in: .rect(cornerRadius: 6))
                }
                if let validity = promo.validityLabel {
                    Text(validity).font(.system(size: 11, weight: .medium)).foregroundStyle(.secondary)
                }
                if let terms = promo.terms {
                    Text(terms).font(.system(size: 10)).foregroundStyle(.secondary)
                }
                if photo != nil {
                    Text(venueName).font(.system(size: 11, weight: .semibold))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
        }
        .fixedSize(horizontal: false, vertical: true)
        .frame(width: 320)
        .background(alignment: .leading) {
            GeometryReader { geometry in
                if let photo {
                    Image(uiImage: photo).resizable().scaledToFill()
                        .frame(width: stubWidth, height: geometry.size.height)
                        .clipped()
                } else {
                    (promo.isRedeemableCoupon ? green : wash).frame(width: stubWidth)
                }
            }
        }
        .background(.white)
        .overlay {
            Canvas { context, size in
                let seam = Path { path in
                    path.move(to: CGPoint(x: stubWidth, y: 0))
                    path.addLine(to: CGPoint(x: stubWidth, y: size.height))
                }
                context.stroke(seam, with: .color(backdrop), style: StrokeStyle(lineWidth: 1, dash: [3, 3]))
                for y in [CGFloat.zero, size.height] {
                    let notch = Path(ellipseIn: CGRect(x: stubWidth - 5, y: y - 5, width: 10, height: 10))
                    context.fill(notch, with: .color(backdrop))
                }
            }
        }
        .clipShape(.rect(cornerRadius: 15))
        .environment(\.colorScheme, .light)
        .environment(\.dynamicTypeSize, .medium)
    }

    private var stub: some View {
        VStack(spacing: 4) {
            if photo == nil {
                Text(promo.isRedeemableCoupon ? "CUPÓN" : "OFERTA").font(.system(size: 10, weight: .semibold))
                Text(promo.badgeLabel).font(.system(size: 23, weight: .heavy))
                if let logo {
                    Image(uiImage: logo).resizable().scaledToFit().frame(width: 36, height: 36)
                } else {
                    Text(venueName.first(where: { $0.isLetter || $0.isNumber })?.uppercased() ?? "•")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(green)
                        .frame(width: 30, height: 30)
                        .background(.white, in: Circle())
                }
                Text(venueName).font(.system(size: 10, weight: .medium))
            }
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(promo.isRedeemableCoupon ? .white : green)
        .padding(photo == nil ? 8 : 0)
        .frame(width: stubWidth)
    }

    static func loadImage(_ rawUrl: String?) async -> UIImage? {
        guard let rawUrl, let url = URL(string: rawUrl), url.scheme == "https" else { return nil }
        var request = URLRequest(url: url)
        request.timeoutInterval = 5
        guard let (data, response) = try? await URLSession.shared.data(for: request),
              let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode),
              let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateThumbnailAtIndex(source, 0, [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 768,
              ] as CFDictionary) else { return nil }
        return UIImage(cgImage: image)
    }

    @MainActor
    func makeFile() -> URL? {
        let renderer = ImageRenderer(content: self)
        renderer.scale = 3
        guard let ticket = renderer.uiImage, ticket.size.height > 0 else { return nil }

        let size = CGSize(width: 1080, height: 1080)
        let scale = min(960 / ticket.size.width, 920 / ticket.size.height)
        let width = ticket.size.width * scale
        let height = ticket.size.height * scale
        let frame = CGRect(x: (1080 - width) / 2, y: (1080 - height) / 2, width: width, height: height)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        let square = UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor(red: 232 / 255, green: 228 / 255, blue: 219 / 255, alpha: 1).setFill()
            context.fill(CGRect(origin: .zero, size: size))
            ticket.draw(in: frame)
            let label = "Vive Valle Norte" as NSString
            let attributes: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 17, weight: .medium),
                .foregroundColor: UIColor(red: 176 / 255, green: 170 / 255, blue: 159 / 255, alpha: 1),
            ]
            label.draw(at: CGPoint(x: (1080 - label.size(withAttributes: attributes).width) / 2,
                                   y: frame.maxY + 19), withAttributes: attributes)
        }
        guard let png = square.pngData() else { return nil }
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        let file = folder.appendingPathComponent("cupon.png")
        do {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            try png.write(to: file, options: .atomic)
            return file
        } catch {
            try? FileManager.default.removeItem(at: folder)
            return nil
        }
    }
}
