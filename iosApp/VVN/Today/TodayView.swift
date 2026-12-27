import Observation
import SwiftUI
import VvnKit

@MainActor
@Observable
private final class TodayModel {
    let core: TodayViewModel
    private(set) var state = initialTodayState()

    init(container: AppContainer = .shared) {
        core = makeTodayViewModel(repository: container.repository)
    }

    func observe() async {
        core.onAppear()
        defer { core.onDisappear() }
        for await update in todayStateFlow(viewModel: core) { state = update }
    }

    func refresh() async {
        core.reload()
        for await update in todayStateFlow(viewModel: core) {
            if !update.isLoading && !update.isRefreshing && !update.isOffersLoading && !update.isPostsLoading && !update.discovery.isLoading { return }
        }
    }
}

struct TodayView: View {
    @Environment(\.openURL) private var openURL
    @State private var model = TodayModel()
    @State private var path = NavigationPath()
    @State private var storySelection: TodayStorySelection?
    @State private var seenStories = UserDefaults.standard.dictionary(forKey: "viewedStories") as? [String: Int64] ?? [:]
    @State private var pendingStoryVenue: String?
    @State private var articleSelection: TodayArticleSelection?
    @State private var entrepreneurSelection: TodayEntrepreneurSelection?
    @State private var sponsoredSelection: TodaySponsoredSelection?
    @State private var pendingSponsoredTarget: SponsoredTarget?
    @State private var noticeSelection: TodayNoticeSelection?
    @State private var viewportSize = CGSize.zero
    @State private var impressionFrames: [String: CGRect] = [:]
    @State private var screenVisible = false
    @State private var campaignError = false

