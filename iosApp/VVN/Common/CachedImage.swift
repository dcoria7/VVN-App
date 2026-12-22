import ImageIO
import SwiftUI
import UIKit

/// Decoded photos kept in memory, sized for the view that shows them.
///
/// `AsyncImage` keeps nothing decoded: a lazy grid that scrolls a card off screen and back
/// starts over from the gray placeholder even when the bytes are in `URLCache`. This store
/// answers synchronously, so a photo seen before is there on the first frame. It matches
/// what Coil already does on Android.
@MainActor
final class ImageStore {
    static let shared = ImageStore()

    /// Photos of the same URL at different sizes are different entries.
    struct Key: Hashable, Sendable {
        let url: URL
        let width: Int
        let height: Int

        /// Rounds up to steps of 64 px so small layout differences share one entry.
        init(url: URL, size: CGSize, scale: CGFloat) {
            func pixels(_ points: CGFloat) -> Int { Int((points * scale / 64).rounded(.up)) * 64 }
            self.url = url
            width = pixels(size.width)
            height = pixels(size.height)
        }

        fileprivate var cacheKey: NSString { "\(width)x\(height)|\(url.absoluteString)" as NSString }
    }

    private let cache = NSCache<NSString, UIImage>()
    private var inFlight: [Key: Task<UIImage?, Never>] = [:]

    private init() {
        // About 100 grid cards. NSCache also evicts on its own under memory pressure.
        cache.totalCostLimit = 96 * 1024 * 1024
    }

    func cached(_ key: Key) -> UIImage? { cache.object(forKey: key.cacheKey) }

    /// Joins a download already running for the same photo. The download outlives the card
    /// that asked for it, so a fast scroll still leaves the photo ready for the way back.
    func load(_ key: Key) async -> UIImage? {
        if let image = cached(key) { return image }
        if let running = inFlight[key] { return await running.value }

        let task = Task.detached(priority: .userInitiated) { await Self.fetch(key) }
        inFlight[key] = task
        let image = await task.value
        inFlight[key] = nil
        if let image {
            let cost = image.cgImage.map { $0.bytesPerRow * $0.height } ?? 0
            cache.setObject(image, forKey: key.cacheKey, cost: cost)
        }
        return image
    }

    private nonisolated static func fetch(_ key: Key) async -> UIImage? {
        // Uploads get a new URL each time, so a stored photo never goes stale. Skipping
        // revalidation avoids a round trip per photo once its max-age expires.
        let request = URLRequest(url: key.url, cachePolicy: .returnCacheDataElseLoad)
        guard let (data, response) = try? await URLSession.shared.data(for: request) else { return nil }
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) { return nil }
        return downsample(data, toFill: CGSize(width: key.width, height: key.height))
    }

    /// Decodes at the smallest size that still covers `target`, never larger than the original.
    private nonisolated static func downsample(_ data: Data, toFill target: CGSize) -> UIImage? {
        let sourceOptions = [kCGImageSourceShouldCache: false] as CFDictionary
        guard let source = CGImageSourceCreateWithData(data as CFData, sourceOptions),
              let info = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
              var width = info[kCGImagePropertyPixelWidth] as? CGFloat,
              var height = info[kCGImagePropertyPixelHeight] as? CGFloat,
              width > 0, height > 0
        else { return nil }
        // EXIF orientations 5 to 8 are rotated a quarter turn.
        if let orientation = info[kCGImagePropertyOrientation] as? Int, orientation >= 5 {
            swap(&width, &height)
        }

        let ratio = min(1, max(target.width / width, target.height / height))
        let options = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceThumbnailMaxPixelSize: Int((max(width, height) * ratio).rounded(.up)),
        ] as [CFString: Any] as CFDictionary
        return CGImageSourceCreateThumbnailAtIndex(source, 0, options).map { UIImage(cgImage: $0) }
    }
}

/// Same phases as `AsyncImage`, backed by `ImageStore`. Fills the space its parent gives it.
struct CachedImage<Content: View>: View {
    let url: URL
    @ViewBuilder var content: (AsyncImagePhase) -> Content
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        GeometryReader { geometry in
            CachedImageLoader(
                key: ImageStore.Key(url: url, size: geometry.size, scale: displayScale),
                content: content
            )
            .frame(width: geometry.size.width, height: geometry.size.height)
        }
    }
}

private struct CachedImageLoader<Content: View>: View {
    let key: ImageStore.Key
    @ViewBuilder var content: (AsyncImagePhase) -> Content
    /// Holds the photo on screen so an eviction cannot blank a visible card.
    @State private var loaded: (key: ImageStore.Key, image: UIImage?)?

    var body: some View {
        content(phase).task(id: key) { await load() }
    }

    private var phase: AsyncImagePhase {
        if let loaded, loaded.key == key {
            guard let image = loaded.image else { return .failure(URLError(.cannotDecodeContentData)) }
            return .success(Image(uiImage: image))
        }
        return ImageStore.shared.cached(key).map { .success(Image(uiImage: $0)) } ?? .empty
    }

    private func load() async {
        guard key.width > 0, key.height > 0 else { return }
        if let image = ImageStore.shared.cached(key) {
            loaded = (key, image)
            return
        }
        if let loaded, loaded.key == key, loaded.image != nil { return }
        let image = await ImageStore.shared.load(key)
        guard !Task.isCancelled else { return }
        // Fade in only what came from the network. A photo already in memory just appears.
        withAnimation(.easeOut(duration: 0.18)) { loaded = (key, image) }
    }
}
