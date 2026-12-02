import SwiftUI

/// Official logo shared by headers and detail views. The asset catalog selects the legible
/// variant for each appearance.
struct VvnLogo: View {
    var size: CGFloat = 17

    @ScaledMetric private var scale: CGFloat = 1

    var body: some View {
        Image("VvnLogo")
            .renderingMode(.original)
            .resizable()
            .scaledToFit()
            .frame(width: size * scale * 90 / 17, height: size * scale * 42 / 17)
            .accessibilityLabel("Vive Valle Norte, by ClickLocal")
    }
}

#Preview {
    VStack(spacing: 24) {
        VvnLogo()
        VvnLogo(size: 13)
        VvnLogo(size: 28)
    }
    .padding()
}
