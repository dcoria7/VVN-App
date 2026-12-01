import SwiftUI
import VvnKit

struct TodayStorySelection: Identifiable {
    let id: String
    let stories: [TodayStory]
}

struct TodayStoriesRow: View {
    let stories: [TodayStory]
    let onSelect: (TodayStory) -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ScrollView(.horizontal) {
                LazyHStack(alignment: .top, spacing: 16) {
                    ForEach(stories, id: \.id) { story in
                        Button { onSelect(story) } label: {
                            VStack(spacing: 8) {
                                RemoteImage(url: story.imageUrl) { Brand.surfaceMuted }
                                    .frame(width: 72, height: 72).clipShape(.circle)
                                    .padding(4).overlay(Circle().stroke(Brand.green, lineWidth: 2))
                                Text(story.venueName).font(.caption).foregroundStyle(Brand.charcoal)
                                    .lineLimit(2).multilineTextAlignment(.center)
                            }.frame(width: 88)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Ver historia de \(story.venueName)")
                        .accessibilityIdentifier("today-story-\(story.venueId)")
                    }
                }.padding(.horizontal, 16)
            }.scrollIndicators(.hidden)
        }
    }
}

struct TodayStoryViewer: View {
    let selection: TodayStorySelection
    let onOpenVenue: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @State private var index: Int
    @State private var progress = 0.0
    @State private var paused = false
    @State private var ready = false
    @State private var imageAttempt = UUID()

    init(selection: TodayStorySelection, onOpenVenue: @escaping (String) -> Void) {
        self.selection = selection
        self.onOpenVenue = onOpenVenue
        _index = State(initialValue: selection.stories.firstIndex { $0.id == selection.id } ?? 0)
    }

    private var story: TodayStory { selection.stories[index] }

    var body: some View {
        VStack(spacing: 16) {
            HStack(spacing: 4) {
                ForEach(selection.stories.indices, id: \.self) { position in
                    ProgressView(value: position < index ? 1 : (position == index ? progress : 0))
                        .tint(.white).accessibilityHidden(true)
                }
            }
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(story.venueName).font(.headline).lineLimit(2)
                    Text("Historia \(index + 1) de \(selection.stories.count)").font(.caption).foregroundStyle(.white.opacity(0.7))
                }
                Spacer()
                Button { paused.toggle() } label: {
                    Image(systemName: paused ? "play.fill" : "pause.fill")
                        .foregroundStyle(.white).frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(paused ? "Reanudar historia" : "Pausar historia")
                .accessibilityIdentifier("story-pause")
                Button { dismiss() } label: { Image(systemName: "xmark").foregroundStyle(.white).frame(width: 44, height: 44) }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Cerrar historia").accessibilityIdentifier("story-close")
            }
            GeometryReader { geometry in
                AsyncImage(url: URL(string: story.imageUrl)) { phase in
                    switch phase {
                    case .success(let image):
                        image.resizable().scaledToFit()
                            .frame(width: geometry.size.width, height: geometry.size.height)
                            .onAppear { ready = true }
                    case .failure:
                        VStack(spacing: 12) {
                            Text("No pudimos cargar la foto")
                            Button("Reintentar") { imageAttempt = UUID() }.frame(minHeight: 44)
                        }.frame(width: geometry.size.width, height: geometry.size.height)
                    default:
                        RoundedRectangle(cornerRadius: 18).fill(.white.opacity(0.12))
                            .frame(width: geometry.size.width, height: geometry.size.height)
                    }
                }
                .id("\(story.id):\(imageAttempt)")
            }
            .accessibilityLabel("Foto de la historia de \(story.venueName)")
            if let text = story.text {
                ScrollView { Text(text).font(.body).frame(maxWidth: .infinity, alignment: .leading) }
                    .frame(maxHeight: 110)
            }
            HStack {
                Button("Anterior") { previous() }.disabled(index == 0)
                    .foregroundStyle(index > 0 ? Color.white : Color.gray).frame(minHeight: 44)
                Spacer()
                Button("Ver negocio") { onOpenVenue(story.venueId) }
                    .buttonStyle(.bordered).frame(minHeight: 44).accessibilityIdentifier("story-open-venue")
                Spacer()
                Button(index + 1 == selection.stories.count ? "Finalizar" : "Siguiente") { next() }.frame(minHeight: 44)
            }.font(.subheadline)
        }
        .padding(16).foregroundStyle(.white).tint(.white).background(.black)
        .onChange(of: story.id) { _, _ in progress = 0; ready = false }
        .task(id: story.id) { await runTimer() }
    }

    private func previous() {
        if index > 0 { index -= 1 }
    }
    private func next() {
        if index + 1 < selection.stories.count { index += 1 } else { dismiss() }
    }
    private func runTimer() async {
        var last = Date()
        while !Task.isCancelled {
            do { try await Task.sleep(for: .milliseconds(50)) } catch { return }
            let now = Date()
            let elapsed = max(0, min(now.timeIntervalSince(last), 0.25))
            last = now
            if now.timeIntervalSince1970 * 1000 >= Double(story.expiresAtMillis) { next(); return }
            if ready && !paused && scenePhase == .active {
                progress = min(1, progress + elapsed / StoryPlayback.shared.durationSeconds)
                if progress >= 1 { next(); return }
            }
        }
    }
}
