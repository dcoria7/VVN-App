package com.clicklocal.vvn.android.today

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.SubcomposeAsyncImage
import com.clicklocal.vvn.android.common.ViewerPhoto
import com.clicklocal.vvn.android.common.viewerDragOffset
import com.clicklocal.vvn.presentation.StoryPlayback
import com.clicklocal.vvn.presentation.TodayStory
import kotlinx.coroutines.delay

internal data class TodayStorySelection(val stories: List<TodayStory>, val initialIndex: Int)

@Composable
internal fun TodayStoriesRow(stories: List<TodayStory>, seen: Set<String>, onSelect: (TodayStory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(stories, key = { it.id }) { story ->
                val viewed = story.id in seen
                val ring = if (viewed) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                TextButton(onClick = { onSelect(story) }, modifier = Modifier.width(96.dp)
                    .semantics {
                        contentDescription = "Ver historia de ${story.venueName}"
                        stateDescription = if (viewed) "Vista" else "Sin ver"
                    },
                    shape = RectangleShape, contentPadding = PaddingValues(0.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubcomposeAsyncImage(model = story.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(80.dp).border(2.dp, ring, CircleShape).padding(5.dp).clip(CircleShape),
                            loading = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
                            error = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) })
                        Text(story.venueName, style = MaterialTheme.typography.labelMedium, minLines = 2, maxLines = 2,
                            textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodayStoryViewer(
    selection: TodayStorySelection,
    onClose: () -> Unit,
    onViewed: (TodayStory) -> Unit,
    onOpenVenue: (String) -> Unit,
) {
    var index by remember(selection) { mutableIntStateOf(selection.initialIndex) }
    val story = selection.stories[index]
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var ready by remember(story.id) { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var interacting by remember(story.id) { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val offset = viewerDragOffset(dragY)
    val owner = LocalLifecycleOwner.current
    var active by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            active = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    fun next() {
        if (index == selection.stories.lastIndex) {
            onClose()
        } else {
            dragY = 0f
            index++
        }
    }
    fun previous() {
        if (index > 0) {
            dragY = 0f
            index--
        }
    }
    LaunchedEffect(story.id, ready, paused, interacting, active) {
        if (!active) return@LaunchedEffect
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(50)
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - last).coerceIn(0, 250)
            last = now
            if (System.currentTimeMillis() >= story.expiresAtMillis) { next(); break }
            if (ready && !paused && !interacting) {
                progress = (progress + elapsed / (StoryPlayback.durationSeconds * 1000).toFloat()).coerceAtMost(1f)
                if (progress >= 1f) { next(); break }
            }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Column(
                Modifier.fillMaxSize().graphicsLayer { translationY = offset }
                    .statusBarsPadding().navigationBarsPadding().padding(top = 8.dp)
            ) {
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    selection.stories.forEachIndexed { position, _ ->
                        LinearProgressIndicator(
                            progress = { if (position < index) 1f else if (position == index) progress else 0f },
                            modifier = Modifier.weight(1f).height(3.dp),
                            color = Color.White, trackColor = Color.DarkGray,
                        )
                    }
                }
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(story.venueName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        color = Color.White, maxLines = 2)
                    IconButton(onClick = { paused = !paused }) {
                        Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = if (paused) "Reanudar historia" else "Pausar historia", tint = Color.White)
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cerrar historia", tint = Color.White)
                    }
                }
                key(story.id) {
                    ViewerPhoto(
                        url = story.imageUrl,
                        description = "Foto de la historia de ${story.venueName}",
                        onClose = onClose,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        accessibilityActions = buildList {
                            if (index > 0) add(CustomAccessibilityAction("Historia anterior") { previous(); true })
                            add(CustomAccessibilityAction("Siguiente historia") { next(); true })
                        },
                        onTap = { advance -> if (advance) next() else previous() },
                        onLoad = {
                            if (!ready && selection.stories[index].id == story.id && System.currentTimeMillis() < story.expiresAtMillis) {
                                ready = true
                                onViewed(story)
                            }
                        },
                        onInteraction = { interacting = it },
                        onDrag = { dragY = it },
                    )
                }
                Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    story.text?.let { Text(it, Modifier.fillMaxWidth(), color = Color.White, maxLines = 4,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) }
                    Button(
                        onClick = { onOpenVenue(story.venueId) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
                    ) { Text("Ver negocio") }
                }
            }
        }
    }
}
