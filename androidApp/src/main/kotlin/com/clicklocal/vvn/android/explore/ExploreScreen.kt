package com.clicklocal.vvn.android.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.common.ErrorState
import com.clicklocal.vvn.android.common.FullScreenSkeleton
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.android.common.NoResultsState
import com.clicklocal.vvn.presentation.ExploreState
import com.clicklocal.vvn.presentation.FilterChip as CoreChip
import com.clicklocal.vvn.presentation.VenueCard

/**
 * Pantalla Explorar.
 *
 * La UI no deriva nada: el filtrado, el orden, la agrupación y la paginación ya
 * vienen resueltos en [ExploreState] desde el núcleo. Esto solo pinta.
 *
 * Patrones nativos de Android, distintos de la web a propósito:
 *  - `SearchBar` de Material 3, no un TextField con lupa dibujada.
 *  - `FilterChip` en `LazyRow`.
 *  - `LazyVerticalGrid` con `key` estable (el id, nunca el índice).
 *  - `PullToRefreshBox` en vez de un botón "actualizar".
 *  - Scroll infinito de 10 en 10 en vez del botón "Cargar más" de la web, con
 *    un botón equivalente siempre presente: ningún gesto es el único camino.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreState,
    onQueryChange: (String) -> Unit,
    onChipSelect: (String) -> Unit,
    onVenueClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMoreOpen: () -> Unit,
    onLoadMoreClosed: () -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val error = state.error
    if (error != null && state.openTotal == 0 && state.closedTotal == 0) {
        Box(modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
            ErrorState(error = error, onRetry = onRetry)
        }
        return
    }

    if (state.isLoading && state.openTotal == 0 && state.closedTotal == 0) {
        FullScreenSkeleton(modifier.fillMaxSize().padding(contentPadding))
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // El SearchBar de Material 3 **no** puede vivir dentro de un item de
        // LazyVerticalGrid: al expandirse pide altura sin límite y la celda le
        // da una fija, lo que revienta con "Can't represent a width/height in
        // Constraints". Va fuera, que además es donde Material 3 lo espera.
        ExploreSearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
            subtitle = state.subtitle,
        )

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    // El inset inferior viene del Scaffold: sin esto la última fila
                    // se mete debajo de la barra de navegación.
                    bottom = 24.dp + contentPadding.calculateBottomPadding(),
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.chips.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "chips") {
                        CategoryChipRow(chips = state.chips, onSelect = onChipSelect)
                    }
                }

                if (state.showingParques) {
                    if (state.parques.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "sin-parques") {
                            EmptySection("Este fraccionamiento no tiene parques registrados.")
                        }
                    } else {
                        items(state.parques, key = { "parque-${it.id}" }) { parque ->
                            ParqueCardView(name = parque.name, imageUrl = parque.coverUrl)
                        }
                    }
                    return@LazyVerticalGrid
                }

                if (state.openTotal == 0 && state.closedTotal == 0) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "vacio") {
                        if (state.query.isNotBlank()) {
                            NoResultsState(
                                query = state.query,
                                onClearQuery = onClearQuery,
                                suggestions = if (state.suggestions.isEmpty()) {
                                    null
                                } else {
                                    { SuggestionRow(state.suggestions, onVenueClick) }
                                },
                            )
                        } else {
                            EmptySection("Todavía no hay negocios en este filtro.")
                        }
                    }
                    return@LazyVerticalGrid
                }

                if (state.openVenues.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h-abiertos") {
                        GroupHeading("Abiertos ahora", state.openTotal)
                    }
                    items(state.openVenues, key = { "abierto-${it.id}" }) { card ->
                        VenueCardView(card = card, onClick = { onVenueClick(card.id) })
                    }
                    if (state.hasMoreOpen) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "mas-abiertos") {
                            LoadMoreButton(state.openTotal - state.openVenues.size, onLoadMoreOpen)
                        }
                    }
                }

                if (state.closedVenues.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h-cerrados") {
                        GroupHeading("Cerrados ahora", state.closedTotal)
                    }
                    items(state.closedVenues, key = { "cerrado-${it.id}" }) { card ->
                        VenueCardView(card = card, onClick = { onVenueClick(card.id) })
                    }
                    if (state.hasMoreClosed) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "mas-cerrados") {
                            LoadMoreButton(state.closedTotal - state.closedVenues.size, onLoadMoreClosed)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExploreSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    subtitle: String,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        // El SearchBar se queda **acoplado**: `expanded` nunca se pone en true.
        // Expandirlo ocupa la pantalla completa con una zona de sugerencias que
        // en este diseño está vacía —los resultados viven en la cuadrícula de
        // abajo, y se filtran conforme se escribe—, así que el vecino vería un
        // panel en blanco. Un SearchBar acoplado es un patrón válido de
        // Material 3 justo para este caso.
        SearchBar(
            inputField = {
                SearchBarDefaults.InputField(
                    query = query,
                    onQueryChange = onQueryChange,
                    onSearch = { keyboard?.hide() },
                    expanded = false,
                    onExpandedChange = { },
                    placeholder = { Text("Buscar negocio, plaza o giro") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Limpiar búsqueda",
                                )
                            }
                        }
                    },
                )
            },
            expanded = false,
            onExpandedChange = { },
            modifier = Modifier.fillMaxWidth(),
            content = { },
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun CategoryChipRow(chips: List<CoreChip>, onSelect: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips, key = { it.value }) { chip ->
            FilterChip(
                selected = chip.isSelected,
                onClick = { onSelect(chip.value) },
                label = { Text(chip.label) },
                leadingIcon = if (chip.value == CoreChip.PARQUES) {
                    {
                        Icon(
                            Icons.Outlined.Park,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
                // Los chips también son objetivos táctiles de pleno derecho.
                modifier = Modifier.heightIn(min = MinTouchTarget),
            )
        }
    }
}

@Composable
private fun GroupHeading(title: String, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadMoreButton(remaining: Int, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.heightIn(min = MinTouchTarget),
        ) {
            Text("Ver $remaining más")
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp).padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun SuggestionRow(suggestions: List<VenueCard>, onVenueClick: (String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(suggestions, key = { it.id }) { card ->
            Box(Modifier.size(width = 140.dp, height = 187.dp)) {
                VenueCardView(card = card, onClick = { onVenueClick(card.id) })
            }
        }
    }
}

@Composable
private fun EmptySection(text: String) {
    Box(
        Modifier.fillMaxWidth().height(160.dp).padding(24.dp),
        Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
