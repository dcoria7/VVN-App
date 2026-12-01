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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.SubcomposeAsyncImage
import com.clicklocal.vvn.presentation.StoryPlayback
import com.clicklocal.vvn.presentation.TodayStory
import kotlinx.coroutines.delay

internal data class TodayStorySelection(val stories: List<TodayStory>, val initialIndex: Int)

@Composable
internal fun TodayStoriesRow(stories: List<TodayStory>, onSelect: (TodayStory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(stories, key = { it.id }) { story ->
                TextButton(onClick = { onSelect(story) }, modifier = Modifier.width(96.dp)
                    .semantics { contentDescription = "Ver historia de ${story.venueName}" },
                    shape = RectangleShape, contentPadding = PaddingValues(0.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubcomposeAsyncImage(model = story.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(80.dp).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(5.dp).clip(CircleShape),
                            loading = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) },
                            error = { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) })
                        Text(story.venueName, style = MaterialTheme.typography.labelMedium, maxLines = 2,
                            textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodayStoryViewer(selection: TodayStorySelection, onClose: () -> Unit, onOpenVenue: (String) -> Unit) {
    var index by remember(selection) { mutableIntStateOf(selection.initialIndex) }
    val story = selection.stories[index]
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var ready by remember(story.id) { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var attempt by remember(story.id) { mutableIntStateOf(0) }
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
        if (index + 1 < selection.stories.size) index++ else onClose()
    }
    LaunchedEffect(story.id, ready, paused, active) {
        if (!active) return@LaunchedEffect
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(50)
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - last).coerceIn(0, 250)
            last = now
            if (System.currentTimeMillis() >= story.expiresAtMillis) { next(); break }
            if (ready && !paused) {
                progress = (progress + elapsed / (StoryPlayback.durationSeconds * 1000).toFloat()).coerceAtMost(1f)
                if (progress >= 1f) { next(); break }
            }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                selection.stories.forEachIndexed { position, _ ->
                    LinearProgressIndicator(progress = { if (position < index) 1f else if (position == index) progress else 0f },
                        modifier = Modifier.weight(1f), color = Color.White, trackColor = Color.DarkGray)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(story.venueName, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 2)
                    Text("Historia ${index + 1} de ${selection.stories.size}", color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = { paused = !paused }) {
                    Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = if (paused) "Reanudar historia" else "Pausar historia", tint = Color.White)
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Cerrar historia", tint = Color.White) }
            }
            key(story.id, attempt) {
                SubcomposeAsyncImage(model = story.imageUrl, contentDescription = "Foto de la historia de ${story.venueName}",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().weight(1f), onSuccess = { ready = true }, onError = { ready = false },
                    loading = { Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.12f))) },
                    error = {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("No pudimos cargar la foto", color = Color.White)
                            TextButton(onClick = { attempt++ }) { Text("Reintentar", color = Color.White) }
                        }
                    })
            }
            story.text?.let { Text(it, color = Color.White, maxLines = 4, style = MaterialTheme.typography.bodyMedium) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (index > 0) index-- }, enabled = index > 0) { Text("Anterior", color = if (index > 0) Color.White else Color.Gray) }
                OutlinedButton(onClick = { onOpenVenue(story.venueId) }) { Text("Ver negocio", color = Color.White) }
                TextButton(onClick = { next() }) { Text(if (index + 1 == selection.stories.size) "Finalizar" else "Siguiente", color = Color.White) }
            }
        }
    }
}
