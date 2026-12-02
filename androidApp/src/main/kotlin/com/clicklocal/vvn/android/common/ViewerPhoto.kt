package com.clicklocal.vvn.android.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateZoomBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Shares zoom and vertical dismissal between gallery photos and stories. */
@Composable
internal fun ViewerPhoto(
    url: String,
    description: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onTap: ((advance: Boolean) -> Unit)? = null,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    onLoad: () -> Unit = {},
    onZoom: (Boolean) -> Unit = {},
    onInteraction: (Boolean) -> Unit = {},
    onDrag: (Float) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var pressed by remember { mutableStateOf(false) }
    var multiplePointers by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val currentClose by rememberUpdatedState(onClose)
    val currentTap by rememberUpdatedState(onTap)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentZoom by rememberUpdatedState(onZoom)
    val currentInteraction by rememberUpdatedState(onInteraction)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun setZoom(value: Float, origin: Offset, pan: Offset = Offset.Zero) {
        val newScale = value.coerceIn(1f, 3f)
        val relativeOrigin = origin - Offset(size.width / 2f, size.height / 2f)
        val ratio = newScale / scale
        val translated = (offset - relativeOrigin) * ratio + relativeOrigin + pan
        val maxX = size.width * (newScale - 1f) / 2f
        val maxY = size.height * (newScale - 1f) / 2f
        val wasZoomed = scale > 1f
        scale = newScale
        offset = Offset(translated.x.coerceIn(-maxX, maxX), translated.y.coerceIn(-maxY, maxY))
        if (wasZoomed != (scale > 1f)) currentZoom(scale > 1f)
    }

    val transform = rememberTransformableState { centroid: Offset, zoom: Float, pan: Offset, _: Float ->
        val origin = if (centroid == Offset.Unspecified) Offset(size.width / 2f, size.height / 2f) else centroid
        setZoom(scale * zoom, origin, pan)
    }
    fun toggleZoom(origin: Offset) {
        scope.launch {
            val target = if (scale > 1f) 1f else 3f
            transform.animateZoomBy(target / scale, centroid = origin)
            setZoom(target, origin)
        }
    }

    LaunchedEffect(pressed, scale > 1f) { currentInteraction(pressed || scale > 1f) }
    LaunchedEffect(active) {
        if (!active) setZoom(1f, Offset.Zero)
    }

    Box(
        modifier.clipToBounds().onSizeChanged { size = it }
            .semantics(mergeDescendants = true) {
                customActions = accessibilityActions + CustomAccessibilityAction("Ampliar o restablecer foto") {
                    toggleZoom(Offset(size.width / 2f, size.height / 2f))
                    true
                }
            }
            .pointerInput(active) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pressed = true
                    multiplePointers = false
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1) multiplePointers = true
                        } while (event.changes.any { it.pressed })
                    } finally {
                        pressed = false
                    }
                }
            }
            .pointerInput(active) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var distance = 0f
                    val start = awaitTouchSlopOrCancellation(down.id) { change, over ->
                        if (!multiplePointers && scale == 1f && over.y > abs(over.x)) {
                            distance = over.y
                            change.consume()
                        }
                    } ?: return@awaitEachGesture
                    currentDrag(distance)
                    val completed = drag(start.id) { change ->
                        if (multiplePointers || scale > 1f) {
                            distance = 0f
                        } else {
                            distance = (distance + change.positionChange().y).coerceAtLeast(0f)
                            change.consume()
                        }
                        currentDrag(distance)
                    }
                    if (completed && !multiplePointers && distance > 100.dp.toPx()) currentClose()
                    else currentDrag(0f)
                }
            }
            .transformable(transform, canPan = { active && scale > 1f })
            .pointerInput(active) {
                if (!active) return@pointerInput
                detectTapGestures(
                    onDoubleTap = ::toggleZoom,
                    onLongPress = if (currentTap != null) ({ }) else null,
                    onTap = { if (scale == 1f) currentTap?.invoke(it.x >= size.width / 2f) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        key(retry) {
            val request = remember(context, url) { ImageRequest.Builder(context).data(url).crossfade(true).build() }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
                onSuccess = { onLoad() },
                loading = { Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
                error = {
                    Column(
                        Modifier.fillMaxSize().clickable(onClickLabel = "Reintentar") { retry++ },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("No pudimos cargar la foto", color = Color.White)
                        Text("Toca para reintentar", color = Color.LightGray)
                    }
                },
            )
        }
    }
}

/** Tracks the drag and springs back if the gesture is canceled. */
@Composable
internal fun viewerDragOffset(distance: Float): Float {
    val reset by animateFloatAsState(distance, if (distance > 0f) snap() else spring(), label = "Cierre de foto")
    return if (distance > 0f) distance else reset
}
