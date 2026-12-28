package com.metrolist.shared.ui.player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
object SuroAudioFormatState {
    private val _label = MutableStateFlow<String?>(null)
    val label: StateFlow<String?> = _label.asStateFlow()
    fun update(codecs: String?, mimeType: String?, bitrate: Int?, sampleRate: Int?) {
        val raw = (codecs ?: mimeType.orEmpty()).lowercase()
        val codec = when {
            raw.contains("opus") -> "OPUS"
            raw.contains("mp4a") || raw.contains("aac") -> "AAC"
            raw.contains("flac") -> "FLAC"
            raw.contains("vorbis") -> "OGG"
            else -> null
        }
        val kbps = bitrate?.takeIf { it > 0 }?.let { "${(it + 500) / 1000} kbps" }
        val khz = sampleRate?.takeIf { it > 0 }?.let { if (it % 1000 == 0) "${it / 1000} kHz" else "${it / 1000}.${(it % 1000) / 100} kHz" }
        val parts = listOfNotNull(codec, kbps, khz)
        _label.value = if (parts.isEmpty()) null else parts.joinToString(" • ")
    }
    fun clear() { _label.value = null }
}
