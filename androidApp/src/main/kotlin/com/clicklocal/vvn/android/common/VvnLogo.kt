package com.clicklocal.vvn.android.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.clicklocal.vvn.R

/** Official logo shared by headers and detail screens, with its original colors. */
@Composable
fun VvnLogo(
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
) {
    val density = LocalDensity.current
    Image(
        painter = painterResource(R.drawable.vvn_logo),
        contentDescription = "Vive Valle Norte, by ClickLocal",
        modifier = modifier.size(
            width = with(density) { (size * (90f / 17f)).toDp() },
            height = with(density) { (size * (42f / 17f)).toDp() },
        ),
    )
}
