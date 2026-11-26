package com.clicklocal.vvn.android.venue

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Place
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * Ficha de negocio.
 *
 * El orden y la visibilidad de cada sección los decidió el núcleo
 * ([VenueDetailState]): aquí no se evalúa el gate Pro ni se recalcula el estado.
 * Esa separación es la que evita que Android e iOS terminen capando cosas
 * distintas, que es exactamente lo que pasó entre `VenueDetail.tsx` y
 * `isFichaLocked` en la web.
 *
 * Patrones nativos:
 *  - Sin botón "atrás" propio sobre la portada como único camino: el back del
 *    sistema y el gesto predictivo funcionan, y el botón flotante es un extra.
 *  - El mapa grande va en `ModalBottomSheet`, no en un overlay propio.
 *  - "Cómo llegar" lanza `geo:` y deja el selector al sistema.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VenueDetailScreen(
    state: VenueDetailState,
    onOpenRating: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPrimaryAction: () -> Unit,
    onPromotionCopied: (String) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // `.toArgb()`, no `.value.toInt()`: `Color.value` es la representación
    // empaquetada en 64 bits (componentes en coma flotante + id de espacio de
    // color), así que truncarla a Int daba un ARGB sin relación con el verde y
    // la barra de Custom Tabs salía de un color arbitrario.
    val toolbarColor = MaterialTheme.colorScheme.primary.toArgb()
    var showMapSheet by remember { mutableStateOf(false) }

    // La portada llega hasta arriba de todo, debajo de la barra de estado. Con
    // los iconos oscuros del tema claro, la hora queda ilegible sobre una foto
    // oscura. Mientras la ficha está visible se fuerzan iconos claros, que es lo
    // que funciona contra el velo oscuro de la portada, y al salir se restaura.
    val activity = context as? android.app.Activity
    androidx.compose.runtime.DisposableEffect(activity) {
        val controller = activity?.let {
            androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView)
        }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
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

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = if (state.primaryAction is PrimaryAction.None) 32.dp else 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Portada ──────────────────────────────────────────────────────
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

            // ── Identidad ────────────────────────────────────────────────────
            item(key = "identidad") {
                SectionCard(Modifier.padding(horizontal = 12.dp)) {
                    state.categoryLabel?.let {
                        CategoryPill(it, Modifier.padding(bottom = 8.dp))
                    }
                    Text(
                        text = state.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusPill(state.status)
                        if (state.showRating) {
                            RatingBadge(state.ratingAvgLabel, state.ratingCount, onSurface = true)
                            if (state.ratingAvgLabel == null) {
                                Text(
                                    text = if (state.ratingCount == 0) {
                                        "Sin calificaciones"
                                    } else {
                                        "${state.ratingCount} de 3 votos para mostrar promedio"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    VenueRatingControls(state.voting, onOpenRating, onSubmitRating)
                }
            }

            // ── Descripción, etiquetas e Instagram ───────────────────────────
            if (state.description != null || state.tags.isNotEmpty() || state.instagramUrl != null) {
                item(key = "acerca") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
                        state.description?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.tags.isNotEmpty()) {
                            Row(
                                Modifier.padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.tags.take(6).forEach { tag ->
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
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

            // ── Plaza ────────────────────────────────────────────────────────
            state.plaza?.let { plaza ->
                item(key = "plaza") {
                    PlazaBanner(
                        name = plaza.name,
                        coverUrl = plaza.coverUrl,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // ── Horario ──────────────────────────────────────────────────────
            if (state.showHours) {
                item(key = "horario") {
                    HoursTable(
                        rows = state.hours,
                        todayLabel = state.todayHoursLabel,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // ── Ubicación, mapa y cómo llegar ────────────────────────────────
            item(key = "ubicacion") {
                SectionCard(Modifier.padding(horizontal = 12.dp)) {
                    SectionHeading("Ubicación")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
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

            // ── Bloque de candados (ficha capada) ────────────────────────────
            if (state.showLockedBlock) {
                item(key = "candados") {
                    LockedFeaturesBlock(
                        features = state.lockedFeatures,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // ── Fotos ────────────────────────────────────────────────────────
            if (state.photos.isNotEmpty()) {
                item(key = "fotos") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
                        SectionHeading("Fotos")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.photos, key = { it.id }) { photo ->
                                SubcomposeAsyncImage(
                                    model = photo.url,
                                    contentDescription = "Foto de ${state.name}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    loading = {},
                                    error = {},
                                )
                            }
                        }
                    }
                }
            }

            // ── Ofertas ──────────────────────────────────────────────────────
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
                        onCopyCode = { code ->
                            ExternalActions.copyToClipboard(context, "Código de cupón", code).also { copied ->
                                if (copied) onPromotionCopied(promo.id)
                            }
                        },
                        onShare = {
                            val code = promo.code?.let { " Código: $it." } ?: ""
                            val url = ExternalActions.shareUrl(state.shareUrl, promotion = true)
                            ExternalActions.share(
                                context,
                                "${promo.title}$code — ${state.name}\n$url",
                                promo.title,
                            )
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // ── Actualización del día ────────────────────────────────────────
            state.dailyUpdate?.let { update ->
                item(key = "dia") {
                    Card(
                        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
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
                                Icon(
                                    Icons.Outlined.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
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

            // ── Catálogo PDF ─────────────────────────────────────────────────
            state.catalogUrl?.let { url ->
                item(key = "catalogo") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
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

            // ── Menú / Productos ─────────────────────────────────────────────
            if (state.menuItems.isNotEmpty()) {
                item(key = "menu") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
                        SectionHeading(state.menuTitle)
                        // El agrupado y el precio ya vienen resueltos del núcleo:
                        // antes se agrupaba aquí con `groupBy` y en SwiftUI con un
                        // bucle a mano, y el precio se formateaba por separado en
                        // cada plataforma con tres resultados distintos.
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

            // ── Servicios ────────────────────────────────────────────────────
            if (state.services.isNotEmpty()) {
                item(key = "servicios") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
                        SectionHeading("Servicios")
                        state.serviceRows.forEach { row -> PriceRow(row) }
                    }
                }
            }

            // ── Reclamo ──────────────────────────────────────────────────────
            if (state.showClaimBanner) {
                item(key = "reclamo") {
                    SectionCard(Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = "¿Eres el dueño de este negocio? Reclámalo para gestionar " +
                                "tu ficha, horarios y ofertas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(
                            onClick = {
                                ExternalActions.openLink(
                                    context,
                                    "https://vivevallenorte.com/planes?marca=vvn",
                                    toolbarColor,
                                )
                            },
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

            // ── Reportar ─────────────────────────────────────────────────────
            state.reportWhatsAppUrl?.let { url ->
                item(key = "reportar") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                        // `TextButton` y no un `Text` con `clickable`: el botón ya
                        // trae el rol de botón para TalkBack, el ripple y el
                        // tamaño mínimo. Un `Text` clicable se anuncia como texto.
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

        // ── Botón fijo inferior (zona del pulgar) ────────────────────────────
        when (val action = state.primaryAction) {
            is PrimaryAction.WhatsApp -> BottomActionBar(Modifier.align(Alignment.BottomCenter)) {
                Button(
                    onClick = {
                        onPrimaryAction()
                        ExternalActions.openWhatsApp(context, action.deepLink, action.chatUrl)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.WhatsApp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text("Contactar por WhatsApp", color = Color.White, fontSize = 15.sp)
                }
            }

            is PrimaryAction.Website -> BottomActionBar(Modifier.align(Alignment.BottomCenter)) {
                Button(
                    onClick = {
                        onPrimaryAction()
                        ExternalActions.openLink(context, action.url, toolbarColor)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(
                        Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Visitar página web", fontSize = 15.sp)
                }
            }

            PrimaryAction.None -> Unit
        }
    }

    // Mapa grande en hoja modal, no en un overlay propio.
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
 * Barra fija inferior, en la zona del pulgar.
 *
 * Recibe el modifier desde el `BoxScope` del padre: sin `align(BottomCenter)`
 * un `Box` coloca a sus hijos arriba a la izquierda, y la barra terminaba
 * encima de la barra de estado en lugar de al alcance del pulgar.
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
    }
}

/**
 * Botón circular sobre la portada. 48 dp completos, con etiqueta accesible: un
 * icono sin texto tiene que decir qué hace.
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
 * Fila nombre ···· precio, estilo carta.
 *
 * El precio llega ya formateado en [MenuRow.priceLabel]: el formateador local
 * que vivía aquí truncaba los centavos con `toLong()` (un platillo de $129.50
 * se pintaba "$129") y no coincidía ni con iOS ni con la web. Ahora el texto lo
 * produce `Money` en el núcleo.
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
