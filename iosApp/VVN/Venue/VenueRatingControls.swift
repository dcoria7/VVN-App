import SwiftUI
import VvnKit

struct VenueRatingControls: View {
    let state: VenueVotingState
    let onOpen: () -> Void
    let onSubmit: (Int) -> Void

    var body: some View {
        if state.isAvailable {
            if state.isOpen { controls }
            else {
                Button("Calificar negocio", action: onOpen)
                    .frame(minHeight: minTouchTarget)
            }
        }
    }

    @ViewBuilder
    private var controls: some View {
        let mine = Int(state.myStars)
        if state.hasLoaded {
            Text(mine > 0 ? "Tu calificación: \(mine) de 5" : "Califica este negocio")
                .font(.subheadline)
                .fontWeight(.semibold)
            HStack(spacing: 0) {
                ForEach(1...5, id: \.self) { stars in
                    Button { onSubmit(stars) } label: {
                        Image(systemName: stars <= mine ? "star.fill" : "star")
                            .font(.title3)
                            .foregroundStyle(stars <= mine ? Brand.green : Brand.secondaryText)
                            .frame(width: minTouchTarget, height: minTouchTarget)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(stars == 1 ? "1 estrella" : "\(stars) estrellas")
                    .accessibilityAddTraits(stars == mine ? .isSelected : [])
                }
            }
            .disabled(!state.canSubmit)
        }

        if state.isLoading || state.isSaving {
            ProgressView(state.isSaving ? "Guardando calificación…" : "Consultando tu calificación…")
                .font(.footnote)
        }
        if let error = state.error {
            Text(error.message).font(.footnote).foregroundStyle(Brand.secondaryText)
            if !state.hasLoaded && error.isRetryable {
                Button("Reintentar", action: onOpen).frame(minHeight: minTouchTarget)
            }
        }
    }
}
