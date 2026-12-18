package com.incitus.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import android.view.LayoutInflater
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.incitus.domain.Exercise
import com.incitus.domain.WorkoutPhase
import com.incitus.R

/**
 * Offline action video with the original WebP kept underneath as an immediate fallback.
 * The player belongs to this screen composition, is silent, and never drives workout timing.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@android.annotation.SuppressLint("InflateParams") // Compose AndroidView has no parent ViewGroup to inflate into
@Composable
fun ExerciseVideo(
    exercise: Exercise,
    phase: WorkoutPhase,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String = "${exercise.chineseName} 动作示范"
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val lifecycleOwner = LocalLifecycleOwner.current
    val exoPlayer = remember(appContext) {
        ExoPlayer.Builder(appContext).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            // This display-only player must not request focus or interrupt the two voice tracks.
            setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
        }
    }
    val availableVideos = remember(appContext) {
        runCatching { appContext.assets.list("videos")?.toSet().orEmpty() }
            .getOrDefault(emptySet())
    }
    val assetPath = exercise.videoAssetPath
    val fileName = assetPath.substringAfterLast('/')

    var foreground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var activeAsset by remember(exoPlayer) { mutableStateOf<String?>(null) }
    var firstFrameAsset by remember(exoPlayer) { mutableStateOf<String?>(null) }
    var failedAsset by remember(exoPlayer) { mutableStateOf<String?>(null) }
    val currentAssetPath by rememberUpdatedState(assetPath)
    val hasVideo = fileName in availableVideos && failedAsset != assetPath

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameAsset = currentAssetPath
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                firstFrameAsset = null
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                failedAsset = currentAssetPath
                firstFrameAsset = null
                runCatching { exoPlayer.pause() }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.stop() }
            runCatching { exoPlayer.release() }
        }
    }

    LaunchedEffect(exoPlayer, assetPath, phase, isPaused, foreground, hasVideo) {
        if (phase != WorkoutPhase.EXERCISE) {
            if (activeAsset != null) {
                runCatching {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                }
                activeAsset = null
                firstFrameAsset = null
            }
            return@LaunchedEffect
        }

        if (!hasVideo) {
            runCatching { exoPlayer.pause() }
            return@LaunchedEffect
        }

        if (activeAsset != assetPath) {
            activeAsset = assetPath
            firstFrameAsset = null
            val prepared = runCatching {
                exoPlayer.setMediaItem(MediaItem.fromUri("asset:///$assetPath"))
                exoPlayer.prepare()
            }.isSuccess
            if (!prepared) {
                failedAsset = assetPath
                activeAsset = null
                return@LaunchedEffect
            }
        }

        if (isPaused || !foreground) exoPlayer.pause() else exoPlayer.play()
    }

    Box(modifier.semantics { this.contentDescription = contentDescription }) {
        if (hasVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    (LayoutInflater.from(viewContext)
                        .inflate(R.layout.exercise_video_player, null, false) as PlayerView).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        setKeepContentOnPlayerReset(true)
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) view.player = exoPlayer
                    view.contentDescription = contentDescription
                }
            )
        }
        if (phase == WorkoutPhase.REST || !hasVideo || firstFrameAsset != assetPath) {
            ExerciseImage(
                exercise = exercise,
                modifier = Modifier.fillMaxSize(),
                contentDescription = contentDescription
            )
        }
    }
}
