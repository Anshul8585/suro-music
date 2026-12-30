package com.metrolist.android.suro.pass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.metrolist.shared.suro.SuroLiveConfig
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroPaidThemes
import com.metrolist.shared.ui.theme.SuroPassFontId
import com.metrolist.shared.ui.theme.SuroPassIconId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SuroAdminStylePanel() {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var materialYouAllowed by remember { mutableStateOf(true) }
    var hiddenThemes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hiddenFonts by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hiddenIcons by remember { mutableStateOf<Set<String>>(emptySet()) }
    var remoteThemesJson by remember { mutableStateOf("[]") }
    var remoteFontsJson by remember { mutableStateOf("[]") }
    var remoteIntrosJson by remember { mutableStateOf("[]") }
    var newFontName by remember { mutableStateOf("") }
    var newFontUrl by remember { mutableStateOf("") }
    var newIntroName by remember { mutableStateOf("") }
    var newIntroUrl by remember { mutableStateOf("") }
    var releaseNotesTitle by remember { mutableStateOf("") }
    var releaseNotesBody by remember { mutableStateOf("") }

    // Quick-add custom theme fields
    var newId by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newBg by remember { mutableStateOf("#0B0E0C") }
    var newSurface by remember { mutableStateOf("#141916") }
    var newAccent by remember { mutableStateOf("#C9A96E") }
    var newPassOnly by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        runCatching {
            val snap = withContext(Dispatchers.IO) {
                FirebaseFirestore.getInstance()
                    .collection("suro_config")
                    .document("live")
                    .get()
                    .await()
            }
            if (snap.exists()) {
                materialYouAllowed = snap.getBoolean("materialYouAllowed") ?: true
                hiddenThemes = snap.getString("hiddenThemeIdsCsv").orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                hiddenFonts = snap.getString("hiddenFontIdsCsv").orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                hiddenIcons = snap.getString("hiddenIconIdsCsv").orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                remoteThemesJson = snap.getString("remoteThemesJson").orEmpty().ifBlank { "[]" }
                remoteFontsJson = snap.getString("remoteFontsJson").orEmpty().ifBlank { "[]" }
                remoteIntrosJson = snap.getString("remoteIntrosJson").orEmpty().ifBlank { "[]" }
                releaseNotesTitle = snap.getString("releaseNotesTitle").orEmpty()
                releaseNotesBody = snap.getString("releaseNotesBody").orEmpty()
            }
        }
        loading = false
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "LIVE APPEARANCE CATALOG (suro_config/live)",
            color = SuroColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        )

        if (loading) {
            Text("Loading live catalog...", color = SuroColors.TextSecondary, fontSize = 12.sp)
            return@Column
        }

        // 1. Material You global toggle
        Surface(
            color = SuroColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Material You / Dynamic Color", color = SuroColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Allow users to enable Material You", color = SuroColors.TextSecondary, fontSize = 11.sp)
                }
                Switch(checked = materialYouAllowed, onCheckedChange = { materialYouAllowed = it })
            }
        }

        // 2. Built-in Suro Themes visibility
        Text("THEMES (Tap to Hide / Show)", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SuroPaidThemes.allThemes.forEach { t ->
                val visible = t.id !in hiddenThemes
                FilterChip(
                    selected = visible,
                    onClick = {
                        hiddenThemes = if (visible) hiddenThemes + t.id else hiddenThemes - t.id
                    },
                    label = { Text(if (visible) t.displayName else "${t.displayName} (Hidden)", fontSize = 11.sp) },
                )
            }
        }

        // 3. Quick Add Custom Live Theme
        Surface(
            color = SuroColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Custom Live Theme", color = SuroColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newId, onValueChange = { newId = it }, label = { Text("ID", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Name", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newBg, onValueChange = { newBg = it }, label = { Text("BG Hex", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newSurface, onValueChange = { newSurface = it }, label = { Text("Surface", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newAccent, onValueChange = { newAccent = it }, label = { Text("Accent", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = newPassOnly, onCheckedChange = { newPassOnly = it })
                        Text("Suro Pass Only", color = SuroColors.TextSecondary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val cleanId = newId.trim().lowercase().replace(" ", "_")
                            val cleanName = newName.trim().ifBlank { cleanId }
                            if (cleanId.isNotBlank()) {
                                val entry = """{"id":"$cleanId","name":"$cleanName","bg":"${newBg.trim()}","surface":"${newSurface.trim()}","surfaceRaised":"${newSurface.trim()}","accent":"${newAccent.trim()}","accentLight":"${newAccent.trim()}","passOnly":$newPassOnly}"""
                                val trimmed = remoteThemesJson.trim()
                                remoteThemesJson = if (trimmed.isBlank() || trimmed == "[]") {
                                    "[$entry]"
                                } else if (trimmed.endsWith("]")) {
                                    trimmed.dropLast(1) + ",$entry]"
                                } else {
                                    "[$entry]"
                                }
                                newId = ""
                                newName = ""
                                statusMsg = "Added '$cleanName' — tap Publish Live to push"
                            }
                        },
                    ) { Text("+ Add") }
                }
                OutlinedTextField(
                    value = remoteThemesJson,
                    onValueChange = { remoteThemesJson = it },
                    label = { Text("Live Themes JSON (edit or clear to remove)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                )
            }
        }

        // 4. Fonts visibility
        Text("FONTS (Tap to Hide / Show)", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SuroPassFontId.entries.forEach { f ->
                val visible = f.id !in hiddenFonts
                FilterChip(
                    selected = visible,
                    onClick = {
                        hiddenFonts = if (visible) hiddenFonts + f.id else hiddenFonts - f.id
                    },
                    label = { Text(if (visible) f.displayName else "${f.displayName} (Hidden)", fontSize = 11.sp) },
                )
            }
        }

        // 5. App Icons visibility
        Text("APP ICONS (Tap to Hide / Show)", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SuroPassIconId.entries.forEach { ic ->
                val visible = ic.id !in hiddenIcons
                FilterChip(
                    selected = visible,
                    onClick = {
                        hiddenIcons = if (visible) hiddenIcons + ic.id else hiddenIcons - ic.id
                    },
                    label = { Text(if (visible) ic.displayName else "${ic.displayName} (Hidden)", fontSize = 11.sp) },
                )
            }
        }

        // Release Notes / What's New (shown in About Suro)
        // Remote Pass-Only Fonts (.ttf URL)
        Surface(
            color = SuroColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("REMOTE PASS FONTS (.TTF URL) ✦", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = newFontName,
                    onValueChange = { newFontName = it },
                    label = { Text("Font Name (e.g. Playfair Luxury)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.material3.OutlinedTextField(
                    value = newFontUrl,
                    onValueChange = { newFontUrl = it },
                    label = { Text("Direct .ttf URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val n = newFontName.trim(); val u = newFontUrl.trim()
                        if (n.isNotBlank() && u.startsWith("http")) {
                            val fid = "rfont_" + n.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                            val entry = "{\"id\":\"$fid\",\"name\":\"${n.replace("\"", "")}\",\"url\":\"${u.replace("\"", "")}\",\"passOnly\":true}"
                            val cur = remoteFontsJson.trim().removePrefix("[").removeSuffix("]").trim()
                            remoteFontsJson = if (cur.isBlank()) "[$entry]" else "[$cur,$entry]"
                            newFontName = ""; newFontUrl = ""; statusMsg = "Added font '$n' — tap Publish Live ✓"
                        } else statusMsg = "Enter font name and valid https:// .ttf URL"
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add Pass Font ✦") }
            }
        }

        // Remote Pass-Only HTML Intros (.html URL)
        Surface(
            color = SuroColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("REMOTE PASS HTML INTROS (.HTML URL) ✦", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = newIntroName,
                    onValueChange = { newIntroName = it },
                    label = { Text("Intro Name (e.g. Obsidian Pulse)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.material3.OutlinedTextField(
                    value = newIntroUrl,
                    onValueChange = { newIntroUrl = it },
                    label = { Text("Direct .html URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val n = newIntroName.trim(); val u = newIntroUrl.trim()
                        if (n.isNotBlank() && u.startsWith("http")) {
                            val iid = "rintro_" + n.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                            val entry = "{\"id\":\"$iid\",\"name\":\"${n.replace("\"", "")}\",\"htmlUrl\":\"${u.replace("\"", "")}\",\"passOnly\":true}"
                            val cur = remoteIntrosJson.trim().removePrefix("[").removeSuffix("]").trim()
                            remoteIntrosJson = if (cur.isBlank()) "[$entry]" else "[$cur,$entry]"
                            newIntroName = ""; newIntroUrl = ""; statusMsg = "Added intro '$n' — tap Publish Live ✓"
                        } else statusMsg = "Enter intro name and valid https:// .html URL"
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add Pass HTML Intro ✦") }
            }
        }

        Surface(
            color = SuroColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("RELEASE NOTES (ABOUT SURO)", color = SuroColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = releaseNotesTitle,
                    onValueChange = { releaseNotesTitle = it },
                    label = { Text("Title (e.g. What's New in v14.2.2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.material3.OutlinedTextField(
                    value = releaseNotesBody,
                    onValueChange = { releaseNotesBody = it },
                    label = { Text("Update message / changelog") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!statusMsg.isNullOrBlank()) {
            Text(statusMsg.orEmpty(), color = SuroColors.Accent, fontSize = 12.sp)
        }

        Spacer(Modifier.height(4.dp))
        Button(
            enabled = !saving,
            onClick = {
                saving = true
                statusMsg = null
                scope.launch {
                    val res = runCatching {
                        withContext(Dispatchers.IO) {
                            FirebaseFirestore.getInstance()
                                .collection("suro_config")
                                .document("live")
                                .set(
                                    mapOf(
                                        "materialYouAllowed" to materialYouAllowed,
                                        "hiddenThemeIdsCsv" to hiddenThemes.joinToString(","),
                                        "hiddenFontIdsCsv" to hiddenFonts.joinToString(","),
                                        "hiddenIconIdsCsv" to hiddenIcons.joinToString(","),
                                        "remoteThemesJson" to remoteThemesJson.trim(),
                                        "remoteFontsJson" to remoteFontsJson.trim(),
                                        "remoteIntrosJson" to remoteIntrosJson.trim(),
                                        "releaseNotesTitle" to releaseNotesTitle.trim(),
                                        "releaseNotesBody" to releaseNotesBody.trim(),
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    ),
                                    SetOptions.merge(),
                                )
                                .await()
                        }
                        SuroLiveConfig.refresh()
                    }
                    saving = false
                    statusMsg = if (res.isSuccess) "Published live to all users ✓" else "Publish failed: ${res.exceptionOrNull()?.message}"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = SuroColors.Accent),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (saving) "Publishing..." else "Publish Live to All Users", color = SuroColors.Background, fontWeight = FontWeight.Bold)
        }
    }
}
