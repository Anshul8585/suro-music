package com.metrolist.android.suro.pass

import android.content.Context
import com.metrolist.shared.equalizer.Suro4DAudioState
import com.metrolist.shared.equalizer.Suro4DMode
import com.metrolist.shared.ui.player.SuroPlayerMode
import com.metrolist.shared.ui.player.SuroPlayerModeStore

data class SuroPlaylistMood(
    val stage: SuroPlayerMode,
    val audio: Suro4DMode,
) {
    fun serialize(): String = "${stage.name}|${audio.name}"

    companion object {
        fun deserialize(raw: String?): SuroPlaylistMood? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size != 2) return null
            val stage = SuroPlayerMode.entries.firstOrNull { it.name == parts[0] } ?: return null
            val audio = Suro4DMode.entries.firstOrNull { it.name == parts[1] } ?: return null
            return SuroPlaylistMood(stage = stage, audio = audio)
        }
    }
}

/**
 * Per-Playlist Mood Memory for Suro Pass.
 * Remembers a pinned (Stage + Spatial Audio) combo per playlistId and auto-applies it on open.
 */
object SuroPlaylistMoodStore {
    private const val PREFS_NAME = "suro_playlist_mood_memory"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyFor(playlistId: String): String = "mood_${playlistId.trim()}"

    fun getMood(
        context: Context,
        playlistId: String,
    ): SuroPlaylistMood? =
        SuroPlaylistMood.deserialize(prefs(context).getString(keyFor(playlistId), null))

    fun pinMood(
        context: Context,
        playlistId: String,
        mood: SuroPlaylistMood,
    ) {
        prefs(context).edit().putString(keyFor(playlistId), mood.serialize()).apply()
    }

    fun clearMood(
        context: Context,
        playlistId: String,
    ) {
        prefs(context).edit().remove(keyFor(playlistId)).apply()
    }

    fun applyPinnedMoodIfAny(
        context: Context,
        playlistId: String,
        hasPassAccess: Boolean,
    ): SuroPlaylistMood? {
        if (!hasPassAccess) return null
        val mood = getMood(context, playlistId) ?: return null
        SuroPlayerModeStore.setMode(mood.stage)
        Suro4DAudioState.setMode(mood.audio)
        return mood
    }
}
