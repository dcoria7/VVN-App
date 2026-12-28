package com.clicklocal.vvn.android.venue

import com.clicklocal.vvn.android.common.BusinessWhatsAppAction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.clicklocal.vvn.android.common.CategoryPill
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.android.common.RatingBadge
import com.clicklocal.vvn.android.common.StatusPill
import com.clicklocal.vvn.android.common.TextSkeleton
import com.clicklocal.vvn.android.common.VvnLogo
import com.clicklocal.vvn.android.map.VenueMap
import com.clicklocal.vvn.android.map.VenueMapFull
import com.clicklocal.vvn.android.platform.ExternalActions
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.android.theme.vvn
import com.clicklocal.vvn.presentation.MenuRow
import com.clicklocal.vvn.presentation.PrimaryAction
import com.clicklocal.vvn.presentation.VenueDetailState

/**
 * Venue detail. [VenueDetailState] owns section order, visibility, Pro gating and opening
 * status so both platforms agree. Support system and predictive back alongside the floating
 * button, show the full-size map in a `ModalBottomSheet`, and let Android handle `geo:`
 * directions.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun VenueDetailScreen(
    venueId: String,
    state: VenueDetailState,
    onOpenRating: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPrimaryAction: () -> Unit,
    onDeliveryOpen: (String) -> String?,
    onGoogleReviewOpen: () -> String?,
    onPromotionCopied: (String) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Use `.toArgb()` for Custom Tabs. Truncating the packed 64-bit `Color.value` to an Int
    // drops color-space and component information and produces the wrong toolbar color.
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    var showMapSheet by remember { mutableStateOf(false) }
    var selectedPhoto by remember(state.name) { mutableStateOf<Int?>(null) }
    var showDeliveryPicker by remember { mutableStateOf(false) }
    val deliveryLinks = state.deliveryLinks
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stackedActions = density.fontScale >= 1.4f
    var footerHeight by remember { mutableStateOf(0.dp) }
    fun openDelivery(platform: String) {
        onDeliveryOpen(platform)?.let { ExternalActions.openLink(context, it, toolbarColor) }
    }

    // The cover extends behind the status bar. Use light status icons while the detail is
    // visible so they contrast with the dark cover overlay, then restore the previous
    // setting.
    val activity = context as? android.app.Activity
    androidx.compose.runtime.DisposableEffect(activity) {
        val controller = activity?.let {
            androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView)
        }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }

    selectedPhoto?.let { initialIndex ->
        VenuePhotoPreview(state.photos.map { it.url }, state.name, initialIndex) { selectedPhoto = null }
    }

    val error = state.error
    if (error != null) {
        Box(modifier.fillMaxSize(), Alignment.Center) {
            ErrorState(error = error, onRetry = onRetry)
        }
        return
    }

    if (state.isLoading) {
        Column(
            modifier.fillMaxSize().padding(16.dp).statusBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 11f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            TextSkeleton(0.4f)
            TextSkeleton(0.75f)
            TextSkeleton(0.9f)
        }
        return
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalFlatVenueSections provides true) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = if (state.primaryAction is PrimaryAction.None && deliveryLinks.isEmpty()) 32.dp
                    else if (footerHeight > 0.dp) footerHeight + 24.dp else 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // ── Cover ────────────────────────────────────────────────────────
            item(key = "portada") {
                CoverHeader(
                    imageUrl = state.coverUrl,
                    name = state.name,
                    onBack = onBack,
                    onShare = {
                        ExternalActions.share(
                            context,
                            "${state.name} — ${ExternalActions.shareUrl(state.shareUrl)}",
                            state.name,
                        )
                    },
                )
            }

            // ── Identity ─────────────────────────────────────────────────────
            item(key = "identidad") {
                SectionCard(topPadding = 0.dp, bottomPadding = 10.dp) {
                    state.categoryLabel?.let {
                        CategoryPill(it, Modifier.padding(bottom = 8.dp))
                    }
                    Text(
                        text = state.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    DetailStatus(state)
                    com.clicklocal.vvn.android.passport.PassportEntryPoint(venueId = venueId)

                }
            }

            // ── Description, tags and Instagram ──────────────────────────────
            if (state.description != null || state.tags.isNotEmpty() || state.instagramUrl != null) {
                item(key = "acerca") {
                    SectionCard(topPadding = 10.dp, bottomPadding = 10.dp) {
                        state.description?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.tags.isNotEmpty()) {
                            androidx.compose.foundation.layout.FlowRow(
                                Modifier.padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.tags.forEach { tag ->
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                        state.instagramUrl?.let { url ->
                            OutlinedButton(
                                onClick = { ExternalActions.openLink(context, url, toolbarColor) },
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .heightIn(min = MinTouchTarget),
                            ) {
                                Text("Ver Instagram")
                            }
                        }
                    }
                }
            }

            if (state.showRating) item(key = "calificacion") {
                SectionCard(topPadding = 12.dp) {
                    SectionHeading("Calificación")
                    if (state.ratingAvgLabel != null) {
                        Text("${state.ratingAvgLabel} de 5 · ${state.ratingCount} calificaciones", style = MaterialTheme.typography.titleLarge)
                    } else {
                        Text(if (state.ratingCount == 0) "Aún no tiene calificaciones. Sé el primero." else "${state.ratingCount} personas ya calificaron este negocio. El promedio se muestra a partir de 3.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    VenueRatingControls(state.voting, onOpenRating, onSubmitRating)
                    if (state.googleReviewUrl != null) {
                        GoogleReviewButton(
                            onClick = {
                                onGoogleReviewOpen()?.let { ExternalActions.openLink(context, it, toolbarColor) }
                            },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }

            // ── Shopping center ──────────────────────────────────────────────
            state.plaza?.let { plaza ->
                item(key = "plaza") {
                    PlazaBanner(
                        name = plaza.name,
                        coverUrl = plaza.coverUrl,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }

            // ── Hours ────────────────────────────────────────────────────────
            if (state.showHours) {
                item(key = "horario") {
                    HoursTable(
                        rows = state.hours,
                        todayLabel = state.todayHoursLabel,
                    )
                }
            }

            // ── Location, map and directions ─────────────────────────────────
            item(key = "ubicacion") {
                SectionCard {
                    SectionHeading("Ubicación")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = state.locationLine ?: "Ubicación no publicada",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.isAmbulatory) {
                                Text(
                                    text = "· Ambulante",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.vvn.amberText,
                                )
                            }
                        }
                    }

                    state.mapPin?.let { pin ->
                        Box(
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showMapSheet = true },
                        ) {
                            VenueMap(lat = pin.lat, lng = pin.lng, label = pin.label)
                            Text(
                                text = "Toca para ampliar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    state.directions?.let { links ->
                        FilledTonalButton(
                            onClick = {
                                ExternalActions.openDirections(context, links.geo, links.webFallback)
                            },
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .fillMaxWidth()
                                .heightIn(min = MinTouchTarget),
                        ) {
                            Icon(
                                Icons.Outlined.Directions,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Cómo llegar")
                        }
                    }
                }
            }

            // ── Locked sections ──────────────────────────────────────────────
            if (state.showLockedBlock) {
                item(key = "candados") {
                    LockedFeaturesBlock(
                        features = state.lockedFeatures,
                    )
                }
            }

            // ── Photos ───────────────────────────────────────────────────────
            if (state.photos.isNotEmpty()) {
                item(key = "fotos") {
                    SectionCard {
                        SectionHeading("Fotos")
                        // Limit the gallery to 10 photos and let it scroll with venue
                        // detail.
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.photos.chunked(3).forEachIndexed { rowIndex, row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    row.forEachIndexed { columnIndex, photo ->
                                        key(photo.id) {
                                            SubcomposeAsyncImage(
                                                model = photo.url,
                                                contentDescription = "Foto ${rowIndex * 3 + columnIndex + 1} de ${state.photos.size} de ${state.name}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .clickable(onClickLabel = "Abrir vista previa") {
                                                        selectedPhoto = rowIndex * 3 + columnIndex
                                                    },
                                                loading = {},
                                                error = {},
                                            )
                                        }
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }

            // ── Offers ───────────────────────────────────────────────────────
            if (state.promotions.isNotEmpty()) {
                item(key = "ofertas-h") {
                    Text(
                        text = "Ofertas del negocio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                items(state.promotions, key = { "promo-${it.id}" }) { promo ->
                    PromotionTicket(
                        promo = promo,
                        venueName = state.name,
                        venueLogoUrl = state.venue?.media?.logoUrl,
                        onCopyCode = { code ->
                            ExternalActions.copyToClipboard(context, "Código de cupón", code).also { copied ->
                                if (copied) onPromotionCopied(promo.id)
                            }
                        },
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }

            // ── Daily update ─────────────────────────────────────────────────
            state.dailyUpdate?.let { update ->
                item(key = "dia") {
                    Card(
                        modifier = Modifier.padding(
                            start = 12.dp, end = 12.dp,
                            top = if (state.promotions.isEmpty()) 20.dp else 0.dp,
                            bottom = 20.dp,
                        ).fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.vvn.greenWash,
                        ),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Actualización del día",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            update.text?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            update.imageUrl?.let { url ->
                                SubcomposeAsyncImage(
                                    model = url,
                                    contentDescription = "Foto de la actualización del día",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    loading = {},
                                    error = {},
                                )
                            }
                        }
                    }
                }
            }

            // ── PDF catalog ──────────────────────────────────────────────────
            state.catalogUrl?.let { url ->
                item(key = "catalogo") {
                    SectionCard {
                        SectionHeading("Catálogo")
                        state.catalogUpdatedLabel?.let {
                            Text(
                                text = "Actualizado: $it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        FilledTonalButton(
                            onClick = { ExternalActions.openLink(context, url, toolbarColor) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTarget),
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Abrir catálogo completo")
                        }
                    }
                }
            }

            // ── Menu and products ────────────────────────────────────────────
            if (state.menuItems.isNotEmpty()) {
                item(key = "menu") {
                    SectionCard {
                        SectionHeading(state.menuTitle)
                        // The shared layer groups menu rows and formats prices. The old
                        // Kotlin and Swift grouping and formatting paths produced
                        // inconsistent results.
                        state.menuGroups.forEach { group ->
                            if (group.category.isNotBlank()) {
                                Text(
                                    text = group.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            group.rows.forEach { row -> PriceRow(row) }
                        }
                    }
                }
            }

            // ── Services ─────────────────────────────────────────────────────
            if (state.services.isNotEmpty()) {
                item(key = "servicios") {
                    SectionCard {
                        SectionHeading("Servicios")
                        state.serviceRows.forEach { row -> PriceRow(row) }
                    }
                }
            }

            // ── Claim the listing ────────────────────────────────────────────
            if (state.showClaimBanner) {
                item(key = "reclamo") {
                    SectionCard {
                        Text(
                            text = "¿Eres el dueño de este negocio? Reclámalo para gestionar " +
                                "tu ficha, horarios y ofertas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BusinessWhatsAppAction(venueName = state.name) { onClick, enabled ->
                            FilledTonalButton(
                                onClick = onClick,
                                enabled = enabled,
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .heightIn(min = MinTouchTarget),
                            ) {
                                Text("Reclamar este negocio")
                            }
                        }
                    }
                }
            }

            // ── Report ───────────────────────────────────────────────────────
            state.reportWhatsAppUrl?.let { url ->
                item(key = "reportar") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                        // Use `TextButton` for the TalkBack button role, ripple and minimum
                        // touch target. Clickable `Text` is announced as text.
                        TextButton(
                            onClick = { ExternalActions.openLink(context, url, toolbarColor) },
                            modifier = Modifier.heightIn(min = MinTouchTarget),
                        ) {
                            Text(
                                text = "¿Información incorrecta? Repórtala",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // ── Bottom action within thumb reach ─────────────────────────────────
        if (state.primaryAction !is PrimaryAction.None || deliveryLinks.isNotEmpty()) {
            BottomActionBar(Modifier.align(Alignment.BottomCenter).onSizeChanged {
                footerHeight = with(density) { it.height.toDp() }
            }) {
                val onDelivery = {
                    if (deliveryLinks.size == 1) openDelivery(deliveryLinks.first().platform)
                    else showDeliveryPicker = true
                }
                if (stackedActions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VenueFooterActions(state, onPrimaryAction, onDelivery, Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VenueFooterActions(state, onPrimaryAction, onDelivery, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    }

    if (showDeliveryPicker && deliveryLinks.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showDeliveryPicker = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
                Text("Pedir a domicilio", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Elige una plataforma para ${state.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                deliveryLinks.forEach { link ->
                    TextButton(onClick = { showDeliveryPicker = false; openDelivery(link.platform) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)) {
                        Text("Pedir en ${link.label}")
                    }
                }
                TextButton(onClick = { showDeliveryPicker = false }, modifier = Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)) { Text("Cancelar") }
            }
        }
    }

    // Show the full-size map in a modal sheet.
    val sheetPin = state.mapPin
    if (showMapSheet && sheetPin != null) {
        ModalBottomSheet(
            onDismissRequest = { showMapSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    text = state.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                Box(Modifier.weight(1f)) {
                    VenueMapFull(
                        lat = sheetPin.lat,
                        lng = sheetPin.lng,
                        label = sheetPin.label,
                    )
                }
                state.directions?.let { links ->
                    FilledTonalButton(
                        onClick = {
                            ExternalActions.openDirections(context, links.geo, links.webFallback)
                        },
                        modifier = Modifier
                            .padding(20.dp)
                            .fillMaxWidth()
                            .heightIn(min = MinTouchTarget)
                            .navigationBarsPadding(),
                    ) {
                        Text("Cómo llegar")
                    }
                }
            }
        }
    }
}

/**
 * Fixed bottom action within thumb reach. Pass `align(BottomCenter)` from the parent's
 * `BoxScope` so it sits at the bottom instead of the default top-left position.
 */
