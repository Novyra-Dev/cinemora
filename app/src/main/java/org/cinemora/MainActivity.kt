package org.cinemora
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import org.cinemora.core.designsystem.SplashOverlay
import org.cinemora.core.designsystem.CinemoraTheme
import org.cinemora.core.navigation.CinemoraNavHost
import org.cinemora.feature.player.PipState
import org.cinemora.feature.player.enterPip
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CinemoraTheme {
                var splash by rememberSaveable { mutableStateOf(true) }
                Box {
                    CinemoraNavHost()
                    if (splash) SplashOverlay { splash = false }
                }
            }
        }
    }

    // Pressing Home while a video is playing shrinks it into a small floating window.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipState.canEnter) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipState.inPip = isInPictureInPictureMode
    }
}
