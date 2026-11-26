package com.clicklocal.vvn.android.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.clicklocal.vvn.android.theme.Brand

/**
 * Logo de Vive Valle Norte: tres renglones centrados — "Vive" en charcoal,
 * "Valle Norte" en verde, "by ClickLocal" en gris pequeño.
 *
 * Igual que en la web (`VvnLogo.tsx`), el wordmark usa una sans geométrica en
 * peso extra-bold y **no** la fuente de la UI. Todo es relativo al `size` que
 * recibe, así que escala con Dynamic Type sin romperse.
 */
@Composable
fun VvnLogo(
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
    onDark: Boolean = false,
) {
    val muted = if (onDark) Color.White else Brand.Charcoal
    val accent = if (onDark) Color.White else Brand.Green
    Column(
        modifier = modifier.semantics { contentDescription = "Vive Valle Norte, by ClickLocal" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = "Vive",
            color = muted,
            fontSize = size,
            lineHeight = size * 0.95f,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.SansSerif,
            letterSpacing = (-0.02f).em(size),
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Valle Norte",
            color = accent,
            fontSize = size,
            lineHeight = size * 0.95f,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.SansSerif,
            letterSpacing = (-0.02f).em(size),
            textAlign = TextAlign.Center,
        )
        Text(
            text = "by ClickLocal",
            color = muted.copy(alpha = if (onDark) 0.85f else 0.75f),
            fontSize = size * 0.38f,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center,
            modifier = Modifier,
        )
    }
}

/** El `letter-spacing` de la web va en `em`; aquí se convierte a sp. */
private fun Float.em(base: TextUnit): TextUnit = (this * base.value).sp

/** Versión en una línea, para barras angostas. */
@Composable
fun VvnWordmarkInline(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier = modifier) {
        Text(
            "Vive ",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            "Valle Norte",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
