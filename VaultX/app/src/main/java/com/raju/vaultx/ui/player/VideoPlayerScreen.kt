package com.raju.vaultx.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.raju.vaultx.VaultXApp
import com.raju.vaultx.data.fs.FileItem
import com.raju.vaultx.service.media.VaultDataSource
import com.raju.vaultx.ui.vault.EnforceFlagSecureEffect
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    playlist: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit
) {
    if (playlist.isEmpty()) {
        onBack()
        return
    }
    val context = LocalContext.current
    val activity = context as? Activity
    val app = context.applicationContext as VaultXApp
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var currentIndex by remember { mutableIntStateOf(initialIndex.coerceIn(0, playlist.lastIndex)) }
    val currentItem = playlist[currentIndex]

    if (currentItem.vaultId != null) {
        EnforceFlagSecureEffect()
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var rotationLocked by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    val exoPlayer = remember {
        val dsFactory = VaultDataSource.HybridFactory(context, app.vaultCrypto)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
    }

    // Pause video when app goes to background (background playback is strictly for Audio Player!)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        exoPlayer.pause()
    }

    LaunchedEffect(currentIndex) {
        val item = playlist[currentIndex]
        val uri = if (item.vaultBlobPath != null) {
            VaultDataSource.buildVaultUri(item.vaultBlobPath, item.isVaultEncrypted)
        } else {
            Uri.fromFile(File(item.path))
        }
        runCatching {
            exoPlayer.stop()
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.playbackParameters = PlaybackParameters(speed)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }.onFailure {
            Toast.makeText(context, "Unable to open video: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(error: PlaybackException) {
                isPlaying = false
                Toast.makeText(context, "Codec/playback error: ${error.errorCodeName}", Toast.LENGTH_SHORT).show()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            isPlaying = exoPlayer.isPlaying
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isScrubbing) {
        if (controlsVisible && isPlaying && !isScrubbing) {
            delay(3800L)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(850L)
            gestureHudText = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewSize = it }
    ) {
        // Video Surface
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    this.resizeMode = resizeMode
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { pv -> pv.resizeMode = resizeMode }
        )

        // Clean Non-Conflicting Gesture Layer (covers middle area, leaves bottom seek bar completely clear!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 64.dp, bottom = 128.dp)
                .pointerInput(currentIndex) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { pos ->
                            val w = viewSize.width.coerceAtLeast(1)
                            when {
                                pos.x < w * 0.36f -> {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                    gestureHudText = "« 10s"
                                }
                                pos.x > w * 0.64f -> {
                                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                                    exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(if (dur > 0L) dur else Long.MAX_VALUE))
                                    gestureHudText = "10s »"
                                }
                                else -> {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                            }
                        }
                    )
                }
                // Horizontal swipe -> Next / Previous video cleanly like normal gallery!
                .pointerInput(currentIndex, playlist.size) {
                    var totalDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDx = 0f },
                        onDragEnd = {
                            if (totalDx < -120f && currentIndex < playlist.lastIndex) {
                                currentIndex++
                                gestureHudText = "Next Video (${currentIndex + 1}/${playlist.size})"
                            } else if (totalDx > 120f && currentIndex > 0) {
                                currentIndex--
                                gestureHudText = "Previous Video (${currentIndex + 1}/${playlist.size})"
                            }
                            totalDx = 0f
                        },
                        onDragCancel = { totalDx = 0f },
                        onHorizontalDrag = { _, dragAmount -> totalDx += dragAmount }
                    )
                }
                // Vertical drag -> Left side Brightness, Right side Volume
                .pointerInput(currentIndex) {
                    var accumVol = 0f
                    detectVerticalDragGestures(
                        onDragStart = { accumVol = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            val w = viewSize.width.coerceAtLeast(1)
                            val h = viewSize.height.coerceAtLeast(1)
                            if (change.position.x < w / 2f) {
                                val win = activity?.window ?: return@detectVerticalDragGestures
                                val attrs = win.attributes
                                val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                                val next = (cur - dragAmount / h).coerceIn(0.05f, 1.0f)
                                attrs.screenBrightness = next
                                win.attributes = attrs
                                gestureHudText = "Brightness ${(next * 100).toInt()}%"
                            } else {
                                accumVol += dragAmount
                                if (accumVol <= -36f || accumVol >= 36f) {
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val step = if (accumVol < 0f) 1 else -1
                                    val nextVol = (curVol + step).coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                    gestureHudText = "Volume ${(nextVol * 100 / maxVol)}%"
                                    accumVol = 0f
                                }
                            }
                        }
                    )
                }
        )

        gestureHudText?.let { hud ->
            Surface(
                color = Color(0xCC0F172A),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(hud, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
        }

        if (controlsVisible) {
            // Top Gradient Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(currentItem.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${currentIndex + 1} / ${playlist.size} • Swipe left/right to switch", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                }
                TextButton(onClick = {
                    val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
                    speed = speeds[(speeds.indexOf(speed) + 1) % speeds.size]
                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                    gestureHudText = "Speed ${speed}x"
                }) {
                    Text("${speed}x", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { showTracksDialog = true }) {
                    Icon(Icons.Filled.Subtitles, contentDescription = "Tracks", tint = Color.White)
                }
                IconButton(onClick = {
                    rotationLocked = !rotationLocked
                    activity?.requestedOrientation = if (rotationLocked) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    gestureHudText = if (rotationLocked) "Landscape Locked" else "Auto Rotate"
                }) {
                    Icon(if (rotationLocked) Icons.Filled.ScreenLockRotation else Icons.Filled.ScreenRotation, contentDescription = "Rotate", tint = Color.White)
                }
            }

            // Sleek Bottom Transport Bar (Clean Slider + Proper Controls)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .align(Alignment.BottomCenter)
            ) {
                val activePos = if (isScrubbing) scrubPositionMs else positionMs
                val sliderFraction = if (durationMs > 0L) (activePos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatDuration(activePos), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Slider(
                        value = sliderFraction,
                        onValueChange = { frac ->
                            isScrubbing = true
                            scrubPositionMs = (frac * durationMs).toLong()
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(scrubPositionMs)
                            positionMs = scrubPositionMs
                            isScrubbing = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF38BDF8),
                            activeTrackColor = Color(0xFF38BDF8),
                            inactiveTrackColor = Color(0x55FFFFFF)
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                    )
                    Text(formatDuration(durationMs), color = Color(0xFFCBD5E1), fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        gestureHudText = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Aspect: Fill"
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Aspect: Zoom"
                            else -> "Aspect: Fit"
                        }
                    }) {
                        Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect", tint = Color.White)
                    }
                    IconButton(enabled = currentIndex > 0, onClick = { currentIndex-- }) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Prev", tint = if (currentIndex > 0) Color.White else Color.Gray, modifier = Modifier.size(30.dp))
                    }
                    IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38BDF8)),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color(0xFF082F49),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    IconButton(onClick = {
                        val dur = exoPlayer.duration.coerceAtLeast(0L)
                        exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(if (dur > 0L) dur else Long.MAX_VALUE))
                    }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    IconButton(enabled = currentIndex < playlist.lastIndex, onClick = { currentIndex++ }) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = if (currentIndex < playlist.lastIndex) Color.White else Color.Gray, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }

    if (showTracksDialog) {
        val groups = exoPlayer.currentTracks.groups
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            title = { Text("Audio & Subtitle Tracks", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val audioCount = groups.count { it.type == C.TRACK_TYPE_AUDIO }
                    val textCount = groups.count { it.type == C.TRACK_TYPE_TEXT }
                    Text("Audio streams: $audioCount", fontSize = 13.sp)
                    Text("Subtitle streams: $textCount", fontSize = 13.sp)
                    groups.filter { it.type == C.TRACK_TYPE_AUDIO || it.type == C.TRACK_TYPE_TEXT }.forEachIndexed { i, g ->
                        val fmt = g.getTrackFormat(0)
                        val typeLabel = if (g.type == C.TRACK_TYPE_AUDIO) "Audio" else "Subtitle"
                        Text("$typeLabel #${i + 1}: ${fmt.label ?: fmt.language ?: fmt.sampleMimeType ?: "Default"} ${if (g.isSelected) "(Active)" else ""}", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { Button(onClick = { showTracksDialog = false }) { Text("Close") } }
        )
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
