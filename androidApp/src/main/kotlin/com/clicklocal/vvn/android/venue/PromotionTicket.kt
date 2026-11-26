package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clicklocal.vvn.android.common.MinTouchTarget
import com.clicklocal.vvn.android.theme.Brand
import com.clicklocal.vvn.android.theme.vvn
import com.clicklocal.vvn.presentation.PromotionCard

/**
 * Tarjeta de oferta o cupón, estilo boleto: talón de valor, perforación punteada
 * y detalle. Es la superficie que paga el negocio Pro, así que se le da el mismo
 * peso visual que en la web.
 *
 * El código se copia al portapapeles con un botón de 48 dp y confirmación
 * visible — no un toast que se pierde.
 */
@Composable
fun PromotionTicket(
    promo: PromotionCard,
    onCopyCode: (String) -> Boolean,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var copied by remember(promo.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1600)
            copied = false
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        // `height(IntrinsicSize.Min)` es lo que permite que el talón y la
        // perforación usen `fillMaxHeight`: sin esto el Row les ofrece altura
        // infinita y el talón de color quedaba del alto de su texto, dejando el
        // resto del borde izquierdo en blanco. iOS ya lo hacía con
        // `.frame(maxHeight: .infinity)`.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // ── Talón de valor ───────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .fillMaxHeight()
                    .background(
                        if (promo.isRedeemableCoupon) Brand.Green else MaterialTheme.vvn.greenWash,
                    )
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (promo.isRedeemableCoupon) "CUPÓN" else "OFERTA",
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (promo.isRedeemableCoupon) {
                        Color.White.copy(alpha = 0.75f)
                    } else {
                        Brand.Green.copy(alpha = 0.65f)
                    },
                )
                Text(
                    text = promo.badgeLabel,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (promo.isRedeemableCoupon) Color.White else Brand.Green,
                )
            }

            // Perforación. Era `width(1.dp).height(1.dp)`: un punto de 1 dp²
            // que no se veía, en vez de la línea vertical que separa el talón.
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )

            // ── Detalle ──────────────────────────────────────────────────────
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = promo.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                promo.description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val code = promo.code
                if (promo.isRedeemableCoupon && code != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.vvn.greenWash)
                                .border(
                                    1.dp,
                                    Brand.Green.copy(alpha = 0.35f),
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "CÓDIGO",
                                fontSize = 9.sp,
                                letterSpacing = 1.sp,
                                color = Brand.Green.copy(alpha = 0.7f),
                            )
                            Text(
                                text = code,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.sp,
                                color = Brand.Green,
                            )
                        }
                        FilledTonalIconButton(
                            onClick = { copied = onCopyCode(code) },
                            modifier = Modifier.size(MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = if (copied) "Código copiado" else "Copiar código",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FilledTonalIconButton(
                            onClick = onShare,
                            modifier = Modifier.size(MinTouchTarget),
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Compartir cupón",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    androidx.compose.material3.OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.heightIn(min = MinTouchTarget),
                    ) {
                        Icon(
                            Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Compartir")
                    }
                }

                promo.validityLabel?.let {
                    ValidityPill(label = it, isEndingSoon = promo.isEndingSoon)
                }
                promo.terms?.let {
                    Text(
                        text = it,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}