    private func markStoryViewed(_ story: TodayStory) {
        guard seenStories[story.id] == nil else { return }
        let now = Date().timeIntervalSince1970 * 1000
        seenStories = seenStories.filter { Double($0.value) > now }
        seenStories[story.id] = story.expiresAtMillis
        UserDefaults.standard.set(seenStories, forKey: "viewedStories")
    }

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 24) {
                    ForEach(model.state.discovery.visibleSections, id: \.self) { section in
                        discoverSection(section)
                    }
                }
                .padding(.vertical, 16)
            }
            .coordinateSpace(name: "discoverViewport")
            .background {
                GeometryReader { geometry in
                    Color.clear.onAppear { viewportSize = geometry.size }
                        .onChange(of: geometry.size) { _, size in viewportSize = size }
                }
            }
            .onPreferenceChange(DiscoveryFramesKey.self) { frames in
                impressionFrames = frames
                recordVisibleCards(frames)
            }
            .onAppear { screenVisible = true }
            .onDisappear { screenVisible = false }
            .onChange(of: viewportSize) { _, _ in recordVisibleCards(impressionFrames) }
            .onChange(of: screenVisible) { _, _ in recordVisibleCards(impressionFrames) }
            .background(Brand.background)
            .foregroundStyle(Brand.charcoal)
            .tint(Brand.charcoal)
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar(.visible, for: .navigationBar)
            .toolbar {
                if path.isEmpty {
                    VvnLogoToolbar()
                }
            }
            .toolbar(path.count == 0 ? .visible : .hidden, for: .tabBar)
            .navigationDestination(for: PassportDestination.self) { PassportView(destination: $0) }
            .navigationDestination(for: DiscoverCouponsRoute.self) { _ in CouponsView() }
            .navigationDestination(for: VenueRoute.self) { route in
                VenueDetailView(venueId: route.id)
            }
            .refreshable { await model.refresh() }
            .alert("No pudimos abrir el enlace", isPresented: $campaignError) { Button("Aceptar", role: .cancel) {} }
            .task { await model.observe() }
            .sheet(item: $articleSelection, onDismiss: { model.core.closeArticle() }) { _ in
                TodayArticleView(state: model.state, retry: { model.core.retryArticle() })
            }
            .sheet(item: $entrepreneurSelection) { selection in
                TodayEntrepreneurDetail(entry: selection.entry,
                    available: model.state.discovery.entrepreneurs.contains { $0.id == selection.id })
            }
            .sheet(item: $sponsoredSelection, onDismiss: {
                if let target = pendingSponsoredTarget {
                    pendingSponsoredTarget = nil
                    openSponsoredTarget(target)
                }
            }) { selection in
                TodaySponsoredDetail(
                    campaign: selection.campaign,
                    available: model.state.discovery.sponsored.contains { $0.id == selection.id }
                ) {
                    guard let target = model.core.sponsoredOpened(campaignId: selection.id) else { return }
                    pendingSponsoredTarget = target
                    sponsoredSelection = nil
                }
            }
            .sheet(item: $noticeSelection) { notice in
                NavigationStack {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 16) {
                            Text(notice.title).font(.title3.bold()).accessibilityAddTraits(.isHeader)
                            Text(notice.text).font(.body).textSelection(.enabled)
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(20)
                    }
                    .background(Brand.background).foregroundStyle(Brand.charcoal)
                    .navigationTitle("Aviso de la comunidad").navigationBarTitleDisplayMode(.inline)
                    .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Cerrar") { noticeSelection = nil } } }
                }.tint(Brand.charcoal)
            }
            .fullScreenCover(item: $storySelection, onDismiss: {
                if let id = pendingStoryVenue { path.append(VenueRoute(id: id)); pendingStoryVenue = nil }
            }) { selection in
                TodayStoryViewer(selection: selection, onViewed: markStoryViewed) { id in
                    pendingStoryVenue = id
                    storySelection = nil
                }
            }
        }
    }

    @ViewBuilder private func discoverSection(_ section: String) -> some View {
        switch section {
        case "stories": stories
        case "featured_venues": featured
        case "entrepreneurs": entrepreneurs
        case "offers": offers
        case "sponsored": sponsored
        case "community": community
        case "posts":
            TodayEditorialSection(
                title: "Qué pasa en la zona",
                posts: model.state.posts, loading: model.state.isPostsLoading, error: model.state.postsError,
                emptyMessage: "Por el momento no hay publicaciones en la zona.",
                retry: { model.core.retryPosts() }, open: openPost
            )
        case "weekend_plans":
            TodayEmptySection(title: "Planes para el fin de semana", message: "Por el momento no hay planes publicados para este fin de semana.")
        case "passport":
            PassportDiscoverCard()
        default: EmptyView()
        }
    }

    @ViewBuilder private var stories: some View {
        if model.state.stories.isEmpty && model.state.isLoading {
            TodayLoadingSkeleton(kind: .stories, label: "Cargando historias")
        } else if model.state.stories.isEmpty && model.state.error == nil {
            TodayEmptySection(
                title: "", message: "Aún no hay historias de hoy. Las fotos que publiquen los negocios aparecerán aquí durante 24 horas."
            )
        } else if !model.state.stories.isEmpty {
            TodayStoriesRow(stories: model.state.stories, seen: seenStories) { story in
                storySelection = TodayStorySelection(id: story.id, stories: model.state.stories)
            }
        }
        footer.padding(.horizontal, 16)
    }

    @ViewBuilder private var community: some View {
        VStack(alignment: .leading, spacing: 12) {
            if model.state.announcements.isEmpty && !model.state.isLoading && !model.state.isRefreshing && model.state.error == nil {
                TodayEmptySection(title: "En la comunidad", message: "Por el momento no hay avisos publicados.")
            }
            if model.state.announcements.isEmpty && model.state.isLoading {
                Text("En la comunidad").font(.title3.bold()).accessibilityAddTraits(.isHeader).padding(.horizontal, 16)
                TodayLoadingSkeleton(kind: .community, label: "Cargando avisos")
            }
            if !model.state.announcements.isEmpty {
                Text("En la comunidad")
                    .font(.title3.bold())
                    .accessibilityAddTraits(.isHeader)
                    .padding(.horizontal, 16)
                ScrollView(.horizontal) {
                    LazyHStack(alignment: .top, spacing: 12) {
                        ForEach(model.state.announcements, id: \.id) { notice in
                            Button { noticeSelection = TodayNoticeSelection(id: notice.id, title: notice.title, text: notice.text) } label: {
                                TodayNotice(title: notice.title, text: notice.text)
                            }
                            .buttonStyle(.plain)
                            .accessibilityIdentifier("today-notice-\(notice.id)")
                        }
                    }.padding(.horizontal, 16)
                }.scrollIndicators(.hidden)
                    .accessibilityIdentifier("today-community-lane")
            }
        }
    }

    private func openPost(_ post: BlogPost) {
        model.core.openPost(slug: post.slug)
        articleSelection = TodayArticleSelection(id: post.slug)
    }

    private func openCoupons() { path.append(DiscoverCouponsRoute()) }

    private func recordVisibleCards(_ frames: [String: CGRect]) {
        guard screenVisible, viewportSize.width > 0, viewportSize.height > 0 else { return }
        let viewport = CGRect(origin: .zero, size: viewportSize)
        for (key, frame) in frames where frame.width > 0 && frame.height > 0 && frame.intersects(viewport) {
            if key.hasPrefix("featured:") { model.core.featuredShown(placementId: String(key.dropFirst(9))) }
            if key.hasPrefix("sponsored:") { model.core.sponsoredShown(campaignId: String(key.dropFirst(10))) }
        }
    }

    @ViewBuilder private var featured: some View {
        let discovery = model.state.discovery
        if let error = discovery.error { discoveryError(error, retry: { model.core.retryDiscovery() }) }
        if !discovery.featured.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                Text("Negocios destacados").font(.title3.bold()).accessibilityAddTraits(.isHeader).padding(.horizontal, 16)
                ScrollView(.horizontal) {
                    LazyHStack(alignment: .top, spacing: 12) {
                        ForEach(discovery.featured, id: \.placementId) { item in
                            Button {
                                if let id = model.core.featuredOpened(placementId: item.placementId) { path.append(VenueRoute(id: id)) }
                            } label: { VenueCardView(card: item.card).frame(width: max(1, (viewportSize.width - 44) / 2)) }
                            .buttonStyle(.plain)
                            .accessibilityIdentifier("today-featured-\(item.card.id)")
                            .discoveryFrame(id: "featured:\(item.placementId)")
                        }
                        if discovery.hasMoreFeatured {
                            Button("Ver más") { model.core.loadMoreFeatured() }
                                .frame(minWidth: 72, minHeight: 44)
                                .disabled(discovery.isLoading || discovery.isLoadingMoreFeatured || discovery.isLoadingMoreSponsored || discovery.isLoadingMoreEntrepreneurs)
                        }
                    }.padding(.horizontal, 16)
                }.scrollIndicators(.hidden)
                if discovery.isLoadingMoreFeatured { TodayLoadingSkeleton(kind: .featured, label: "Cargando destacados") }
                if let error = discovery.featuredError { discoveryError(error, retry: { model.core.loadMoreFeatured() }) }
            }
            .accessibilityIdentifier("today-featured-lane")
        }
    }

    @ViewBuilder private var entrepreneurs: some View {
        let discovery = model.state.discovery
        if !discovery.entrepreneurs.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                Text("Zona emprendedores").font(.title3.bold()).accessibilityAddTraits(.isHeader).padding(.horizontal, 16)
                ScrollView(.horizontal) {
                    LazyHStack(alignment: .top, spacing: 12) {
                        ForEach(discovery.entrepreneurs, id: \.id) { entry in
                            Button {
                                guard entrepreneurSelection == nil, let current = model.core.entrepreneurOpened(id: entry.id) else { return }
                                entrepreneurSelection = TodayEntrepreneurSelection(entry: current)
                            } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    RemoteImage(url: entry.safeImageUrl()) { Brand.surfaceMuted }
                                        .aspectRatio(4 / 3, contentMode: .fit)
                                        .clipShape(.rect(cornerRadius: 18))
                                        .accessibilityIdentifier("entrepreneur-image-\(entry.id)")
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(entry.name).font(.subheadline.weight(.semibold))
                                            .foregroundStyle(Brand.charcoal).lineLimit(1, reservesSpace: true)
                                        Text(entry.body).font(.caption).foregroundStyle(Brand.secondaryText)
                                            .lineLimit(1, reservesSpace: true)
                                    }
                                }
                                    .frame(width: max(1, (viewportSize.width - 44) / 2), alignment: .leading)
                                    .multilineTextAlignment(.leading)
                                    .fixedSize(horizontal: false, vertical: true)
                                    .contentShape(.rect)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Ver \(entry.name), Zona emprendedores")
                            .accessibilityIdentifier("today-entrepreneur-\(entry.id)")
                        }
                        if discovery.hasMoreEntrepreneurs {
                            Button("Ver más") { model.core.loadMoreEntrepreneurs() }
                                .frame(minWidth: 72, minHeight: minTouchTarget)
                                .disabled(discovery.isLoading || discovery.isLoadingMoreFeatured || discovery.isLoadingMoreSponsored || discovery.isLoadingMoreEntrepreneurs)
                        }
                    }.padding(.horizontal, 16)
                }.scrollIndicators(.hidden)
                if discovery.isLoadingMoreEntrepreneurs { TodayLoadingSkeleton(kind: .featured, label: "Cargando emprendedores") }
                if let error = discovery.entrepreneursError {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(error.message).font(.subheadline).foregroundStyle(Brand.secondaryText)
                        Button("Reintentar emprendedores") { model.core.loadMoreEntrepreneurs() }.frame(minHeight: minTouchTarget)
                    }.padding(.horizontal, 16)
                }
            }.accessibilityIdentifier("today-entrepreneurs-lane")
        }
    }

    @ViewBuilder private var sponsored: some View {
        let discovery = model.state.discovery
        if !discovery.sponsored.isEmpty {
            VStack(alignment: .leading, spacing: 12) {
                ScrollView(.horizontal) {
                    LazyHStack(alignment: .top, spacing: 12) {
                        ForEach(discovery.sponsored, id: \.id) { campaign in
                            Button {
                                guard sponsoredSelection == nil, let detail = model.core.sponsoredDetailOpened(campaignId: campaign.id) else { return }
                                sponsoredSelection = TodaySponsoredSelection(campaign: detail)
                            } label: { TodaySponsoredCard(campaign: campaign) }
                            .buttonStyle(.plain)
                            .accessibilityIdentifier("today-sponsored-\(campaign.id)")
                            .discoveryFrame(id: "sponsored:\(campaign.id)")
                        }
                        if discovery.hasMoreSponsored {
                            Button("Ver más") { model.core.loadMoreSponsored() }
                                .frame(minWidth: 72, minHeight: 44)
                                .disabled(discovery.isLoading || discovery.isLoadingMoreFeatured || discovery.isLoadingMoreSponsored || discovery.isLoadingMoreEntrepreneurs)
                        }
                    }.padding(.horizontal, 16)
                }.scrollIndicators(.hidden)
                if discovery.isLoadingMoreSponsored { TodayLoadingSkeleton(kind: .sponsored, label: "Cargando patrocinados") }
                if let error = discovery.sponsoredError { discoveryError(error, retry: { model.core.loadMoreSponsored() }) }
            }
            .accessibilityIdentifier("today-sponsored-lane")
        }
    }

    private func openSponsoredTarget(_ target: SponsoredTarget) {
        if target.type == "venue", let id = target.venueId { path.append(VenueRoute(id: id)) }
        else if let value = target.safeUrl(), let url = URL(string: value) {
            openURL(url) { accepted in if !accepted { campaignError = true } }
        }
    }

    private func discoveryError(_ error: VvnError, retry: @escaping () -> Void) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(error.message).font(.subheadline).foregroundStyle(Brand.secondaryText)
            Button("Reintentar destacados y patrocinados", action: retry).frame(minHeight: 44)
        }.padding(.horizontal, 16)
    }

    @ViewBuilder private var offers: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Ofertas vigentes").font(.title3.bold()).accessibilityAddTraits(.isHeader)
                .padding(.trailing, 100)
                .frame(maxWidth: .infinity, alignment: .leading)
                .overlay(alignment: .trailing) {
                    Button("Ver todas", action: openCoupons).font(.subheadline)
                        .foregroundStyle(Brand.green)
                        .frame(minHeight: minTouchTarget)
                        .accessibilityIdentifier("today-coupons")
                }
                .padding(.horizontal, 16)
            if model.state.offers.isEmpty && !model.state.isOffersLoading && model.state.offersError == nil {
                TodayEmptySection(title: "", message: "Por el momento no hay ofertas disponibles.")
            }
            if !model.state.offers.isEmpty {
                VStack(alignment: .leading, spacing: 12) {
                    ScrollView(.horizontal) {
                        LazyHStack(alignment: .top, spacing: 12) {
                            ForEach(model.state.offers, id: \.promotion.id) { offer in
                                NavigationLink(value: VenueRoute(id: offer.venueId)) {
                                    TodayOfferCard(offer: offer)
                                }
                                .accessibilityIdentifier("today-offer-\(offer.promotion.id)")
                                .buttonStyle(.plain)
                                .onAppear { model.core.offerShown(id: offer.promotion.id) }
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                    .scrollIndicators(.hidden)
                    .accessibilityIdentifier("today-offers-lane")
                }
            }
            if model.state.isOffersLoading && model.state.offers.isEmpty {
                TodayLoadingSkeleton(kind: .offers, label: "Cargando ofertas")
            }
            if let error = model.state.offersError {
                VStack(alignment: .leading, spacing: 8) {
                    Text("No pudimos actualizar las ofertas").font(.headline)
                    Text(error.message).font(.subheadline).foregroundStyle(Brand.secondaryText)
                    Button("Reintentar ofertas") { model.core.retryOffers() }
                        .frame(minHeight: minTouchTarget)
                }
                .padding(16).frame(maxWidth: .infinity, alignment: .leading)
                .background(Brand.surface, in: .rect(cornerRadius: 18))
                .padding(.horizontal, 16)
            }
        }
    }

    @ViewBuilder private var footer: some View {
        if let error = model.state.error {
            ErrorStateView(error: error) { model.core.retry() }
        } else if model.state.isLoadingMore {
            TodayLoadingSkeleton(kind: .stories, label: "Cargando historias")
        } else if model.state.hasMore && !model.state.isRefreshing {
            Button("Más historias") { model.core.loadMore() }
                .buttonStyle(.bordered).frame(maxWidth: .infinity, minHeight: minTouchTarget)
        }
    }
}

