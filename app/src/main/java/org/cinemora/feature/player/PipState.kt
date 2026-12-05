package org.cinemora.feature.player
import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Shared between the player screen and MainActivity (which receives the "user left the app" callback). */
object PipState {
    var canEnter by mutableStateOf(false)
    var inPip by mutableStateOf(false)
    @Volatile var videoWidth = 16
    @Volatile var videoHeight = 9
}

fun Activity.enterPip() {
    var w = PipState.videoWidth; var h = PipState.videoHeight
    val ratio = w.toDouble() / h
    if (w <= 0 || h <= 0 || ratio > 2.39 || ratio < 0.42) { w = 16; h = 9 }
    runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(w, h)).build()) }
}
