import SwiftUI
import VvnKit

struct TodayStorySelection: Identifiable {
    let id: String
    let stories: [TodayStory]
}

struct TodayStoriesRow: View {
    let stories: [TodayStory]
    let seen: [String: Int64]
    let onSelect: (TodayStory) -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ScrollView(.horizontal) {
                LazyHStack(alignment: .top, spacing: 16) {
                    ForEach(stories, id: \.id) { story in
                        let viewed = seen[story.id] != nil
                        Button { onSelect(story) } label: {
                            VStack(spacing: 8) {
                                RemoteImage(url: story.imageUrl) { Brand.surfaceMuted }
                                    .frame(width: 72, height: 72).clipShape(.circle)
                                    .padding(4).overlay(Circle().strokeBorder(viewed ? Color.secondary : Brand.green, lineWidth: 2))
                                Text(story.venueName).font(.caption).foregroundStyle(Brand.charcoal)
                                    .lineLimit(2, reservesSpace: true).multilineTextAlignment(.center)
                                    .fixedSize(horizontal: false, vertical: true)
                            }.frame(width: 88)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Ver historia de \(story.venueName)")
                        .accessibilityValue(viewed ? "Vista" : "Sin ver")
                        .accessibilityIdentifier("today-story-\(story.venueId)")
                    }
                }.padding(.horizontal, 16).padding(.vertical, 4)
            }.scrollIndicators(.hidden)
        }
    }
}

struct TodayStoryViewer: View {
    let selection: TodayStorySelection
    let onViewed: (TodayStory) -> Void
    let onOpenVenue: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase
    @State private var index: Int
    @State private var progress = 0.0
    @State private var paused = false
    @State private var interacting = false
    @State private var ready = false
    @State private var dragY: CGFloat = 0

    init(selection: TodayStorySelection, onViewed: @escaping (TodayStory) -> Void, onOpenVenue: @escaping (String) -> Void) {
        self.selection = selection
        self.onViewed = onViewed
        self.onOpenVenue = onOpenVenue
        _index = State(initialValue: selection.stories.firstIndex { $0.id == selection.id } ?? 0)
    }

    private var story: TodayStory { selection.stories[index] }

    var body: some View {
        let displayedStory = story
        VStack(spacing: 0) {
            HStack(spacing: 4) {
                ForEach(selection.stories.indices, id: \.self) { position in
                    ProgressView(value: position < index ? 1 : (position == index ? progress : 0))
                        .tint(.white).accessibilityHidden(true)
                }
            }
            .padding(.horizontal, 12)
            .padding(.top, 8)

            HStack {
                Text(story.venueName).font(.headline).lineLimit(2)
                Spacer()
                Button { paused.toggle() } label: {
                    Image(systemName: paused ? "play.fill" : "pause.fill")
                        .font(.subheadline).frame(width: 44, height: 44)
                }
                .accessibilityLabel(paused ? "Reanudar historia" : "Pausar historia")
                .accessibilityIdentifier("story-pause")
                Button { dismiss() } label: {
                    Image(systemName: "xmark").frame(width: 44, height: 44)
                }
                .accessibilityLabel("Cerrar historia")
                .accessibilityIdentifier("story-close")
            }
            .buttonStyle(.plain)
            .padding(.leading, 16).padding(.trailing, 4)

            PhotoZoomView(
                onDrag: { dragY = $0 },
                onDismiss: { dismiss() },
                onTap: { if $0 { next() } else { previous() } },
                onInteraction: { interacting = $0 },
                photo: ViewerPhoto(
                    url: displayedStory.imageUrl,
                    label: "Foto de la historia de \(displayedStory.venueName)",
                    onLoad: {
                        guard story.id == displayedStory.id, !ready,
                              Double(displayedStory.expiresAtMillis) > Date().timeIntervalSince1970 * 1000 else { return }
                        ready = true
                        onViewed(displayedStory)
                    }
                )
            )
            .id(displayedStory.id)

            VStack(spacing: 12) {
                if let text = story.text {
                    ViewThatFits(in: .vertical) {
                        Text(text).fixedSize(horizontal: false, vertical: true)
                        ScrollView { Text(text).frame(maxWidth: .infinity, alignment: .leading) }
                    }
                    .frame(maxWidth: .infinity, maxHeight: 104, alignment: .leading)
                }
                Button("Ver negocio") { onOpenVenue(story.venueId) }
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 18)
                    .frame(minHeight: 44)
                    .background(.white.opacity(0.16), in: Capsule())
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("story-open-venue")
            }
            .padding(12)
        }
        .offset(y: dragY)
        .foregroundStyle(.white).tint(.white)
        .background(.black)
        .accessibilityAction(.escape) { dismiss() }
        .accessibilityAction(named: Text("Historia anterior")) { previous() }
        .accessibilityAction(named: Text("Siguiente historia")) { next() }
        .task(id: displayedStory.id) { await runTimer(for: displayedStory) }
    }

    private func previous() {
        if index > 0 { go(to: index - 1) }
    }

    private func next() {
        if index + 1 < selection.stories.count { go(to: index + 1) } else { dismiss() }
    }

    private func go(to position: Int) {
        dragY = 0
        ready = false
        progress = 0
        interacting = false
        index = position
    }

    private func runTimer(for displayedStory: TodayStory) async {
        var last = ContinuousClock.now
        while !Task.isCancelled {
            do { try await Task.sleep(for: .milliseconds(50)) } catch { return }
            guard story.id == displayedStory.id else { return }
            let now = ContinuousClock.now
            let interval = (now - last).components
            let elapsed = min(Double(interval.seconds) + Double(interval.attoseconds) / 1e18, 0.25)
            last = now
            if scenePhase != .active { continue }
            if Date().timeIntervalSince1970 * 1000 >= Double(displayedStory.expiresAtMillis) { next(); return }
            if ready && !paused && !interacting {
                progress = min(1, progress + elapsed / StoryPlayback.shared.durationSeconds)
                if progress >= 1 { next(); return }
            }
        }
    }
}