private struct DiscoveryFramesKey: PreferenceKey {
    static var defaultValue: [String: CGRect] { [:] }
    static func reduce(value: inout [String: CGRect], nextValue: () -> [String: CGRect]) { value.merge(nextValue(), uniquingKeysWith: { _, new in new }) }
}

private extension View {
    func discoveryFrame(id: String) -> some View {
        background(GeometryReader { geometry in
            Color.clear.preference(key: DiscoveryFramesKey.self, value: [id: geometry.frame(in: .named("discoverViewport"))])
        })
    }
}

private struct TodaySponsoredCard: View {
    let campaign: SponsoredCampaign
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TodayEditorialCover(url: campaign.imageUrl, aspectRatio: 5 / 3)
            VStack(alignment: .leading, spacing: 6) {
                Text("Patrocinado").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                Text(campaign.title).font(.headline).foregroundStyle(Brand.charcoal).lineLimit(1)
            }.padding(10)
        }
        .frame(width: 241.2)
        .background(Brand.surface, in: .rect(cornerRadius: 18))
        .clipShape(.rect(cornerRadius: 18))
        .multilineTextAlignment(.leading)
        .accessibilityElement(children: .combine)
    }
}

private struct TodayEmptySection: View {
    let title: String
    let message: String
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if !title.isEmpty { Text(title).font(.title3.bold()).accessibilityAddTraits(.isHeader) }
            HStack(alignment: .center, spacing: 14) {
                Text(message).font(.subheadline).foregroundStyle(Brand.secondaryText)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(16).background(Brand.surface, in: .rect(cornerRadius: 18))
        }
        .padding(.horizontal, 16)
    }
}

