package org.cinemora.core.tmdb
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** User-controlled TMDB config. Off by default; the key is the user's own (never embedded in the app). */
@Singleton
class TmdbSettings @Inject constructor(@ApplicationContext ctx: Context) {
    private val prefs = ctx.getSharedPreferences("tmdb", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(prefs.getBoolean("enabled", false))
        private set
    var apiKey by mutableStateOf(prefs.getString("key", "") ?: "")
        private set
    var language by mutableStateOf(prefs.getString("lang", "en-US") ?: "en-US")
        private set
    fun updateEnabled(v: Boolean) { enabled = v; prefs.edit().putBoolean("enabled", v).apply() }
    fun updateKey(v: String) { apiKey = v.trim(); prefs.edit().putString("key", apiKey).apply() }
    fun updateLanguage(v: String) { language = v.trim().ifEmpty { "en-US" }; prefs.edit().putString("lang", language).apply() }
}
