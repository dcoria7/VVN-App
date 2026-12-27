package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.clicklocal.vvn.android.common.BusinessWhatsAppAction
import com.clicklocal.vvn.android.common.CategoryPill
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.common.PromoBadge
import com.clicklocal.vvn.android.common.RatingBadge
import com.clicklocal.vvn.android.common.StatusPill
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.presentation.PlazaDetailState
import com.clicklocal.vvn.presentation.PlazaVenueRow

/**
 * Shopping center detail, opened from the "Ubicado en" banner of a venue. Follows the
 * section order of the web page and links to each of its businesses.
 */
@Composable
fun PlazaDetailScreen(
    state: PlazaDetailState,
    onVenueClick: (String) -> Unit,
    onRentTap: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMapSheet by remember { mutableStateOf(false) }

    val error = state.error
    if (error != null) {
        Box(modifier.fillMaxSize(), Alignment.Center) { ErrorState(error = error, onRetry = onRetry) }
        return
    }
    if (state.isLoading) {
        DetailLoading(modifier)
        return
    }

    LightStatusBarIcons()

    CompositionLocalProvider(LocalFlatVenueSections provides true) {
        LazyColumn(
            modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            item(key = "portada") {
                CoverHeader(imageUrl = state.coverUrl, name = state.name, onBack = onBack, onShare = null)
            }

            item(key = "identidad") {
                SectionCard(topPadding = 0.dp, bottomPadding = 14.dp) {
                    CategoryPill("Plaza comercial", Modifier.padding(bottom = 8.dp))
                    Text(
                        text = state.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = state.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (state.description != null || state.amenities.isNotEmpty()) {
                item(key = "acerca") {
                    SectionCard {
                        state.description?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.amenities.isNotEmpty()) {
                            KeywordTags(
                                state.amenities,
                                Modifier.padding(top = if (state.description != null) 12.dp else 0.dp),
                            )
                        }
                    }
                }
            }

            state.mapPin?.let { pin ->
                item(key = "ubicacion") {
                    SectionCard {
                        SectionHeading("Ubicación")
                        MapPreview(pin, onClick = { showMapSheet = true })
                        state.directions?.let { DirectionsButton(it, Modifier.padding(top = 12.dp)) }
                    }
                }
            }

            item(key = "locales-titulo") {
                SectionHeading(
                    "¿Qué encuentras aquí?",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).semantics { heading() },
                )
            }
            if (state.venues.isEmpty()) {
                item(key = "locales-vacio") {
                    Text(
                        text = "Aún no hay locales registrados en esta plaza.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    )
                }
            }
            itemsIndexed(state.venues, key = { _, venue -> "local-${venue.id}" }) { index, venue ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                }
                PlazaVenueItem(venue, onClick = { onVenueClick(venue.id) })
            }

            item(key = "rentar") {
                HorizontalDivider(
                    Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
                RentSection(message = state.rentMessage, onRentTap = onRentTap)
            }
        }
    }

    val pin = state.mapPin
    if (showMapSheet && pin != null) {
        MapSheet(title = state.name, pin = pin, directions = state.directions, onDismiss = { showMapSheet = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlazaVenueItem(venue: PlazaVenueRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Abrir negocio", role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            Alignment.Center,
        ) {
            // The photo covers the icon once it loads.
            Icon(
                Icons.Outlined.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            if (venue.imageUrl != null) {
                AsyncImage(
                    model = venue.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = venue.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            venue.detail?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(venue.status, compact = true)
                if (venue.hasPromo) PromoBadge()
                RatingBadge(venue.ratingAvgLabel, venue.ratingCount, onSurface = true)
            }
        }
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun RentSection(message: String, onRentTap: () -> Unit) {
    SectionCard {
        Text(
            text = "¿Quieres rentar en esta plaza?",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Tenemos locales disponibles. Escríbenos y te pasamos los informes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        BusinessWhatsAppAction(message = message) { onClick, enabled ->
            Button(
                onClick = { onRentTap(); onClick() },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.WhatsApp, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Escríbenos por WhatsApp", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