private struct DiscoverCouponsRoute: Hashable {}

private struct TodayOfferCard: View {
    let offer: TodayOffer
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 284
    /// Top strip where the photo shows without text over it.
    @ScaledMetric(relativeTo: .body) private var imageReveal: CGFloat = 84
    private var description: String {
        offer.promotion.description_?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
    }
    private var price: String {
        let label = offer.promotion.badgeLabel
        return ["promo", "oferta", "cupón", "cupon"].contains(label.lowercased()) ? "" : label
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Color.clear.frame(height: imageReveal).accessibilityHidden(true)
            Text(offer.promotion.title).font(.title2.bold()).foregroundStyle(.white)
                .lineLimit(1, reservesSpace: true)
            Text(price.isEmpty ? "\u{00a0}" : price).font(.title3.bold()).foregroundStyle(.white)
                .lineLimit(1, reservesSpace: true)
                .accessibilityHidden(price.isEmpty)
            Text(description.isEmpty ? "\u{00a0}" : description).font(.subheadline.weight(.semibold)).foregroundStyle(.white)
                .lineLimit(3, reservesSpace: true)
                .accessibilityHidden(description.isEmpty)
            Text(offer.venueName).font(.subheadline.weight(.semibold))
                .foregroundStyle(.white.opacity(0.88)).lineLimit(1)
            Text(offer.promotion.validityLabel ?? "\u{00a0}").font(.caption)
                .foregroundStyle(.white.opacity(0.88)).lineLimit(1, reservesSpace: true)
        }
        .multilineTextAlignment(.leading)
        .padding(14).frame(width: width, alignment: .leading)
        .fixedSize(horizontal: false, vertical: true)
        .background { TodayOfferBackground(url: offer.promotion.imageUrl) }
        .clipShape(.rect(cornerRadius: 22))
        .contentShape(.rect(cornerRadius: 22))
        .accessibilityElement(children: .combine)
    }
}

