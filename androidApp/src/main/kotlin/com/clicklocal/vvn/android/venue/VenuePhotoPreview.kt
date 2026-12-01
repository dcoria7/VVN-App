package com.clicklocal.vvn.android.venue

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.launch

/** Fotos completas con paginación finita; el zoom no cambia la ficha subyacente. */
@Composable
internal fun VenuePhotoPreview(urls: List<String>, venueName: String, initialIndex: Int, onClose: () -> Unit) {
    val pager = rememberPagerState(initialPage = initialIndex, pageCount = { urls.size })
    val scope = rememberCoroutineScope()
    var zoomed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${pager.currentPage + 1} de ${urls.size}", color = Color.White)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Cerrar", color = Color.White) }
            }
            HorizontalPager(
                state = pager, userScrollEnabled = !zoomed,
                modifier = Modifier.weight(1f).fillMaxWidth(), key = { urls[it] + it },
            ) { page ->
                key(pager.currentPage, page) {
                    ZoomableVenuePhoto(urls[page], "Foto ${page + 1} de ${urls.size} de $venueName") {
                        if (page == pager.currentPage) zoomed = it
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = pager.currentPage > 0, onClick = {
                    zoomed = false
                    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                }) { Text("Anterior", color = if (pager.currentPage > 0) Color.White else Color.Gray) }
                TextButton(enabled = pager.currentPage < urls.lastIndex, onClick = {
                    zoomed = false
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }) { Text("Siguiente", color = if (pager.currentPage < urls.lastIndex) Color.White else Color.Gray) }
            }
        }
    }
}

@Composable
private fun ZoomableVenuePhoto(url: String, description: String, onZoomed: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var retry by remember { mutableIntStateOf(0) }
    fun setZoom(value: Float, pan: Offset = Offset.Zero) {
        scale = value.coerceIn(1f, 3f)
        val maxX = size.width * (scale - 1) / 2
        val maxY = size.height * (scale - 1) / 2
        offset = Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
        onZoomed(scale > 1f)
    }
    val transform = rememberTransformableState { _: Offset, zoom: Float, pan: Offset, _: Float -> setZoom(scale * zoom, pan) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { size = it }
            .transformable(transform, canPan = { scale > 1f })
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { setZoom(if (scale > 1f) 1f else 3f) }) },
            contentAlignment = Alignment.Center) {
            key(retry) {
                SubcomposeAsyncImage(
                    model = url, contentDescription = description, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                    },
                    loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
                    error = { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("No pudimos cargar la foto", color = Color.White)
                        TextButton(onClick = { retry++ }) { Text("Reintentar", color = Color.White) }
                    } },
                )
            }
        }
        TextButton(onClick = { setZoom(if (scale > 1f) 1f else 3f) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (scale > 1f) "Restablecer zoom" else "Ampliar", color = Color.White)
        }
    }
}
