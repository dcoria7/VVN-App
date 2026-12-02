import SwiftUI
import VvnKit

/// Minimum iOS touch target size.
let minTouchTarget: CGFloat = 44

/// Show the Spanish error message from the shared layer and offer retry when appropriate.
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

/// Search empty state with a way to clear the query.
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

/// Loading skeleton.
///
/// Use `.redacted(reason: .placeholder)` to preview the incoming layout while respecting
/// the system's Reduce Motion setting.
struct ExploreSkeleton: View {
    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Abiertos ahora").font(.title3).fontWeight(.bold)
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(0..<6, id: \.self) { _ in
                    RoundedRectangle(cornerRadius: 18)
                        .fill(Brand.surfaceMuted)
                        .aspectRatio(4.0 / 3.0, contentMode: .fit)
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

/// Remote image with a loading placeholder and a fallback on failure.
///
/// Draw inside a `Color.clear` overlay so the parent sets the size. A standalone `Image`
/// with `scaledToFill()` can use its intrinsic width and push a grid cell beyond its
/// column. The overlay fills and clips to the assigned bounds.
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