/// Promotion photo, or the generic VVN image when there is none or it fails to load,
/// under an even dark veil that keeps the white text readable on light photos.
private struct TodayOfferBackground: View {
    let url: String?
    var body: some View {
        RemoteImage(url: url) { generic }
            // Even dark veil over the whole image keeps the white text readable on any photo.
            .overlay { Color.black.opacity(0.6) }
            .accessibilityHidden(true)
    }
    private var generic: some View {
        Image("PromotionGeneric").resizable().scaledToFill()
    }
}

private struct TodayNotice: View {
    let title: String
    let text: String
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 280
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title).font(.headline).foregroundStyle(Brand.charcoal).lineLimit(3)
            Text(text).font(.subheadline).foregroundStyle(Brand.secondaryText).lineLimit(4)
            Text("Leer aviso").font(.caption.weight(.semibold)).foregroundStyle(Brand.charcoal)
        }
        .multilineTextAlignment(.leading)
        .padding(18).frame(width: width, alignment: .leading)
        .background(Brand.surface, in: .rect(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(Brand.green.opacity(0.18), lineWidth: 1))
        .accessibilityElement(children: .combine)
    }
}

private struct TodayNoticeSelection: Identifiable { let id: String; let title: String; let text: String }

private struct TodayArticleSelection: Identifiable { let id: String }

