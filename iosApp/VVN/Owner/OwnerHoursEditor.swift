import SwiftUI

private struct OwnerInterval: Codable, Equatable {
    var open = "09:00"
    var close = "18:00"
}
private struct OwnerDay: Codable, Equatable {
    var closed = false
    var open = "09:00"
    var close = "18:00"
    var intervals: [OwnerInterval]?
}
struct OwnerHoursEditor: View {
    let onChange: (String) -> Void
    let focus: FocusState<String?>.Binding
    @State private var enabled: Bool
    @State private var days: [OwnerDay]
    private let labels = ["Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"]
    init(value: String, focus: FocusState<String?>.Binding, onChange: @escaping (String) -> Void) {
        self.onChange = onChange; self.focus = focus
        let parsed = try? JSONDecoder().decode([OwnerDay].self, from: Data(value.utf8))
        _enabled = State(initialValue: parsed?.count == 7)
        _days = State(initialValue: parsed?.count == 7 ? parsed! : Array(repeating: OwnerDay(), count: 7))
    }
    var body: some View {
        Section { Toggle("Horario semanal", isOn: $enabled) }
        if enabled {
            ForEach(0..<7, id: \.self) { day in
                Section(labels[day]) {
                    Toggle("Cerrado", isOn: $days[day].closed)
                    if !days[day].closed {
                        let intervals = days[day].intervals ?? [OwnerInterval(open: days[day].open, close: days[day].close)]
                        ForEach(intervals.indices, id: \.self) { index in
                            HStack {
                                TextField("Abre (HH:mm)", text: binding(day, index, true)).keyboardType(.numbersAndPunctuation)
                                    .focused(focus, equals: "hours-\(day)-\(index)-open")
                                Text("–")
                                TextField("Cierra (HH:mm)", text: binding(day, index, false)).keyboardType(.numbersAndPunctuation)
                                    .focused(focus, equals: "hours-\(day)-\(index)-close")
                                if intervals.count > 1 { Button("Quitar") { var next = intervals; next.remove(at: index); setIntervals(day, next) }.font(.caption) }
                            }
                        }
                        if intervals.count < 3 { Button("Agregar intervalo") { setIntervals(day, intervals + [OwnerInterval(open: "16:00", close: "20:00")]) } }
                    }
                    Button("Copiar a todos los días") { days = Array(repeating: days[day], count: 7) }
                }
            }
        }
        Section { Text("Usa HH:mm en formato de 24 horas. Un cierre anterior a la apertura corresponde al día siguiente.").font(.footnote).foregroundStyle(.secondary) }
        .onChange(of: days) { _, _ in emit() }
        .onChange(of: enabled) { _, _ in emit() }
    }
    private func binding(_ day: Int, _ index: Int, _ opening: Bool) -> Binding<String> {
        Binding(get: {
            let values = days[day].intervals ?? [OwnerInterval(open: days[day].open, close: days[day].close)]
            return opening ? values[index].open : values[index].close
        }, set: { value in
            var values = days[day].intervals ?? [OwnerInterval(open: days[day].open, close: days[day].close)]
            if opening { values[index].open = value } else { values[index].close = value }
            setIntervals(day, values)
        })
    }
    private func setIntervals(_ day: Int, _ values: [OwnerInterval]) {
        days[day].intervals = values; days[day].open = values[0].open; days[day].close = values[0].close
    }
    private func emit() {
        if !enabled { onChange("null"); return }
        if let data = try? JSONEncoder().encode(days) { onChange(String(decoding: data, as: UTF8.self)) }
    }
}
