import SwiftUI
import VvnKit

struct VenueRatingControls: View {
    let state: VenueVotingState
    let onOpen: () -> Void
    let onSubmit: (Int) -> Void

    var body: some View {
        if state.isAvailable {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 2) {
                    ForEach(1...5, id: \.self) { stars in
                        Button { onSubmit(stars) } label: {
                            Image(systemName: stars <= Int(state.myStars) ? "star.fill" : "star")
                                .font(.system(size: 28))
                                .foregroundStyle(Brand.green)
                                .frame(width: minTouchTarget, height: minTouchTarget)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .disabled(!state.canSubmit)
                        .accessibilityLabel(stars == 1 ? "1 estrella" : "\(stars) estrellas")
                        .accessibilityAddTraits(stars == Int(state.myStars) ? .isSelected : [])
                    }
                }
                if state.isLoading || state.isSaving {
                    ProgressView(state.isSaving ? "Guardando calificación…" : "Consultando tu calificación…")
                        .font(.footnote)
                } else {
                    Text(state.myStars > 0 ? "Tu calificación: \(state.myStars) de 5. Toca otra estrella para cambiarla." : "Toca una estrella para calificar.")
                        .font(.footnote).foregroundStyle(Brand.secondaryText)
                }
                if let error = state.error {
                    Text(error.message).font(.footnote).foregroundStyle(Brand.secondaryText)
                    if !state.hasLoaded && error.isRetryable {
                        Button("Reintentar", action: onOpen).frame(minHeight: minTouchTarget)
                    }
                }
            }
            .task { onOpen() }
        }
    }
}