private struct TodayEditorialSection: View {
    let title: String
    let posts: [BlogPost]
    let loading: Bool
    let error: VvnError?
    let emptyMessage: String
    let retry: () -> Void
    let open: (BlogPost) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                Text(title).font(.title3.bold()).accessibilityAddTraits(.isHeader)
            }.padding(.horizontal, 16)
            if loading && posts.isEmpty {
                TodayLoadingSkeleton(kind: .posts, label: "Cargando publicaciones")
            } else if posts.isEmpty && error == nil {
                TodayEmptySection(title: "", message: emptyMessage)
            }
            ScrollView(.horizontal) {
                LazyHStack(alignment: .top, spacing: 12) {
                    ForEach(posts, id: \.id) { post in
                        Button { open(post) } label: { TodayEditorialCard(post: post) }
                            .buttonStyle(.plain)
                            .accessibilityIdentifier("today-post-\(post.slug)")
                    }
                }.padding(.horizontal, 16)
            }.scrollIndicators(.hidden)
            if let error {
                ErrorStateView(error: error) { retry() }.padding(.horizontal, 16)
            }
        }
    }
}

private struct TodayEditorialCover: View {
    let url: String?
    var aspectRatio: CGFloat = 1.6
    var body: some View {
        Brand.surfaceMuted
            .aspectRatio(aspectRatio, contentMode: .fit)
            .overlay {
                GeometryReader { geometry in
                    if let url, let imageURL = URL(string: url) {
                        CachedImage(url: imageURL) { phase in
                            switch phase {
                            case .success(let image):
                                ZStack {
                                    image.resizable().scaledToFill()
                                        .frame(width: geometry.size.width, height: geometry.size.height)
                                        .blur(radius: 16)
                                        .overlay(Color.black.opacity(0.12))
                                    image.resizable().scaledToFit()
                                        .frame(width: geometry.size.width, height: geometry.size.height)
                                }
                            case .failure:
                                Text("Imagen no disponible").font(.caption).foregroundStyle(Brand.secondaryText)
                                    .frame(width: geometry.size.width, height: geometry.size.height)
                            default:
                                Brand.surfaceMuted
                                    .frame(width: geometry.size.width, height: geometry.size.height)
                            }
                        }
                    }
                }
            }
        .clipped()
        .accessibilityHidden(true)
    }
}

/// Detail image shown whole at its own proportions (e.g. a vertical menu), like the
/// web's `DiscoverSheetCard`: capped in height over a blurred copy of itself.
private struct TodayDetailImage: View {
    let url: String
    let fallbackUrl: String?
    let label: String
    let maxHeight: CGFloat
    var body: some View {
        AsyncImage(url: URL(string: url)) { phase in
            switch phase {
            case .success(let image):
                CappedHeightLayout(minHeight: 224, maxHeight: maxHeight) {
                    image.resizable().scaledToFit()
                }
                .background {
                    image.resizable().scaledToFill()
                        .blur(radius: 16)
                        .overlay(Color.black.opacity(0.12))
                }
                .clipped()
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(label)
                .accessibilityAddTraits(.isImage)
            case .failure:
                TodayEditorialCover(url: fallbackUrl)
            default:
                Brand.surfaceMuted.aspectRatio(4 / 3, contentMode: .fit).accessibilityHidden(true)
            }
        }
    }
}

/// Fills the width and takes the content's natural height for that width, within limits.
private struct CappedHeightLayout: Layout {
    let minHeight: CGFloat
    let maxHeight: CGFloat
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let content = subviews.first else { return .zero }
        let natural = content.sizeThatFits(ProposedViewSize(width: proposal.width, height: nil))
        return CGSize(width: proposal.width ?? natural.width,
                      height: max(minHeight, min(natural.height, maxHeight)))
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: CGPoint(x: bounds.midX, y: bounds.midY), anchor: .center,
                              proposal: ProposedViewSize(bounds.size))
    }
}

private struct TodayEditorialCard: View {
    let post: BlogPost
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 198.4
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            TodayEditorialCover(url: post.coverUrl)
            VStack(alignment: .leading, spacing: 8) {
                Text(post.categoryLabel).font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                Text(post.title).font(.subheadline.weight(.semibold)).foregroundStyle(Brand.charcoal)
                    .lineLimit(2).multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, minHeight: 42, alignment: .topLeading)
            }.padding(12)
        }
        .frame(width: width)
        .background(Brand.surface, in: .rect(cornerRadius: 18))
        .clipShape(.rect(cornerRadius: 18))
        .accessibilityElement(children: .combine)
    }
}

