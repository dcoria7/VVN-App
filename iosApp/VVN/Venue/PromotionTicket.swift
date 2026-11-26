import SwiftUI
import VvnKit

/// Tarjeta de oferta o cupón, estilo boleto: talón de valor, perforación y
/// detalle. Es la superficie que paga el negocio Pro, así que conserva el mismo
/// peso visual que en la web.
struct PromotionTicket: View {
    let promo: PromotionCard
    let venueName: String
    let shareUrl: String
    let onCopy: () -> Void

    @State private var copied = false

    var body: some View {
        HStack(spacing: 0) {
            stub
            detail
        }
        .background(Brand.surface, in: .rect(cornerRadius: 18))
        .clipShape(.rect(cornerRadius: 18))
        .padding(.horizontal, 12)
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
                    // Un toque háptico al copiar: confirma sin robar la vista.
                    .sensoryFeedback(.success, trigger: copied)

                    ShareLink(item: shareText) {
                        Image(systemName: "square.and.arrow.up")
                            .frame(width: minTouchTarget, height: minTouchTarget)
                    }
                    .foregroundStyle(Brand.green)
                    .accessibilityLabel("Compartir cupón")
                }
            } else {
                ShareLink(item: shareText) {
                    Label("Compartir", systemImage: "square.and.arrow.up").font(.footnote)
                }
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

    private var shareText: String {
        let code = promo.code.map { " Código: \($0)." } ?? ""
        let url = AppContainer.shared.shareUrl(shareUrl, promotion: true)
        return "\(promo.title)\(code) — \(venueName)\n\(url)"
    }
}
