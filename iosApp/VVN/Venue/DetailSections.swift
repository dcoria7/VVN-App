import SwiftUI
import VvnKit

/// Contenedor blanco de sección, el de la web.
struct SectionCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Brand.surface, in: .rect(cornerRadius: 20))
        .padding(.horizontal, 12)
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
        .padding(.horizontal, 12)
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