private struct TodayArticleView: View {
    let state: TodayState
    let retry: () -> Void
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        NavigationStack {
            Group {
                if state.isArticleLoading {
                    ScrollView { TodayArticleSkeleton() }
                } else if let error = state.articleError {
                    ErrorStateView(error: error) { retry() }
                } else if let post = state.article {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 18) {
                            TodayEditorialCover(url: post.coverUrl)
                            Text(post.categoryLabel).font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                            Text(post.title).font(.title.bold()).accessibilityAddTraits(.isHeader)
                            ForEach(state.articleBlocks, id: \.id) { block in
                                VStack(alignment: .leading, spacing: 8) {
                                    Text(.init(block.text)).font(block.isHeading ? .title3.bold() : .body)
                                    if let detail = block.detail { Text(.init(detail)).font(.body) }
                                }
                            }
                        }.padding(16)
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Brand.background)
            .foregroundStyle(Brand.charcoal).tint(Brand.charcoal)
            .navigationTitle("Publicación")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Cerrar") { dismiss() } } }
        }
    }
}

// Static placeholders preserve the shape of each lane without continuous animation.
struct TodayLoadingSkeleton: View {
    enum Kind { case stories, featured, offers, sponsored, community, posts }
    let kind: Kind
    let label: String
    private var width: CGFloat {
        switch kind {
        case .stories: 88
        case .featured: 164
        case .posts: 198.4
        case .community: 280
        case .sponsored: 241.2
        default: 268
        }
    }
    private var height: CGFloat {
        switch kind {
        case .stories: 80
        case .featured: 123
        case .offers: 210
        case .sponsored: 208
        case .community: 190
        case .posts: 210
        }
    }
    var body: some View {
        ScrollView(.horizontal) {
            HStack(alignment: .top, spacing: kind == .stories ? 16 : 12) {
                ForEach(0..<3, id: \.self) { _ in
                    VStack(spacing: 8) {
                        if kind == .stories || kind == .featured {
                            RoundedRectangle(cornerRadius: kind == .stories ? 40 : 18)
                                .fill(Brand.surfaceMuted)
                                .frame(width: kind == .stories ? 80 : width, height: height)
                        } else {
                            VStack(alignment: .leading, spacing: 0) {
                                if kind == .posts || kind == .sponsored {
                                    Brand.surfaceMuted.frame(height: width / (kind == .posts ? 1.6 : 5 / 3))
                                }
                                VStack(alignment: .leading, spacing: kind == .sponsored ? 6 : 12) {
                                    ForEach(0..<((kind == .posts || kind == .sponsored) ? 2 : 3), id: \.self) { line in
                                        RoundedRectangle(cornerRadius: 4).fill(Brand.surfaceMuted)
                                            .frame(width: (width - 32) * (line == 2 ? 0.6 : 1), height: line == 0 && kind != .sponsored ? 20 : 14)
                                    }
                                }.padding(kind == .sponsored ? 10 : 16)
                                Spacer(minLength: 0)
                            }
                            .frame(width: width, height: height)
                            .background(Brand.surface, in: .rect(cornerRadius: 18))
                            .clipShape(.rect(cornerRadius: 18))
                        }
                        if kind == .stories {
                            RoundedRectangle(cornerRadius: 4).fill(Brand.surfaceMuted).frame(width: 64, height: 12)
                        }
                    }.frame(width: width)
                }
            }.padding(.horizontal, 16)
        }
        .scrollIndicators(.hidden)
        .allowsHitTesting(false)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
    }
}

private struct TodayArticleSkeleton: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            Brand.surfaceMuted.aspectRatio(1.6, contentMode: .fit)
            ForEach(0..<7, id: \.self) { index in
                RoundedRectangle(cornerRadius: 4).fill(Brand.surfaceMuted)
                    .frame(maxWidth: index == 0 ? 120 : .infinity)
                    .frame(height: index == 1 ? 32 : 16)
            }
        }.padding(16)
        .accessibilityElement(children: .ignore).accessibilityLabel("Cargando publicación")
    }
}

private struct TodaySponsoredSelection: Identifiable {
    let campaign: SponsoredCampaign
    var id: String { campaign.id }
}

