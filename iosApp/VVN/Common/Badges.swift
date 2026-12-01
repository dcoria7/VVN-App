import SwiftUI
import VvnKit

/// Pastilla de estado abierto/cerrado.
///
/// Lleva etiqueta accesible propia: el color por sí solo no comunica. Un lector
/// de pantalla tiene que decir "Abierto", y alguien con daltonismo no debe
/// depender del verde contra el gris.
struct StatusPill: View {
    let status: VenueStatus
    var compact: Bool = false

    private var isOpen: Bool { status == .open }
    private var label: String { isOpen ? "Abierto" : "Cerrado" }

    var body: some View {
        Text(label)
            .font(compact ? .caption2 : .caption)
            .fontWeight(.semibold)
            .foregroundStyle(.white)
            .padding(.horizontal, compact ? 9 : 11)
            .padding(.vertical, compact ? 4 : 5)
            .background(isOpen ? Brand.greenLight : Brand.closedChip, in: .capsule)
            .accessibilityLabel(label)
    }
}

/// Badge "Oferta", ámbar como en la web.
struct PromoBadge: View {
    var body: some View {
        Label("Oferta", systemImage: "tag")
            .font(.caption2)
            .fontWeight(.semibold)
            .foregroundStyle(.white)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(Brand.offerPill, in: .capsule)
            .accessibilityLabel("Tiene oferta vigente")
    }
}

/// Promedio de calificación. El núcleo ya decidió si se muestra: si el promedio
/// llega en `nil`, es que no hay los 3 votos del umbral y aquí no se pinta nada.
struct RatingBadge: View {
    let avgLabel: String?
    let count: Int
    var onSurface: Bool = false

    var body: some View {
        if let avgLabel {
            HStack(spacing: 2) {
                Image(systemName: "star.fill").font(.system(size: 9))
                Text(avgLabel).font(.caption2).fontWeight(.bold)
            }
            .foregroundStyle(Brand.greenLight)
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(
                onSurface ? AnyShapeStyle(Brand.greenWash) : AnyShapeStyle(.white.opacity(0.92)),
                in: .capsule,
            )
            .accessibilityLabel("Calificación \(avgLabel) de 5, \(count) votos")
        }
    }
}

/// Etiqueta de plaza sobre la foto de la tarjeta.
struct PlazaChip: View {
    let name: String

    var body: some View {
        Text(name)
            .font(.caption2)
            .fontWeight(.semibold)
            .lineLimit(1)
            .foregroundStyle(Brand.greenLight)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(.white.opacity(0.92), in: .capsule)
    }
}

/// Pastilla del giro, con punto de color. En la ficha.
struct CategoryPill: View {
    let label: String

    var body: some View {
        HStack(spacing: 6) {
            Circle().fill(Brand.green).frame(width: 6, height: 6)
            Text(label).font(.caption).fontWeight(.semibold)
        }
        .foregroundStyle(Brand.secondaryText)
        .padding(.horizontal, 11)
        .padding(.vertical, 6)
        .overlay(Capsule().stroke(Brand.hairlineStrong, lineWidth: 1.5))
    }
}

/// Pastilla de vigencia de una promoción. Ámbar si está por terminar.
struct ValidityPill: View {
    let label: String
    let isEndingSoon: Bool

    var body: some View {
        Text(label)
            .font(.caption)
            .fontWeight(.medium)
            .foregroundStyle(isEndingSoon ? Brand.amberText : Brand.secondaryText)
            .padding(.horizontal, isEndingSoon ? 8 : 0)
            .padding(.vertical, 3)
            .background(isEndingSoon ? AnyShapeStyle(Brand.amberWash) : AnyShapeStyle(.clear), in: .capsule)
    }
}

/// Selector compartido por Explorar y Más, con el mismo tratamiento que web.
struct FraccionamientoSegment: View {
    let zones: [Fraccionamiento]
    let selectedSlug: String?
    let onSelect: (String) -> Void
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        if !zones.isEmpty {
            HStack(spacing: 0) {
                ForEach(zones, id: \.id) { zone in
                    let selected = zone.slug == selectedSlug
                    Button { onSelect(zone.slug) } label: {
                        Text(zone.name)
                            .font(.subheadline.weight(.semibold))
                            .multilineTextAlignment(.center)
                            .foregroundStyle(selected ? .white : (colorScheme == .dark ? Brand.charcoal : Color(hex: 0x113A29)))
                            .padding(.horizontal, 8)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity, minHeight: minTouchTarget)
                            .background(selected ? Brand.greenLight : .clear, in: .rect(cornerRadius: 11))
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selected ? .isSelected : [])
                    .accessibilityIdentifier("fracc-\(zone.slug)")
                }
            }
            .background(Brand.background, in: .rect(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(colorScheme == .dark ? Brand.hairlineStrong : Color(hex: 0xC8BEB1), lineWidth: 1))
        }
    }
}

/// Wordmark oficial de web, en un recurso vectorial para las barras nativas.
struct VvnNavigationLogo: View {
    var body: some View {
        VvnLogo()
            .accessibilityIdentifier("vvn-navigation-logo")
    }
}

struct VvnLogoToolbar: ToolbarContent {
    var body: some ToolbarContent {
        if #available(iOS 26, *) {
            ToolbarItem(placement: .topBarLeading) { VvnNavigationLogo() }
                .sharedBackgroundVisibility(.hidden)
        } else {
            ToolbarItem(placement: .topBarLeading) { VvnNavigationLogo() }
        }
    }
}
