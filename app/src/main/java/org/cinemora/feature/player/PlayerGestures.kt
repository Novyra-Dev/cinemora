package org.cinemora.feature.player
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.media3.common.Player
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Touch gestures on the video: swipe up/down on the left side = brightness, on the right side = volume,
 * swipe left/right = seek, double-tap left/right = -10 s / +10 s, double-tap middle = play/pause, single tap = controls.
 * Buttons of the player controller still get their own touches first.
 */
class PlayerGestures(
    private val activity: Activity?,
    private val player: Player,
    private val view: View,
    private val onHud: (String?) -> Unit,
    private val onTap: () -> Unit
) {
    private enum class Mode { NONE, SEEK, BRIGHTNESS, VOLUME, IGNORE }
    private var mode = Mode.NONE
    private var seekStart = 0L
    private var seekTarget = 0L
    private var level = 0f
    private val density = view.resources.displayMetrics.density
    private val audio = view.context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val detector = GestureDetector(view.context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { onTap(); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean {
            val third = view.width / 3f
            when {
                e.x < third -> jump(-10_000)
                e.x > 2 * third -> jump(10_000)
                else -> if (player.isPlaying) player.pause() else player.play()
            }
            return true
        }
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (e1 == null) return false
            if (mode == Mode.NONE) start(e1, e2)
            when (mode) {
                Mode.SEEK -> {
                    val dur = player.duration
                    val max = if (dur > 0) dur else Long.MAX_VALUE
                    seekTarget = (seekTarget + (-distanceX / view.width * 90_000).toLong()).coerceIn(0L, max)
                    val delta = (seekTarget - seekStart) / 1000
                    onHud(clock(seekTarget) + String.format(Locale.ROOT, "  (%+d s)", delta))
                }
                Mode.BRIGHTNESS -> {
                    level = (level + distanceY / view.height * 1.2f).coerceIn(0.02f, 1f)
                    activity?.window?.let { w -> val lp = w.attributes; lp.screenBrightness = level; w.attributes = lp }
                    onHud("Brightness ${(level * 100).roundToInt()}%")
                }
                Mode.VOLUME -> {
                    val a = audio
                    if (a != null) {
                        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        level = (level + distanceY / view.height * 1.2f).coerceIn(0f, 1f)
                        a.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0)
                        onHud("Volume ${(level * 100).roundToInt()}%")
                    }
                }
                else -> {}
            }
            return true
        }
    }).apply { setIsLongpressEnabled(false) }

    private fun start(e1: MotionEvent, e2: MotionEvent) {
        val edge = 24 * density
        mode = when {
            e1.x < edge || e1.x > view.width - edge || e1.y < edge || e1.y > view.height - edge -> Mode.IGNORE
            abs(e2.x - e1.x) > abs(e2.y - e1.y) -> { seekStart = player.currentPosition; seekTarget = seekStart; Mode.SEEK }
            e1.x < view.width / 2f -> { level = currentBrightness(); Mode.BRIGHTNESS }
            else -> {
                val a = audio
                level = if (a != null) a.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / a.getStreamMaxVolume(AudioManager.STREAM_MUSIC) else 0f
                Mode.VOLUME
            }
        }
    }

    private fun jump(ms: Long) {
        val dur = player.duration
        val max = if (dur > 0) dur else Long.MAX_VALUE
        player.seekTo((player.currentPosition + ms).coerceIn(0L, max))
    }

    private fun currentBrightness(): Float {
        val a = activity ?: return 0.5f
        val b = a.window.attributes.screenBrightness
        if (b >= 0f) return b
        return try { Settings.System.getInt(a.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f } catch (e: Exception) { 0.5f }
    }

    private fun clock(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60)
        else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
    }

    /** Gives the screen brightness back to the system setting. */
    fun resetBrightness() {
        activity?.window?.let { w -> val lp = w.attributes; lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; w.attributes = lp }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attach() {
        view.setOnTouchListener { _, ev ->
            detector.onTouchEvent(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                if (mode == Mode.SEEK && ev.actionMasked == MotionEvent.ACTION_UP) player.seekTo(seekTarget)
                mode = Mode.NONE
                onHud(null)
            }
            true
        }
    }
}
