package org.cinemora.feature.player
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import org.cinemora.core.data.LibraryRepository
import org.cinemora.core.data.PlayerPrefs
import org.cinemora.core.database.MediaSourceEntity
import java.io.File
import javax.inject.Inject

/** What the player remembers for one video: speed, audio track, subtitle track, and how to save changes. */
class PlayerMemory(
    val speed: Float, val audio: String?, val text: String?,
    val saveSpeed: (Float) -> Unit, val saveAudio: (String) -> Unit, val saveText: (String) -> Unit
)

@HiltViewModel
class PlayerViewModel @Inject constructor(handle: SavedStateHandle, private val repo: LibraryRepository, private val prefs: PlayerPrefs) : ViewModel() {
    private val id: Long = handle["id"] ?: 0L
    var source by mutableStateOf<MediaSourceEntity?>(null)
    var startMs by mutableLongStateOf(0L)
    var next by mutableStateOf<Long?>(null)
    var subtitle by mutableStateOf<File?>(null)
    var subtitleKey by mutableIntStateOf(0)
    var subtitleDelayMs by mutableLongStateOf(0L)
    var message by mutableStateOf<String?>(null)
    var memory by mutableStateOf<PlayerMemory?>(null)

    init {
        viewModelScope.launch {
            val s = repo.source(id) ?: return@launch
            val p = repo.progress(s.ownerType, s.ownerId)
            val watched = repo.isWatched(s.ownerType, s.ownerId)
            startMs = if (!watched && p != null && p.durationMs > 0 && p.positionMs < p.durationMs * 0.95) p.positionMs else 0L
            next = repo.nextSourceId(s.id)
            subtitleDelayMs = repo.subtitleDelayMs(s.id)
            subtitle = repo.playableSubtitle(s.id)
            memory = PlayerMemory(prefs.speed(s.id), prefs.audio(s.id), prefs.text(s.id),
                { prefs.setSpeed(s.id, it) }, { prefs.setAudio(s.id, it) }, { prefs.setText(s.id, it) })
            source = s
        }
    }

    fun save(pos: Long, dur: Long) {
        val s = source ?: return
        if (dur <= 0 || pos < 0) return
        viewModelScope.launch { repo.saveProgress(s.ownerType, s.ownerId, pos, dur) }
    }

    fun setSubtitle(uri: Uri) {
        val s = source ?: return
        viewModelScope.launch {
            try {
                subtitle = repo.importSubtitle(uri, s.id)
                subtitleDelayMs = 0L  // a new file starts with no delay
                subtitleKey++
            } catch (e: Exception) {
                message = "Could not load the subtitle file"
            }
        }
    }

    fun clearSubtitle() {
        val s = source ?: return
        viewModelScope.launch {
            repo.removeSubtitle(s.id)
            subtitle = null
            subtitleDelayMs = 0L
            subtitleKey++
        }
    }

    /** Saves the delay (positive = subtitles appear later) and reloads the subtitle in the player. */
    fun applyDelay(ms: Long) {
        val s = source ?: return
        viewModelScope.launch {
            try {
                subtitle = repo.setSubtitleDelay(s.id, ms)
                subtitleDelayMs = ms
                subtitleKey++
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = "Could not change the subtitle delay" }
        }
    }
}
