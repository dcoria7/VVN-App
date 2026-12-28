import SwiftUI
import VvnKit

/// Shopping center detail, opened from the "Ubicado en" banner of a venue. Follows the
/// section order of the web page and links to each of its businesses.
struct PlazaDetailView: View {
    let plazaId: String

    @State private var model: PlazaDetailModel
    @State private var showMapSheet = false

    init(plazaId: String) {
        self.plazaId = plazaId
        _model = State(initialValue: PlazaDetailModel(plazaId: plazaId))
    }

    private var state: PlazaDetailState { model.state }

    var body: some View {
        Group {
            if let error = state.error {
                ErrorStateView(error: error) { model.retry() }
            } else if state.isLoading {
                ScrollView { DetailSkeleton() }
            } else {
                content
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Brand.background)
        .navigationTitle(state.name)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showMapSheet) {
            if let pin = state.mapPin { VenueMapSheet(title: state.name, pin: pin) }
        }
        .task { await model.observe() }
    }

    private var content: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                DetailCover(name: state.name, url: state.coverUrl)
                identity
                if state.description_ != nil || !state.amenities.isEmpty { about }
                if let pin = state.mapPin { location(pin) }
                venues
                rent
            }
            .padding(.bottom, 24)
            .background(Brand.surface)
        }
    }

    private var identity: some View {
        SectionCard(topPadding: 0, bottomPadding: 14) {
            CategoryPill(label: "Plaza comercial")
            Text(state.name).font(.title2).fontWeight(.bold).accessibilityAddTraits(.isHeader)
            Text(state.subtitle).font(.subheadline).foregroundStyle(Brand.secondaryText)
        }
    }

    private var about: some View {
        SectionCard {
            if let text = state.description_ {
                Text(text).font(.callout).foregroundStyle(Brand.secondaryText)
            }
            if !state.amenities.isEmpty { KeywordTags(tags: state.amenities) }
        }
    }

    private func location(_ pin: VenueDetailState.MapPin) -> some View {
        SectionCard {
            Text("Ubicación").font(.headline).accessibilityAddTraits(.isHeader)
            VenueMapPreview(pin: pin) { showMapSheet = true }
            if let directions = state.directions {
                DirectionsButtons(pin: pin, googleMapsUrl: directions.googleMaps)
            }
        }
    }

    private var venues: some View {
        SectionCard {
            Text("¿Qué encuentras aquí?").font(.headline).accessibilityAddTraits(.isHeader)
            if state.venues.isEmpty {
                Text("Aún no hay locales registrados en esta plaza.")
                    .font(.subheadline)
                    .foregroundStyle(Brand.secondaryText)
            } else {
                LazyVStack(spacing: 0) {
                    ForEach(state.venues, id: \.id) { venue in
                        NavigationLink(value: VenueRoute(id: venue.id, fromPlazaId: plazaId)) {
                            PlazaVenueRowView(venue: venue)
                                .overlay(alignment: .top) {
                                    if venue.id != state.venues.first?.id { Divider().overlay(Brand.hairline) }
                                }
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("plaza-venue-\(venue.id)")
                    }
                }
            }
        }
    }

    private var rent: some View {
        SectionCard {
            Text("¿Quieres rentar en esta plaza?").font(.headline).accessibilityAddTraits(.isHeader)
            Text("Tenemos locales disponibles. Escríbenos y te pasamos los informes.")
                .font(.subheadline)
                .foregroundStyle(Brand.secondaryText)
            BusinessWhatsAppButton(message: state.rentMessage, onTap: model.recordRentTap) {
                HStack(spacing: 8) {
                    Image(systemName: "message").accessibilityHidden(true)
                    Text("Escríbenos por WhatsApp").font(.callout.weight(.semibold))
                }
            }
            .buttonStyle(VenueContactButtonStyle())
            .accessibilityIdentifier("plaza-rent")
        }
    }
}

private struct PlazaVenueRowView: View {
    let venue: PlazaVenueRow

    var body: some View {
        HStack(spacing: 12) {
            RemoteImage(url: venue.imageUrl) {
                Brand.surfaceMuted.overlay {
                    Image(systemName: "storefront").font(.title3).foregroundStyle(Brand.lockedIcon)
                }
            }
            .frame(width: 56, height: 56)
            .clipShape(.rect(cornerRadius: 12))
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 4) {
                Text(venue.name).font(.body.weight(.semibold)).foregroundStyle(Brand.charcoal)
                if let detail = venue.detail {
                    Text(detail).font(.caption).foregroundStyle(Brand.secondaryText)
                }
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 6) { badges }
                    VStack(alignment: .leading, spacing: 6) { badges }
                }
            }
            .lineLimit(2)
            .frame(maxWidth: .infinity, alignment: .leading)

            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(Brand.lockedIcon)
                .accessibilityHidden(true)
        }
        .padding(.vertical, 12)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var badges: some View {
        StatusPill(status: venue.status, compact: true)
        if venue.hasPromo { PromoBadge() }
        RatingBadge(avgLabel: venue.ratingAvgLabel, count: Int(venue.ratingCount), onSurface: true)
    }
}
