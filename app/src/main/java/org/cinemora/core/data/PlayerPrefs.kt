package org.cinemora.core.data
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Remembers playback speed, audio track and subtitle track for each video file (by source id). */
@Singleton
class PlayerPrefs @Inject constructor(@ApplicationContext ctx: Context) {
    private val sp = ctx.getSharedPreferences("player_prefs", Context.MODE_PRIVATE)

    fun speed(id: Long): Float = sp.getFloat("speed.$id", 1f)
    fun audio(id: Long): String? = sp.getString("audio.$id", null)
    fun text(id: Long): String? = sp.getString("text.$id", null)

    fun setSpeed(id: Long, v: Float) {
        val e = sp.edit()
        if (v == 1f) e.remove("speed.$id") else e.putFloat("speed.$id", v)
        e.apply()
    }
    fun setAudio(id: Long, v: String) { sp.edit().putString("audio.$id", v).apply() }
    fun setText(id: Long, v: String) { sp.edit().putString("text.$id", v).apply() }

    fun clear(id: Long) { sp.edit().remove("speed.$id").remove("audio.$id").remove("text.$id").apply() }

    /** Forgets every entry whose video no longer exists. */
    fun prune(validIds: Set<Long>) {
        val e = sp.edit()
        sp.all.keys.forEach { k ->
            val id = k.substringAfterLast('.').toLongOrNull()
            if (id != null && id !in validIds) e.remove(k)
        }
        e.apply()
    }
}
