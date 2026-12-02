import SwiftUI

/// The placeholder describes the planned feature so an empty screen does not look like an
/// error.
///
/// Routes are already in place. API-backed content can replace the placeholders
/// independently of navigation.
struct ComingSoonView: View {
    let title: String
    let message: String
    let symbol: String

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                Image(systemName: symbol)
                    .font(.system(size: 42))
                    .foregroundStyle(Brand.green.opacity(0.7))
                Text(title).font(.headline)
                Text(message)
                    .font(.callout)
                    .foregroundStyle(Brand.secondaryText)
                    .multilineTextAlignment(.center)
                Text("Próximamente")
                    .font(.caption)
                    .fontWeight(.semibold)
                    .foregroundStyle(Brand.green)
                    .padding(.top, 6)
            }
            .padding(40)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Brand.background)
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}
