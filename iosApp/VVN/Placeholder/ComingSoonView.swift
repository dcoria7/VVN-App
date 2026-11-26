import SwiftUI

/// Placeholder honesto: dice **qué** va a haber aquí y que todavía no está, en
/// vez de dejar una pantalla en blanco que parece un error.
///
/// Las tres pestañas que faltan ya están enrutadas: cuando exista el endpoint
/// que las alimenta, se cambia el contenido y la navegación no se toca.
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
