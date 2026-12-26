package com.clicklocal.vvn.android.today

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.data.Entrepreneur
import com.clicklocal.vvn.data.SponsoredCampaign
import com.clicklocal.vvn.data.SponsoredTarget
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import com.clicklocal.vvn.data.BlogPost
import com.clicklocal.vvn.repository.VvnError
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.res.painterResource
import com.clicklocal.vvn.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.venue.SectionCard
import com.clicklocal.vvn.presentation.TodayOffer
import com.clicklocal.vvn.presentation.TodayState
import com.clicklocal.vvn.model.VvnAnnouncement

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayState,
    onVenueClick: (String) -> Unit,
    onCoupons: () -> Unit,
    onOfferShown: (String) -> Unit,
    onRetryOffers: () -> Unit,
    onRetryPosts: () -> Unit,
    onOpenPost: (String) -> Unit,
    onRetryArticle: () -> Unit,
    onCloseArticle: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryDiscovery: () -> Unit,
    onMoreFeatured: () -> Unit,
    onMoreSponsored: () -> Unit,
    onFeaturedShown: (String) -> Unit,
    onFeaturedOpen: (String) -> String?,
    onSponsoredShown: (String) -> Unit,
    onSponsoredOpen: (String) -> SponsoredTarget?,
    onSponsoredDetailOpen: (String) -> SponsoredCampaign?,
    onEntrepreneurOpen: (String) -> Entrepreneur?,
    onMoreEntrepreneurs: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var selectedEntrepreneur by remember { mutableStateOf<Entrepreneur?>(null) }
    selectedEntrepreneur?.let { entry ->
        TodayEntrepreneurDetail(entry, state.discovery.entrepreneurs.any { it.id == entry.id }) { selectedEntrepreneur = null }
    }
    var selectedCampaign by remember { mutableStateOf<SponsoredCampaign?>(null) }
    selectedCampaign?.let { campaign ->
        TodaySponsoredDetail(
            campaign = campaign,
            available = state.discovery.sponsored.any { it.id == campaign.id },
            close = { selectedCampaign = null },
            openDestination = {
                onSponsoredOpen(campaign.id)?.let { target ->
                    selectedCampaign = null
                    if (target.type == "venue") target.venueId?.let(onVenueClick)
                    else target.safeUrl()?.let { ExternalActions.openLink(context, it, toolbarColor) }
                }
            },
        )
    }
    var selectedNotice by remember { mutableStateOf<VvnAnnouncement?>(null) }
    selectedNotice?.let { notice ->
        ModalBottomSheet(onDismissRequest = { selectedNotice = null }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(notice.title, style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                Text(notice.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = { selectedNotice = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Cerrar") }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    var articleOpen by remember { mutableStateOf(false) }
    val openPost: (BlogPost) -> Unit = { post -> onOpenPost(post.slug); articleOpen = true }
    if (articleOpen) {
        TodayArticleReader(state, onRetryArticle) { articleOpen = false; onCloseArticle() }
    }
    val viewedStories = remember(context) { context.getSharedPreferences("viewedStories", android.content.Context.MODE_PRIVATE) }
    var seenStoryIds by remember(viewedStories) { mutableStateOf(viewedStories.all.keys.toSet()) }
    var selectedStory by remember { mutableStateOf<TodayStorySelection?>(null) }
    selectedStory?.let { selection ->
        TodayStoryViewer(
            selection,
            onClose = { selectedStory = null },
            onViewed = { story ->
                if (story.id !in seenStoryIds) {
                    val now = System.currentTimeMillis()
                    val expired = viewedStories.all.filterValues { (it as? Long ?: 0L) <= now }.keys
                    val editor = viewedStories.edit()
                    expired.forEach { editor.remove(it) }
                    editor.putLong(story.id, story.expiresAtMillis).apply()
                    seenStoryIds = seenStoryIds - expired + story.id
                }
            },
            onOpenVenue = { id -> selectedStory = null; onVenueClick(id) },
        )
    }
    PullToRefreshBox(
        isRefreshing = state.isRefreshing || state.discovery.isLoading,
        onRefresh = onRefresh,
        indicator = {},
        modifier = Modifier.fillMaxSize().padding(contentPadding),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().onGloballyPositioned { viewport = it.boundsInWindow() },
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            state.discovery.visibleSections.forEach { section ->
                when (section) {
                    "stories" -> {
                        item(key = "stories") {
                            val stories = state.stories
                            if (stories.isEmpty() && state.isLoading) {
                                TodayLoadingSkeleton(TodaySkeletonKind.Stories, "Cargando historias")
                            } else if (stories.isEmpty() && state.error == null) {
                                TodayEmptySection(null,
                                    "Aún no hay historias de hoy. Las fotos que publiquen los negocios aparecerán aquí durante 24 horas.")
                            } else if (stories.isNotEmpty()) {
                                TodayStoriesRow(stories, seenStoryIds) { story ->
                                    selectedStory = TodayStorySelection(stories, stories.indexOfFirst { it.id == story.id })
                                }
                            }
                        }
                        if (state.error != null || state.isLoadingMore || (state.hasMore && !state.isRefreshing)) item(key = "footer") {
                            val feedError = state.error
                            when {
                                feedError != null -> ErrorState(feedError, onRetry)
                                state.isLoadingMore -> TodayLoadingSkeleton(TodaySkeletonKind.Stories, "Cargando historias")
                                state.hasMore && !state.isRefreshing -> {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        OutlinedButton(onClick = onLoadMore, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Más historias") }
                                    }
                                }
                            }
                        }
                    }
                    "featured_venues" -> {
                        if (state.discovery.featured.isNotEmpty() || state.discovery.error != null) item(key = "featured") {
                            TodayFeaturedLane(state.discovery, viewport, onFeaturedShown,
                                onOpen = { id -> onFeaturedOpen(id)?.let(onVenueClick) }, onMore = onMoreFeatured, onRetry = onRetryDiscovery)
                        }
                    }
                    "entrepreneurs" -> {
                        if (state.discovery.entrepreneurs.isNotEmpty()) item(key = "entrepreneurs") {
                            TodayEntrepreneursLane(state.discovery,
                                onOpen = { id -> if (selectedEntrepreneur == null) selectedEntrepreneur = onEntrepreneurOpen(id) },
                                onMore = onMoreEntrepreneurs)
                        }
                    }
                    "offers" -> {
                        item(key = "offers") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                TodayOffersHeading(onCoupons)
                                if (state.offers.isEmpty()) {
                                    if (!state.isOffersLoading && state.offersError == null) {
                                        TodayEmptySection(null, "Por el momento no hay ofertas disponibles.")
                                    }
                                }
                                if (state.offers.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(state.offers, key = { it.promotion.id }) { offer ->
                                                LaunchedEffect(offer.promotion.id) { onOfferShown(offer.promotion.id) }
                                                TodayOfferCard(offer, onClick = { onVenueClick(offer.venueId) })
                                            }
                                        }
                                    }
                                }
                                if (state.isOffersLoading && state.offers.isEmpty()) {
                                    TodayLoadingSkeleton(TodaySkeletonKind.Offers, "Cargando ofertas")
                                }
                                state.offersError?.let { error ->
                                    SectionCard(Modifier.padding(horizontal = 16.dp)) {
                                        Text("No pudimos actualizar las ofertas", style = MaterialTheme.typography.titleMedium)
                                        Text(error.message, style = MaterialTheme.typography.bodyMedium)
                                        TextButton(onClick = onRetryOffers, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) { Text("Reintentar ofertas") }
                                    }
                                }
                            }
                        }
                    }
                    "sponsored" -> {
                        if (state.discovery.sponsored.isNotEmpty()) item(key = "sponsored") {
                            TodaySponsoredLane(state.discovery, viewport, onSponsoredShown, onOpen = { id ->
                                if (selectedCampaign == null) selectedCampaign = onSponsoredDetailOpen(id)
                            }, onMore = onMoreSponsored)
                        }
                    }
                    "community" -> {
                        if (state.announcements.isNotEmpty()) {
                            item(key = "notices") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TodayHeading("En la comunidad")
                                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(state.announcements, key = { it.id }) { notice ->
                                            Card(onClick = { selectedNotice = notice }, modifier = Modifier.width(280.dp),
                                            shape = RoundedCornerShape(20.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Text(notice.title, style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface, maxLines = 3,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                                    Text(notice.text, style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4,
                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                                    Text("Leer aviso", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (state.isLoading) {
                            item(key = "notices-loading") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TodayHeading("En la comunidad")
                                    TodayLoadingSkeleton(TodaySkeletonKind.Community, "Cargando avisos")
                                }
                            }
                        } else if (!state.isLoading && !state.isRefreshing && state.error == null) {
                            item(key = "notices-empty") {
                                TodayEmptySection("En la comunidad", "Por el momento no hay avisos publicados.")
                            }
                        }
                    }
                    "posts" -> {
                        item(key = "zone-editorial") {
                            TodayEditorialSection("Qué pasa en la zona",
                                state.posts, state.isPostsLoading, state.postsError,
                                "Por el momento no hay publicaciones en la zona.", onRetryPosts, openPost)
                        }
                    }
                    "weekend_plans" -> {
                        item(key = "weekend-plans") {
                            TodayEmptySection("Planes para el fin de semana",
                                "Por el momento no hay planes publicados para este fin de semana.")
                        }
                    }
                    "passport" -> {
                        item(key = "vvn-passport") {
                            com.clicklocal.vvn.android.passport.PassportEntryPoint(onVenue = onVenueClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayEmptySection(title: String?, message: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null) TodayHeading(title)
        SectionCard(Modifier.padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(message, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TodayOfferCard(offer: TodayOffer, onClick: () -> Unit) {
    val description = offer.promotion.description?.trim().orEmpty()
    val price = offer.promotion.badgeLabel.takeUnless {
        it.lowercase() in setOf("promo", "oferta", "cupón", "cupon")
    }.orEmpty()
    val secondary = Color.White.copy(alpha = 0.88f)
    Card(onClick = onClick, modifier = Modifier.width(284.dp), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Box {
            TodayOfferBackground(offer.promotion.imageUrl, Modifier.matchParentSize())
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Top strip where the photo shows without text over it.
                Spacer(Modifier.height(84.dp))
                Text(offer.promotion.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(price, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp), fontWeight = FontWeight.Bold,
                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(description, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp), fontWeight = FontWeight.SemiBold,
                    color = Color.White, minLines = 3, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(offer.venueName, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold, color = secondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(offer.promotion.validityLabel ?: "", style = MaterialTheme.typography.labelSmall,
                    color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Promotion photo, or the generic VVN image when there is none or it fails to load,
 * under an even dark veil that keeps the white text readable on light photos.
 */
@Composable
private fun TodayOfferBackground(url: String?, modifier: Modifier = Modifier) {
    val generic = painterResource(R.drawable.promotion_generic)
    Box(modifier) {
        AsyncImage(
            model = url, contentDescription = null, contentScale = ContentScale.Crop,
            placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant),
            error = generic, fallback = generic,
            modifier = Modifier.matchParentSize(),
        )
        // Even dark veil over the whole image keeps the white text readable on any photo.
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.6f)))
    }
}

@Composable
private fun TodayHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() })
}

@Composable
private fun TodayEditorialSection(
    title: String, posts: List<BlogPost>, loading: Boolean, error: VvnError?,
    emptyMessage: String, retry: () -> Unit, open: (BlogPost) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TodayHeading(title)
        if (loading && posts.isEmpty()) TodayLoadingSkeleton(TodaySkeletonKind.Posts, "Cargando publicaciones")
        else if (posts.isEmpty() && error == null) TodayEmptySection(null, emptyMessage)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(posts, key = { it.id }) { post ->
                Card(onClick = { open(post) }, modifier = Modifier.width(198.4.dp),
                    shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    TodayEditorialCover(post.coverUrl)
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(post.categoryLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(post.title, style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.heightIn(min = 42.dp), maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (error != null) ErrorState(error, retry, Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
internal fun TodayEditorialCover(url: String?, aspectRatio: Float = 1.6f) {
    Box(Modifier.fillMaxWidth().aspectRatio(aspectRatio).clipToBounds().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (url.isNullOrBlank()) Spacer(Modifier.fillMaxSize())
        else SubcomposeAsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
            success = { state ->
                Box(Modifier.fillMaxSize()) {
                    Image(state.painter, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().blur(16.dp))
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.12f)))
                    Image(state.painter, null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize())
                }
            },
            loading = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
            error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Imagen no disponible", style = MaterialTheme.typography.labelMedium) } })
    }
}

/**
 * Detail image shown whole at its own proportions (e.g. a vertical menu), like the
 * web's `DiscoverSheetCard`: capped in height over a blurred copy of itself.
 */
@Composable
private fun TodayDetailImage(url: String, fallbackUrl: String?, description: String) {
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxHeight = with(LocalDensity.current) { (windowHeight * 0.7f).toDp() }.coerceAtLeast(224.dp)
    SubcomposeAsyncImage(
        model = url, contentDescription = description, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth(),
        success = { state ->
            val size = state.painter.intrinsicSize
            val ratio = (size.width / size.height).takeIf { it.isFinite() && it > 0f } ?: (4f / 3f)
            Box(Modifier.fillMaxWidth().heightIn(min = 224.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                Image(state.painter, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().blur(16.dp))
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.12f)))
                Image(state.painter, null, contentScale = ContentScale.Fit,
                    modifier = Modifier.heightIn(max = maxHeight).aspectRatio(ratio))
            }
        },
        loading = { Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(MaterialTheme.colorScheme.surfaceVariant)) },
        error = { TodayEditorialCover(fallbackUrl) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayArticleReader(state: TodayState, retry: () -> Unit, close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Publicación") }, navigationIcon = {
                IconButton(onClick = close) { Icon(Icons.Outlined.Close, "Cerrar publicación") }
            }) },
        ) { insets ->
            val error = state.articleError
            val post = state.article
            when {
                state.isArticleLoading -> TodayArticleSkeleton(Modifier.padding(insets))
                error != null -> Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) { ErrorState(error, retry) }
                post != null -> LazyColumn(Modifier.fillMaxSize().padding(insets),
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    item { TodayEditorialCover(post.coverUrl) }
                    item { Text(post.categoryLabel, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    item { Text(post.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
                    items(state.articleBlocks, key = { it.id }) { block ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(block.text, style = if (block.isHeading) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
                            block.detail?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                        }
                    }
                }
            }
        }
    }
}

internal enum class TodaySkeletonKind { Stories, Featured, Offers, Sponsored, Community, Posts }

@Composable
internal fun TodayLoadingSkeleton(kind: TodaySkeletonKind, label: String) {
    val width = when (kind) {
        TodaySkeletonKind.Stories -> 96.dp
        TodaySkeletonKind.Featured -> 164.dp
        TodaySkeletonKind.Posts -> 198.4.dp
        TodaySkeletonKind.Community -> 280.dp
        TodaySkeletonKind.Sponsored -> 241.2.dp
        else -> 268.dp
    }
    val height = when (kind) {
        TodaySkeletonKind.Stories -> 80.dp
        TodaySkeletonKind.Featured -> 123.dp
        TodaySkeletonKind.Offers -> 210.dp
        TodaySkeletonKind.Sponsored -> 208.dp
        TodaySkeletonKind.Community -> 190.dp
        TodaySkeletonKind.Posts -> 210.dp
    }
    LazyRow(Modifier.fillMaxWidth().semantics { contentDescription = label },
        contentPadding = PaddingValues(horizontal = 16.dp), userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(3) {
            Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kind == TodaySkeletonKind.Stories || kind == TodaySkeletonKind.Featured) {
                    Box(Modifier.width(if (kind == TodaySkeletonKind.Stories) 80.dp else width).height(height)
                        .background(MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(if (kind == TodaySkeletonKind.Stories) 40.dp else 18.dp)))
                } else {
                    Column(Modifier.width(width).height(height).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)) {
                        if (kind == TodaySkeletonKind.Posts || kind == TodaySkeletonKind.Sponsored) {
                            Box(Modifier.fillMaxWidth().aspectRatio(if (kind == TodaySkeletonKind.Posts) 1.6f else 5f / 3f)
                                .background(MaterialTheme.colorScheme.surfaceVariant))
                        }
                        Column(Modifier.padding(if (kind == TodaySkeletonKind.Sponsored) 10.dp else 16.dp),
                            verticalArrangement = Arrangement.spacedBy(if (kind == TodaySkeletonKind.Sponsored) 6.dp else 12.dp)) {
                            repeat(if (kind == TodaySkeletonKind.Posts || kind == TodaySkeletonKind.Sponsored) 2 else 3) { line ->
                                Box(Modifier.fillMaxWidth(if (line == 2) 0.6f else 1f).height(if (line == 0 && kind != TodaySkeletonKind.Sponsored) 20.dp else 14.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                            }
                        }
                    }
                }
                if (kind == TodaySkeletonKind.Stories) {
                    Box(Modifier.width(64.dp).height(12.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                }
            }
        }
    }
}

@Composable
private fun TodayArticleSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = "Cargando publicación" },
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).background(MaterialTheme.colorScheme.surfaceVariant))
        repeat(7) { index ->
            Box(Modifier.fillMaxWidth(if (index == 0) 0.4f else 1f).height(if (index == 1) 32.dp else 16.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
        }
    }
}

// The action keeps its 48 dp target without adding space below the title.
@Composable
private fun TodayOffersHeading(onCoupons: () -> Unit) {
    androidx.compose.ui.layout.Layout(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        content = {
            Text("Ofertas vigentes", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            TextButton(onClick = onCoupons,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)) { Text("Ver todas") }
        },
    ) { measurables, constraints ->
        val action = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val title = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0,
            maxWidth = (constraints.maxWidth - action.width - 12.dp.roundToPx()).coerceAtLeast(0)))
        layout(constraints.maxWidth, title.height) {
            title.placeRelative(0, 0)
            action.placeRelative(constraints.maxWidth - action.width, (title.height - action.height) / 2)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodaySponsoredDetail(campaign: SponsoredCampaign, available: Boolean, close: () -> Unit, openDestination: () -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = close) { Text("Cerrar") }
            }
            TodayEditorialCover(campaign.imageUrl)
            Text(campaign.title, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            if (campaign.body.isNotBlank()) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(campaign.body, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (!available) Text("Este patrocinio ya no está disponible.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            DiscoverDetailActions {
                DiscoverDetailButton(campaign.ctaLabel, prominent = true, enabled = available, onClick = openDestination)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayEntrepreneurDetail(entry: Entrepreneur, available: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = close) { Text("Cerrar") }
            }
            val detailImage = entry.safeDetailImageUrl()
            if (detailImage != null) {
                TodayDetailImage(detailImage, fallbackUrl = entry.safeImageUrl(), description = "Imagen de ${entry.name}")
            } else {
                TodayEditorialCover(entry.safeImageUrl())
            }
            Text(entry.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            if (entry.body.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer { Text(entry.body, style = MaterialTheme.typography.bodyLarge) }
            if (!available) Text("Este negocio ya no está disponible en Zona emprendedores.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val number = entry.whatsAppNumber()
            val contactUrl = entry.safeContactUrl()
            if (number != null || contactUrl != null) {
                DiscoverDetailActions {
                    number?.let {
                        DiscoverDetailButton("WhatsApp", prominent = true, enabled = available, onClick = {
                            ExternalActions.openWhatsApp(context, "whatsapp://send?phone=$it", "https://wa.me/$it")
                        })
                    }
                    contactUrl?.let { url ->
                        DiscoverDetailButton("Ver más", prominent = false, enabled = available, onClick = {
                            ExternalActions.openLink(context, url, toolbarColor)
                        })
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Action row of the Entrepreneur and Sponsored detail sheets, matching the web's
 * `DiscoverSheetCard`: a hairline on top and equal-width buttons side by side.
 */
@Composable
private fun DiscoverDetailActions(content: @Composable RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Web `buttonBase`: rounded-xl (12 dp), 48 dp tall, bold 14 sp label. */
@Composable
private fun RowScope.DiscoverDetailButton(label: String, prominent: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    val modifier = Modifier.weight(1f).heightIn(min = 48.dp)
    val text: @Composable RowScope.() -> Unit = {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
    if (prominent) {
        Button(onClick = onClick, enabled = enabled, modifier = modifier, shape = shape, contentPadding = padding, content = text)
    } else {
        val green = MaterialTheme.colorScheme.primary
        OutlinedButton(
            onClick = onClick, enabled = enabled, modifier = modifier, shape = shape, contentPadding = padding,
            border = BorderStroke(1.dp, if (enabled) green else green.copy(alpha = 0.38f)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = green),
            content = text,
        )
    }
}
