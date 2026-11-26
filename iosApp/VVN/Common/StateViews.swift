import SwiftUI
import VvnKit

/// Tamaño táctil mínimo en iOS. Regla no negociable.
let minTouchTarget: CGFloat = 44

/// Error con mensaje y reintento. **Nunca una pantalla muerta**: el texto ya
/// viene del núcleo en español y el botón solo aparece si tiene sentido.
struct ErrorStateView: View {
    let error: VvnError
    let onRetry: () -> Void

    var body: some View {
        ContentUnavailableView {
            Label("No pudimos cargar", systemImage: "wifi.exclamationmark")
        } description: {
            Text(error.message)
        } actions: {
            if error.isRetryable {
                Button("Reintentar", action: onRetry)
                    .buttonStyle(.borderedProminent)
                    .tint(Brand.green)
                    .frame(minHeight: minTouchTarget)
            }
        }
    }
}

/// Estado vacío de la búsqueda, con salida.
struct NoResultsView<Suggestions: View>: View {
    let query: String
    let onClearQuery: () -> Void
    @ViewBuilder var suggestions: Suggestions

    var body: some View {
        VStack(spacing: 14) {
            Image(systemName: "magnifyingglass")
                .font(.largeTitle)
                .foregroundStyle(Brand.secondaryText)
            Text("No encontramos nada para “\(query)”.")
                .font(.headline)
                .multilineTextAlignment(.center)
            suggestions
            Button("Limpiar búsqueda", action: onClearQuery)
                .buttonStyle(.bordered)
                .tint(Brand.green)
                .frame(minHeight: minTouchTarget)
        }
        .padding(.vertical, 32)
        .frame(maxWidth: .infinity)
    }
}

/// Esqueleto de carga.
///
/// Se usa `.redacted(reason: .placeholder)` sobre contenido falso en vez de un
/// spinner: se ve la forma de lo que viene, y el sistema ya respeta "reducir
/// movimiento" sin que haya que preguntárselo.
struct ExploreSkeleton: View {
    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Abiertos ahora").font(.title3).fontWeight(.bold)
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(0..<6, id: \.self) { _ in
                    RoundedRectangle(cornerRadius: 18)
                        .fill(Brand.surfaceMuted)
                        .aspectRatio(3.0 / 4.0, contentMode: .fit)
                }
            }
        }
        .padding(.horizontal, 16)
        .redacted(reason: .placeholder)
        .accessibilityLabel("Cargando negocios")
    }
}

struct DetailSkeleton: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            RoundedRectangle(cornerRadius: 18)
                .fill(Brand.surfaceMuted)
                .aspectRatio(16.0 / 11.0, contentMode: .fit)
            Text("Nombre del negocio").font(.title2).fontWeight(.bold)
            Text("Una descripción de ejemplo que ocupa dos renglones completos para que el esqueleto tenga la altura correcta.")
                .font(.body)
        }
        .padding(16)
        .redacted(reason: .placeholder)
        .accessibilityLabel("Cargando la ficha")
    }
}

/// Imagen remota con marcador mientras carga y respaldo si falla.
///
/// Clave: se dibuja dentro de un `Color.clear` en `overlay`, no directamente.
/// Una `Image` con `scaledToFill()` propone su tamaño intrínseco y **arrastra
/// el layout**: dentro de una cuadrícula hace que la celda crezca más ancha que
/// la columna y las tarjetas se salen de la pantalla. Así la imagen solo rellena
/// el espacio que el padre ya decidió, y lo que sobra se recorta.
struct RemoteImage<Placeholder: View>: View {
    let url: String?
    @ViewBuilder var placeholder: Placeholder

    var body: some View {
        Color.clear
            .overlay { content }
            .clipped()
    }

    @ViewBuilder
    private var content: some View {
        if let url, let parsed = URL(string: url) {
            AsyncImage(url: parsed, transaction: .init(animation: .easeOut(duration: 0.18))) { phase in
                switch phase {
                case .success(let image):
                    image.resizable().scaledToFill()
                case .failure:
                    placeholder
                case .empty:
                    Brand.surfaceMuted
                @unknown default:
                    placeholder
                }
            }
        } else {
            placeholder
        }
    }
}
