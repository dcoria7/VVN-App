import SwiftUI

/// Opens the business on Google Maps to leave a review. Shown only for Pro venues.
struct GoogleReviewButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: "star.fill")
                    .foregroundStyle(Color(hex: 0xF5A800))
                    .accessibilityHidden(true)
                Text("Calificar en Google Maps")
                    .multilineTextAlignment(.center)
                Image(systemName: "arrow.up.right")
                    .font(.footnote.weight(.semibold))
                    .accessibilityHidden(true)
            }
            .font(.callout.weight(.semibold))
            .foregroundStyle(.primary)
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 48)
            .overlay { Capsule().strokeBorder(.primary, lineWidth: 1.5) }
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("venue-google-review")
    }
}
