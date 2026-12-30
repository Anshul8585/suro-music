package com.metrolist.shared.suro

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.theme.SuroThemePalette
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class SuroLiveAnnouncement(val id: String, val badge: String, val title: String, val body: String)
data class SuroRemoteFont(val id: String, val name: String, val url: String, val isPassOnly: Boolean = true)
data class SuroRemoteIntro(val id: String, val name: String, val htmlUrl: String, val isPassOnly: Boolean = true)

object SuroLiveConfig {
    private const val LIVE_URL = "https://firestore.googleapis.com/v1/projects/suro-music-e098a/databases/(default)/documents/suro_config/live"

    private val _remoteThemes = MutableStateFlow<List<SuroThemePalette>>(emptyList())
    val remoteThemes = _remoteThemes.asStateFlow()

    private val _remoteFonts = MutableStateFlow<List<SuroRemoteFont>>(emptyList())
    val remoteFonts = _remoteFonts.asStateFlow()

    private val _remoteIntros = MutableStateFlow<List<SuroRemoteIntro>>(emptyList())
    val remoteIntros = _remoteIntros.asStateFlow()

    private val _hiddenThemeIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenThemeIds = _hiddenThemeIds.asStateFlow()

    private val _hiddenFontIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenFontIds = _hiddenFontIds.asStateFlow()

    private val _hiddenIconIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenIconIds = _hiddenIconIds.asStateFlow()

    private val _materialYouAllowed = MutableStateFlow(true)
    val materialYouAllowed = _materialYouAllowed.asStateFlow()

    private val _announcement = MutableStateFlow<SuroLiveAnnouncement?>(null)
    val announcement = _announcement.asStateFlow()

    private val _releaseNotesTitle = MutableStateFlow("")
    val releaseNotesTitle = _releaseNotesTitle.asStateFlow()

    private val _releaseNotesBody = MutableStateFlow("")
    val releaseNotesBody = _releaseNotesBody.asStateFlow()

    fun dismissAnnouncement() { _announcement.value = null }

    private fun parseHex(hex: String?, fallback: Long): Color {
        val c = hex?.trim()?.removePrefix("#") ?: return Color(fallback)
        val v = c.toLongOrNull(16) ?: return Color(fallback)
        return Color(if (c.length == 6) (0xFF000000L or v) else v)
    }

    private fun parseCsvSet(raw: String): Set<String> =
        raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    suspend fun refresh() {
        runCatching {
            val raw = withTimeout(8_000L) { HttpClient().use { it.get(LIVE_URL).bodyAsText() } }
            val f = Json.parseToJsonElement(raw).jsonObject["fields"]?.jsonObject ?: return@runCatching
            fun str(k: String) = f[k]?.jsonObject?.get("stringValue")?.jsonPrimitive?.content.orEmpty()
            fun bool(k: String, def: Boolean) = f[k]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.booleanOrNull ?: def

            val themesRaw = str("remoteThemesJson")
            if (themesRaw.isNotBlank()) {
                val parsed = Json.parseToJsonElement(themesRaw).jsonArray.mapNotNull { el ->
                    val o = el.jsonObject
                    val id = o["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val name = o["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: id
                    val bg = parseHex(o["bg"]?.jsonPrimitive?.content, 0xFF0B0E0C)
                    val surf = parseHex(o["surface"]?.jsonPrimitive?.content, 0xFF141916)
                    val raised = parseHex(o["surfaceRaised"]?.jsonPrimitive?.content, 0xFF1D2420)
                    val acc = parseHex(o["accent"]?.jsonPrimitive?.content, 0xFFC9A96E)
                    val accLt = parseHex(o["accentLight"]?.jsonPrimitive?.content, 0xFFE6D2A2)
                    SuroThemePalette(
                        id = id,
                        displayName = name,
                        tagline = o["tagline"]?.jsonPrimitive?.content ?: "Suro Live Drop",
                        isPassOnly = o["passOnly"]?.jsonPrimitive?.booleanOrNull ?: true,
                        bg = bg,
                        bgSecondary = surf,
                        surface = surf,
                        surfaceRaised = raised,
                        surfaceHighest = raised,
                        surfaceGlass = surf.copy(alpha = 0.82f),
                        accentPrimary = acc,
                        accentLight = accLt,
                        accentSecondary = accLt,
                        accentSuccess = acc,
                        textPrimary = Color(0xFFF3EFE6),
                        textSecondary = Color(0xFFA8A399),
                        onAccentPrimary = Color(0xFF14120E),
                        divider = acc.copy(alpha = 0.22f),
                    )
                }
                _remoteThemes.value = parsed
            } else {
                _remoteThemes.value = emptyList()
            }

            val fontsRaw = str("remoteFontsJson")
            _remoteFonts.value = if (fontsRaw.isNotBlank()) {
                runCatching {
                    Json.parseToJsonElement(fontsRaw).jsonArray.mapNotNull { el ->
                        val o = el.jsonObject
                        val id = o["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val name = o["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: id
                        val url = o["url"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                        SuroRemoteFont(id = id, name = name, url = url, isPassOnly = true)
                    }
                }.getOrDefault(emptyList())
            } else emptyList()

            val introsRaw = str("remoteIntrosJson")
            _remoteIntros.value = if (introsRaw.isNotBlank()) {
                runCatching {
                    Json.parseToJsonElement(introsRaw).jsonArray.mapNotNull { el ->
                        val o = el.jsonObject
                        val id = o["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val name = o["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: id
                        val url = o["htmlUrl"]?.jsonPrimitive?.content?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                        SuroRemoteIntro(id = id, name = name, htmlUrl = url, isPassOnly = true)
                    }
                }.getOrDefault(emptyList())
            } else emptyList()

            _hiddenThemeIds.value = parseCsvSet(str("hiddenThemeIdsCsv"))
            _hiddenFontIds.value = parseCsvSet(str("hiddenFontIdsCsv"))
            _hiddenIconIds.value = parseCsvSet(str("hiddenIconIdsCsv"))
            _materialYouAllowed.value = bool("materialYouAllowed", true)
            _releaseNotesTitle.value = str("releaseNotesTitle")
            _releaseNotesBody.value = str("releaseNotesBody")

            val aId = str("announcementId"); val aTitle = str("announcementTitle")
            if (aId.isNotBlank() && aTitle.isNotBlank()) {
                _announcement.value = SuroLiveAnnouncement(
                    id = aId,
                    badge = str("announcementBadge").ifBlank { "SURO LIVE ✦" },
                    title = aTitle,
                    body = str("announcementBody"),
                )
            }
        }
    }
}
