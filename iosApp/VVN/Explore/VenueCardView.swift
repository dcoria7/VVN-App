import SwiftUI
import VvnKit

/// Tarjeta de negocio: foto 3:4 con degradado y el texto encima.
/// Un negocio cerrado va atenuado y en escala de grises: el color se reserva
/// para lo que el vecino puede visitar ahora.
struct VenueCardView: View {
    let card: VenueCard

    private var accessibilityText: String {
        var parts = [card.name, card.isOpen ? "abierto" : "cerrado"]
        if let plaza = card.plazaName { parts.append("en \(plaza)") }
        if let avg = card.ratingAvgLabel { parts.append("calificación \(avg) de 5") }
        if card.hasPromo { parts.append("tiene oferta") }
        return parts.joined(separator: ", ")
    }

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            RemoteImage(url: card.imageUrl) {
                ZStack {
                    Brand.surfaceMuted
                    Image(systemName: "storefront")
                        .font(.title)
                        .foregroundStyle(Brand.secondaryText.opacity(0.5))
                }
            }
            .saturation(card.isOpen ? 1 : 0)
            .opacity(card.isOpen ? 1 : 0.55)

            // Sin este degradado el texto blanco se pierde en fotos claras.
            LinearGradient(
                stops: [
                    .init(color: .clear, location: 0),
                    .init(color: .black.opacity(0.10), location: 0.48),
                    .init(color: .black.opacity(0.82), location: 1),
                ],
                startPoint: .top,
                endPoint: .bottom,
            )

            VStack(alignment: .leading, spacing: 3) {
                if card.plazaName != nil || card.ratingAvgLabel != nil {
                    HStack(spacing: 4) {
                        if let plaza = card.plazaName { PlazaChip(name: plaza) }
                        RatingBadge(avgLabel: card.ratingAvgLabel, count: Int(card.ratingCount))
                    }
                }
                Text(card.name)
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(.white)
                    .lineLimit(2)
                if let sub = card.sub {
                    Text(sub)
                        .font(.caption2)
                        .foregroundStyle(.white.opacity(0.72))
                        .lineLimit(1)
                }
            }
            .padding(12)

            VStack {
                HStack(alignment: .top) {
                    if card.hasPromo { PromoBadge() }
                    Spacer(minLength: 0)
                    StatusPill(status: card.status, compact: true)
                }
                Spacer(minLength: 0)
            }
            .padding(8)
        }
        .aspectRatio(3.0 / 4.0, contentMode: .fit)
        .clipShape(.rect(cornerRadius: 18))
        .contentShape(.rect)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }
}

/// Tarjeta de parque. Sin estado abierto/cerrado: un parque no cierra.
struct ParqueCardView: View {
    let name: String
    let imageUrl: String?

    var body: some View {
        ZStack(alignment: .bottomLeading) {
            RemoteImage(url: imageUrl) {
                ZStack {
                    Brand.surfaceMuted
                    Image(systemName: "tree")
                        .font(.title)
                        .foregroundStyle(Brand.secondaryText.opacity(0.5))
                }
            }
            LinearGradient(
                stops: [
                    .init(color: .clear, location: 0),
                    .init(color: .black.opacity(0.82), location: 1),
                ],
                startPoint: .top,
                endPoint: .bottom,
            )
            Text(name)
                .font(.subheadline)
                .fontWeight(.semibold)
                .foregroundStyle(.white)
                .lineLimit(2)
                .padding(12)
        }
        .aspectRatio(3.0 / 4.0, contentMode: .fit)
        .clipShape(.rect(cornerRadius: 18))
    }
}
