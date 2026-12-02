package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clicklocal.vvn.android.common.ViewerPhoto
import com.clicklocal.vvn.android.common.viewerDragOffset

@Composable
internal fun VenuePhotoPreview(urls: List<String>, venueName: String, initialIndex: Int, onClose: () -> Unit) {
    val pager = rememberPagerState(initialPage = initialIndex, pageCount = { urls.size })
    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val offset = viewerDragOffset(dragY)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).semantics { dismiss { onClose(); true } }) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = zoomedPage != pager.currentPage,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize().graphicsLayer { translationY = offset },
                key = { it },
            ) { page ->
                ViewerPhoto(
                    url = urls[page],
                    description = "Foto ${page + 1} de ${urls.size} de $venueName",
                    onClose = onClose,
                    modifier = Modifier.fillMaxSize(),
                    active = page == pager.currentPage,
                    onZoom = { zoomed ->
                        if (zoomed && page == pager.currentPage) zoomedPage = page
                        if (!zoomed && zoomedPage == page) zoomedPage = null
                    },
                    onDrag = { dragY = it },
                )
            }
            if (urls.size > 1) {
                Text(
                    "${pager.currentPage + 1} de ${urls.size}",
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)
                        .graphicsLayer { translationY = offset }
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }
    }
}