private struct TodaySponsoredDetail: View {
    let campaign: SponsoredCampaign
    let available: Bool
    let openDestination: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    TodayEditorialCover(url: campaign.imageUrl)
                    Text("Patrocinado").font(.caption.weight(.semibold)).foregroundStyle(Brand.secondaryText)
                    Text(campaign.title).font(.title.bold()).accessibilityAddTraits(.isHeader)
                    if !campaign.body.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text(campaign.body).font(.body).textSelection(.enabled)
                    }
                    if !available {
                        Text("Este patrocinio ya no está disponible.").font(.subheadline).foregroundStyle(Brand.secondaryText)
                    }
                    DiscoverDetailActions {
                        Button(campaign.ctaLabel, action: openDestination)
                            .buttonStyle(DiscoverDetailButtonStyle(prominent: true))
                            .disabled(!available)
                            .accessibilityIdentifier("today-sponsored-destination")
                    }
                }.padding(16).frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(Brand.background).foregroundStyle(Brand.charcoal)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Cerrar") { dismiss() }.accessibilityIdentifier("today-sponsored-close")
                }
            }
            .accessibilityIdentifier("today-sponsored-detail")
        }
        .presentationDragIndicator(.visible)
    }
}

private struct TodayEntrepreneurSelection: Identifiable {
    let entry: Entrepreneur
    var id: String { entry.id }
}
private struct TodayEntrepreneurDetail: View {
    let entry: Entrepreneur
    let available: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var linkError = false
    @State private var sheetHeight: CGFloat = 640
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    if let detailImage = entry.safeDetailImageUrl() {
                        TodayDetailImage(url: detailImage, fallbackUrl: entry.safeImageUrl(),
                                         label: "Imagen de \(entry.name)", maxHeight: sheetHeight * 0.7)
                    } else {
                        TodayEditorialCover(url: entry.safeImageUrl())
                    }
                    Text(entry.name).font(.title.bold()).accessibilityAddTraits(.isHeader)
                    if !entry.body.isEmpty { Text(entry.body).font(.body).textSelection(.enabled) }
                    if !available { Text("Este negocio ya no está disponible en Zona emprendedores.").foregroundStyle(Brand.secondaryText) }
                    let whatsApp = entry.whatsAppUrl()
                    let contact = entry.safeContactUrl()
                    if whatsApp != nil || contact != nil {
                        DiscoverDetailActions {
                            if let whatsApp {
                                Button("WhatsApp") { openContact(whatsApp) }
                                    .buttonStyle(DiscoverDetailButtonStyle(prominent: true))
                                    .disabled(!available).accessibilityIdentifier("entrepreneur-whatsapp")
                            }
                            if let contact {
                                Button("Ver más") { openContact(contact) }
                                    .buttonStyle(DiscoverDetailButtonStyle(prominent: false))
                                    .disabled(!available).accessibilityIdentifier("entrepreneur-contact")
                            }
                        }
                    }
                }.padding(16).frame(maxWidth: .infinity, alignment: .leading)
            }
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { sheetHeight = $0 }
            .background(Brand.background).foregroundStyle(Brand.charcoal)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Cerrar") { dismiss() }.accessibilityIdentifier("entrepreneur-close") } }
            .alert("No pudimos abrir el enlace", isPresented: $linkError) { Button("Aceptar", role: .cancel) {} }
        }.presentationDragIndicator(.visible)
    }
    private func openContact(_ value: String) {
        guard available, let url = URL(string: value) else { return }
        openURL(url) { accepted in if !accepted { linkError = true } }
    }
}

/// Action row of the Entrepreneur and Sponsored detail sheets, matching the web's
/// `DiscoverSheetCard`: a hairline on top and equal-width buttons side by side.
private struct DiscoverDetailActions<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 12) {
            Rectangle().fill(Brand.hairline).frame(height: 1).accessibilityHidden(true)
            HStack(spacing: 8) { content }
        }
    }
}

/// Web `buttonBase`: rounded-xl (12 pt), 48 pt tall, bold label. The prominent variant
/// is filled brand green; the other has a 1 pt green border on the sheet's surface.
private struct DiscoverDetailButtonStyle: ButtonStyle {
    let prominent: Bool

    func makeBody(configuration: Configuration) -> some View {
        DiscoverDetailButtonLabel(configuration: configuration, prominent: prominent)
    }
}

private struct DiscoverDetailButtonLabel: View {
    let configuration: ButtonStyleConfiguration
    let prominent: Bool
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        configuration.label
            .font(.subheadline.bold())
            .multilineTextAlignment(.center)
            .foregroundStyle(prominent ? Color.white : Brand.green)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: minTouchTarget)
            .background(prominent ? Brand.green : Brand.surface, in: .rect(cornerRadius: 12))
            .overlay {
                if !prominent {
                    RoundedRectangle(cornerRadius: 12).strokeBorder(Brand.green, lineWidth: 1)
                }
            }
            .contentShape(.rect(cornerRadius: 12))
            .opacity(isEnabled ? (configuration.isPressed ? 0.8 : 1) : 0.45)
    }
}
