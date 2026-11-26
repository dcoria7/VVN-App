import SwiftUI

/// Logo de Vive Valle Norte: tres renglones centrados — "Vive" en charcoal,
/// "Valle Norte" en verde, "by ClickLocal" en gris pequeño.
///
/// Igual que en la web (`VvnLogo.tsx`), el wordmark usa una sans en peso negro
/// y no la fuente de la UI. Todo es relativo a `size`, así que escala con
/// Dynamic Type; se usa `@ScaledMetric` para que suba con el ajuste del sistema
/// en vez de quedarse clavado en puntos.
struct VvnLogo: View {
    var size: CGFloat = 17
    var onDark: Bool = false

    @ScaledMetric private var scale: CGFloat = 1

    private var muted: Color { onDark ? .white : Brand.charcoal }
    private var accent: Color { onDark ? .white : Brand.green }
    private var scaled: CGFloat { size * scale }

    var body: some View {
        VStack(spacing: 0) {
            Text("Vive")
                .font(.system(size: scaled, weight: .black, design: .default))
                .foregroundStyle(muted)
            Text("Valle Norte")
                .font(.system(size: scaled, weight: .black, design: .default))
                .foregroundStyle(accent)
            Text("by ClickLocal")
                .font(.system(size: scaled * 0.38, weight: .bold))
                .foregroundStyle(muted.opacity(onDark ? 0.85 : 0.7))
                .padding(.top, scaled * 0.22)
        }
        .lineSpacing(-scaled * 0.08)
        .multilineTextAlignment(.center)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Vive Valle Norte, by ClickLocal")
    }
}

#Preview {
    VStack(spacing: 24) {
        VvnLogo()
        VvnLogo(size: 28)
        VvnLogo(size: 22, onDark: true).padding().background(Brand.green)
    }
    .padding()
}