@Composable
private fun BottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        content()
    }
}

@Composable
private fun CoverHeader(
    imageUrl: String?,
    name: String,
    onBack: () -> Unit,
    onShare: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 12f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (imageUrl != null) {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {},
                error = {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(listOf(Brand.Green, Brand.GreenDark)),
                        ),
                        Alignment.Center,
                    ) {
                        Text(
                            text = name.take(1),
                            fontSize = 56.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                },
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Brand.Green, Brand.GreenDark)),
                ),
                Alignment.Center,
            ) {
                Text(
                    text = name.take(1),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.25f),
                    0.45f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.35f),
                ),
            ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            CircleIconButton(
                onClick = onBack,
                label = "Volver",
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
            )
            Spacer(Modifier.weight(1f))
            CircleIconButton(
                onClick = onShare,
                label = "Compartir negocio",
                icon = Icons.Outlined.Share,
                iconSize = 18.dp,
            )
            Spacer(Modifier.size(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                VvnLogo(size = 13.sp)
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(24.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)))

    }
}

/**
 * Round cover button with a full 48 dp target and an accessible action label.
 */
@Composable
private fun CircleIconButton(
    onClick: () -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
) {
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(MinTouchTarget)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlazaBanner(name: String, coverUrl: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (coverUrl != null) {
            SubcomposeAsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {},
                error = {},
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Black.copy(alpha = 0.32f),
                    1f to Color.Black.copy(alpha = 0.72f),
                ),
            ),
        )
        Row(
            Modifier.fillMaxSize().padding(14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "UBICADO EN",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Menu-style name and price row. [MenuRow.priceLabel] is formatted by `Money` in the shared
 * layer. The old `toLong()` formatter dropped cents, so $129.50 appeared as "$129" and
 * differed from iOS and the web.
 */
@Composable
private fun PriceRow(row: MenuRow) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = row.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            row.description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            row.meta?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
        Text(
            text = row.priceLabel ?: "A consultar",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (row.priceLabel != null) FontWeight.SemiBold else FontWeight.Normal,
            color = if (row.priceLabel != null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DetailStatus(state: VenueDetailState) {
    val open = state.status == com.clicklocal.vvn.model.VenueStatus.OPEN
    androidx.compose.foundation.layout.FlowRow(
        Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(38.dp, 22.dp).background(if (open) Brand.Green else Color(0xFFD1D5DB), CircleShape)
                .padding(3.dp)) {
                Box(Modifier.align(if (open) Alignment.CenterEnd else Alignment.CenterStart).size(16.dp).background(Color.White, CircleShape))
            }
            Text(if (open) "Abierto" else "Cerrado", style = MaterialTheme.typography.labelMedium,
                color = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.updatedLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun VenueFooterActions(state: VenueDetailState, onPrimaryAction: () -> Unit, onDelivery: () -> Unit, buttonModifier: Modifier) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    val compact = state.deliveryLinks.isNotEmpty()
    when (val action = state.primaryAction) {
        is PrimaryAction.WhatsApp -> Button(
            onClick = { onPrimaryAction(); ExternalActions.openWhatsApp(context, action.deepLink, action.chatUrl) },
            colors = ButtonDefaults.buttonColors(containerColor = Brand.WhatsApp),
            modifier = buttonModifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (compact) "WhatsApp" else "Contactar por WhatsApp", color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        is PrimaryAction.Website -> Button(
            onClick = { onPrimaryAction(); ExternalActions.openLink(context, action.url, toolbarColor) },
            modifier = buttonModifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        ) { Text(if (compact) "Página web" else "Visitar página web", fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold) }
        PrimaryAction.None -> Unit
    }
    if (compact) Button(
        onClick = onDelivery, modifier = buttonModifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3130)),
    ) {
        Text(if (state.deliveryLinks.size == 1) "Pedir en ${state.deliveryLinks.first().label}" else "Pedir a domicilio",
            color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}
