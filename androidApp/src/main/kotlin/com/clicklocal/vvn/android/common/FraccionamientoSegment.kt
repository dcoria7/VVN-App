package com.clicklocal.vvn.android.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.model.Fraccionamiento

@Composable
fun FraccionamientoSegment(
    zones: List<Fraccionamiento>,
    selectedSlug: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (zones.isEmpty()) return
    val dark = isSystemInDarkTheme()
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, if (dark) Brand.HairlineDark else Color(0xFFC8BEB1), RoundedCornerShape(12.dp))
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        zones.forEach { zone ->
            val selected = zone.slug == selectedSlug
            Box(
                Modifier.weight(1f).heightIn(min = MinTouchTarget)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) Brand.Green else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(zone.slug) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(zone.name, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    color = if (selected) Color.White else if (dark) Brand.TextOnDark else Color(0xFF113A29))
            }
        }
    }
}
