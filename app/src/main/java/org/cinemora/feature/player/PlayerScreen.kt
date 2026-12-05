package org.cinemora.feature.player
import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import org.cinemora.core.data.SubtitleShift
import org.cinemora.core.data.TrackPref
import java.io.File
import java.util.Locale

@Composable
fun PlayerScreen(onBack: () -> Unit, onNext: (Long) -> Unit, vm: PlayerViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    LaunchedEffect(vm.message) {
        vm.message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message = null }
    }
    val s = vm.source
    val mem = vm.memory
    if (s == null || mem == null) Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) { CircularProgressIndicator() }
    else PlayerContent(
        uri = s.uri, sub = vm.subtitle, subKey = vm.subtitleKey, startMs = vm.startMs, save = vm::save,
        onEnded = { vm.next?.let(onNext) }, onSubtitle = vm::setSubtitle, onClearSubtitle = vm::clearSubtitle,
        delayMs = vm.subtitleDelayMs, onDelay = vm::applyDelay, mem = mem
    )
}

@OptIn(UnstableApi::class)
private fun buildItem(uri: String, sub: File?): MediaItem {
    val b = MediaItem.Builder().setUri(Uri.parse(uri))
    if (sub != null) {
        val mime = when (sub.extension.lowercase()) {
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml" -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val cfg = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(sub))
            .setMimeType(mime)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        b.setSubtitleConfigurations(listOf(cfg))
    }
    return b.build()
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerContent(
    uri: String, sub: File?, subKey: Int, startMs: Long, save: (Long, Long) -> Unit, onEnded: () -> Unit,
    onSubtitle: (Uri) -> Unit, onClearSubtitle: () -> Unit, delayMs: Long, onDelay: (Long) -> Unit, mem: PlayerMemory
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val ended by rememberUpdatedState(onEnded)
    // Turns the "keep screen on" flag of the window on or off, so the phone does not go to sleep during a video.
    val keepAwake: (Boolean) -> Unit = { on ->
        val w = activity?.window
        if (on) w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    val player = remember(uri) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(buildItem(uri, sub), startMs)
            setPlaybackSpeed(mem.speed)
            prepare(); playWhenReady = true
        }
    }
    // When the subtitle file is added, changed or removed, reload the video at the same position.
    var applied by remember(uri) { mutableIntStateOf(subKey) }
    LaunchedEffect(subKey) {
        if (subKey != applied) {
            val pos = player.currentPosition
            player.setMediaItem(buildItem(uri, sub), pos)
            player.prepare()
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
            applied = subKey
        }
    }
    // Save position every 5 s while playing, and once when leaving.
    LaunchedEffect(player) { while (true) { delay(5000); if (player.isPlaying) save(player.currentPosition, player.duration) } }
    DisposableEffect(player) { onDispose { save(player.currentPosition, player.duration); player.release() } }
    // At the end of an episode, mark it finished and jump to the next one (if any).
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) { save(player.duration, player.duration); ended() }
            }
        }
        player.addListener(l); onDispose { player.removeListener(l) }
    }
    // Remember speed, audio track and subtitle track for this video, and bring them back next time.
    DisposableEffect(player) {
        var restoredAudio = false
        var restoredText = false
        val l = object : Player.Listener {
            override fun onPlaybackParametersChanged(p: PlaybackParameters) { mem.saveSpeed(p.speed) }
            override fun onTracksChanged(tracks: Tracks) {
                val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                val text = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                var changed = false
                if (!restoredAudio && audio.isNotEmpty()) {
                    restoredAudio = true
                    val saved = mem.audio
                    val i = if (saved != null) TrackPref.match(saved, audio.map { it.getTrackFormat(0).language }) else null
                    if (i != null && !audio[i].isSelected) {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setOverrideForType(TrackSelectionOverride(audio[i].mediaTrackGroup, 0)).build()
                        changed = true
                    }
                }
                if (!restoredText && text.isNotEmpty()) {
                    restoredText = true
                    val saved = mem.text
                    if (saved == TrackPref.OFF) {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                        changed = true
                    } else if (saved != null) {
                        val i = TrackPref.match(saved, text.map { it.getTrackFormat(0).language })
                        if (i != null && !text[i].isSelected) {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(text[i].mediaTrackGroup, 0)).build()
                            changed = true
                        }
                    }
                }
                if (changed) return  // the new selection arrives in the next callback
                val a = audio.indexOfFirst { it.isSelected }
                if (a >= 0) mem.saveAudio(TrackPref.encode(audio[a].getTrackFormat(0).language, a))
                if (text.isNotEmpty()) {
                    val t = text.indexOfFirst { it.isSelected }
                    mem.saveText(if (t >= 0) TrackPref.encode(text[t].getTrackFormat(0).language, t) else TrackPref.OFF)
                }
            }
            override fun onVideoSizeChanged(v: VideoSize) {
                if (v.width > 0 && v.height > 0) { PipState.videoWidth = v.width; PipState.videoHeight = v.height }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { PipState.canEnter = isPlaying }
            // Keep the screen on while the video is meant to be playing (also while it is buffering).
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { keepAwake(playWhenReady) }
            override fun onPlaybackStateChanged(state: Int) {
                keepAwake(player.playWhenReady && state != Player.STATE_ENDED && state != Player.STATE_IDLE)
            }
        }
        player.addListener(l)
        keepAwake(player.playWhenReady)
        onDispose { player.removeListener(l); keepAwake(false); PipState.canEnter = false; PipState.inPip = false }
    }
    // Pause when the app goes to the background (but not while it is shown in the small PiP window).
    val lifecycle = (ctx as? LifecycleOwner)?.lifecycle
    DisposableEffect(lifecycle, player) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) { player.pause(); save(player.currentPosition, player.duration) }
        }
        lifecycle?.addObserver(obs)
        onDispose { lifecycle?.removeObserver(obs) }
    }
    // Rotation: 0 = follow the phone, 1 = landscape, 2 = locked as it is now.
    var rotation by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED } }
    var hud by remember { mutableStateOf<String?>(null) }
    val gestures = remember(player) { arrayOfNulls<PlayerGestures>(1) }
    DisposableEffect(player) { onDispose { gestures[0]?.resetBrightness() } }

    // Fullscreen (immersive) while the player is open.
    DisposableEffect(Unit) {
        val w = (ctx as? Activity)?.window
        val c = w?.let { WindowCompat.getInsetsController(it, it.decorView) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { c?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    var controls by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var draft by remember { mutableLongStateOf(delayMs) }
    val subPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked -> picked?.let(onSubtitle) }

    Box(Modifier.fillMaxSize()) {
        // Controller's settings menu provides speed, audio track and subtitle track selection.
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    this.player = player
                    setShowSubtitleButton(true)
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v -> controls = v == View.VISIBLE })
                    val g = PlayerGestures(activity, player, this, onHud = { t -> hud = t }, onTap = {
                        if (isControllerFullyVisible) hideController() else showController()
                    })
                    g.attach()
                    gestures[0] = g
                }
            },
            update = { it.useController = !PipState.inPip },
            modifier = Modifier.fillMaxSize()
        )
        hud?.let {
            Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (controls && !PipState.inPip) Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            IconButton({ activity?.enterPip() }) { Icon(Icons.Filled.PictureInPictureAlt, "Picture in picture", tint = Color.White) }
            IconButton({
                rotation = (rotation + 1) % 3
                activity?.requestedOrientation = when (rotation) {
                    1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    2 -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
                    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                Toast.makeText(ctx, when (rotation) { 1 -> "Landscape"; 2 -> "Rotation locked"; else -> "Rotation follows the phone" }, Toast.LENGTH_SHORT).show()
            }) { Icon(Icons.Filled.ScreenLockRotation, "Rotation", tint = Color.White) }
            IconButton({ draft = delayMs; menu = true }) { Icon(Icons.Filled.Subtitles, "Subtitles", tint = Color.White) }
        }
    }
    if (menu) AlertDialog(
        onDismissRequest = { menu = false },
        title = { Text("Subtitles") },
        text = {
            Column {
                Text(if (sub != null) "A subtitle file is loaded for this video."
                else "Add an .srt, .vtt or .ass file. Arabic files in old encodings are converted automatically.")
                if (sub != null && sub.extension.lowercase() in SubtitleShift.SUPPORTED) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Delay: " + String.format(Locale.ROOT, "%+.1f s", draft / 1000.0), Modifier.weight(1f))
                        TextButton({ draft = 0L }, enabled = draft != 0L) { Text("Reset") }
                    }
                    Row {
                        TextButton({ draft -= 1000 }) { Text("-1s") }
                        TextButton({ draft -= 100 }) { Text("-0.1s") }
                        TextButton({ draft += 100 }) { Text("+0.1s") }
                        TextButton({ draft += 1000 }) { Text("+1s") }
                    }
                    Text("Plus makes the subtitles appear later, minus earlier. Tap Apply to reload.", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = { TextButton({ menu = false; subPicker.launch(arrayOf("*/*")) }) { Text(if (sub != null) "Change file" else "Add file") } },
        dismissButton = {
            Row {
                if (sub != null && draft != delayMs) TextButton({ onDelay(draft); menu = false }) { Text("Apply") }
                if (sub != null) TextButton({ onClearSubtitle(); menu = false }) { Text("Remove") }
                TextButton({ menu = false }) { Text("Cancel") }
            }
        }
    )
}
