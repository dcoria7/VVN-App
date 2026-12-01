package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clicklocal.vvn.android.common.SectionShape
import com.clicklocal.vvn.android.theme.vvn
import com.clicklocal.vvn.presentation.HoursRow

val LocalFlatVenueSections = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Contenedor blanco de sección, el de la web. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    topPadding: androidx.compose.ui.unit.Dp = 20.dp,
    bottomPadding: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalFlatVenueSections.current) {
        Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Column(Modifier.padding(top = topPadding, bottom = bottomPadding), content = content)
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
        return
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = SectionShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(bottom = 12.dp),
    )
}

/**
 * Tabla de horario, con el día de hoy resaltado. El índice de "hoy" lo decide el
 * núcleo en hora de Guadalajara: aquí no se consulta el reloj del dispositivo.
 */
@Composable
fun HoursTable(
    rows: List<HoursRow>,
    todayLabel: String?,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Horario",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            todayLabel?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            modifier = Modifier
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        ) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (row.isToday) {
                                MaterialTheme.vvn.greenWash
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.dayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (row.isToday) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (row.isToday) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = row.valueLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (row.isToday) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Bloque "Esta ficha apenas empieza".
 *
 * Sin esto, una ficha capada se ve casi vacía y un vecino nuevo asume que el
 * negocio no sirve. La rejilla de candados comunica el alcance completo del plan
 * ocupando poco, igual que `VenueLockedSections.tsx`.
 */
@Composable
fun LockedFeaturesBlock(
    features: List<String>,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Esta ficha apenas empieza",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.vvn.lockedLabel,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    "Por activar",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.vvn.lockedLabel,
                )
            }
        }
        Text(
            text = "Cuando el negocio la active, aquí verás:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        // Dos columnas sin LazyGrid: son 8 o 9 filas fijas y un grid perezoso
        // dentro de una columna perezosa pelea por el scroll.
        features.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { feature ->
                    LockedFeatureRow(feature, Modifier.weight(1f))
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LockedFeatureRow(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .heightIn(min = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.vvn.lockedLabel,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.vvn.lockedLock,
            modifier = Modifier.size(12.dp),
        )
    }
}

/** Pastilla de vigencia de una promoción. Ámbar si está por terminar. */
@Composable
fun ValidityPill(
    label: String,
    isEndingSoon: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(
                if (isEndingSoon) MaterialTheme.vvn.amberWash else androidx.compose.ui.graphics.Color.Transparent,
            )
            .padding(horizontal = if (isEndingSoon) 8.dp else 0.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (isEndingSoon) {
                MaterialTheme.vvn.amberText
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
