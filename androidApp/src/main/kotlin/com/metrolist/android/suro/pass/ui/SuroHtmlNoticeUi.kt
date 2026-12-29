package com.metrolist.android.suro.pass.ui

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.metrolist.shared.ui.theme.SuroColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SuroHtmlNotice(
    val noticeId: String = "",
    val html: String = "",
    val enabled: Boolean = false,
)

object SuroHtmlNoticeRepository {
    private const val COLLECTION = "suro_config"
    private const val DOC = "html_notice"
    private const val PREFS = "suro_html_notice_prefs"
    private const val KEY_DISMISSED = "dismissed_notice_id"
    val previewFlow = MutableStateFlow<SuroHtmlNotice?>(null)

    const val SAMPLE_HTML = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:transparent;font-family:system-ui,-apple-system,sans-serif;overflow:hidden}
.card{background:linear-gradient(145deg,#181512,#262018);border:1px solid rgba(212,175,55,.45);border-radius:22px;padding:26px 22px;color:#fff;text-align:center;animation:rise .6s ease-out}
.pill{display:inline-block;padding:4px 12px;border-radius:99px;background:rgba(212,175,55,.16);color:#f3d27a;font-size:11px;font-weight:700;letter-spacing:1.2px;margin-bottom:12px}
h2{font-size:21px;margin-bottom:8px;letter-spacing:-.2px}
p{font-size:13.5px;line-height:1.5;color:rgba(255,255,255,.78)}
@keyframes rise{from{opacity:0;transform:translateY(10px)}to{opacity:1;transform:translateY(0)}}
</style></head><body><div class="card"><div class="pill">SURO NOTICE</div><h2>Welcome to Suro v14.2.2</h2><p>Live animated notices are now active directly from your Admin Console.</p></div></body></html>"""

    suspend fun fetch(): SuroHtmlNotice? = withContext(Dispatchers.IO) {
        runCatching {
            val snap = FirebaseFirestore.getInstance().collection(COLLECTION).document(DOC).get().await()
            if (!snap.exists()) return@runCatching null
            SuroHtmlNotice(
                noticeId = snap.getString("noticeId").orEmpty(),
                html = snap.getString("html").orEmpty(),
                enabled = snap.getBoolean("enabled") == true,
            )
        }.getOrNull()
    }

    suspend fun publish(html: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "notice_${System.currentTimeMillis()}"
            FirebaseFirestore.getInstance().collection(COLLECTION).document(DOC).set(
                mapOf("enabled" to true, "html" to html, "noticeId" to id, "updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge(),
            ).await()
            id
        }
    }

    suspend fun clear(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            FirebaseFirestore.getInstance().collection(COLLECTION).document(DOC).set(
                mapOf("enabled" to false, "html" to "", "updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge(),
            ).await()
            Unit
        }
    }

    fun isDismissed(context: Context, id: String): Boolean =
        id.isNotBlank() && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DISMISSED, "") == id

    fun markDismissed(context: Context, id: String) {
        if (id.isNotBlank()) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_DISMISSED, id).apply()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SuroHtmlNoticeOverlay() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview by SuroHtmlNoticeRepository.previewFlow.collectAsState()
    val isIntroActive by com.metrolist.android.ui.SuroIntroHandoffState.isIntroOverlayActive.collectAsState()
    var introSettled by remember { mutableStateOf(false) }
    LaunchedEffect(isIntroActive) {
        if (isIntroActive) {
            introSettled = false
        } else {
            delay(900L)
            introSettled = true
        }
    }
    var notice by remember { mutableStateOf<SuroHtmlNotice?>(null) }
    var pageReady by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val fetched = SuroHtmlNoticeRepository.fetch()
        if (fetched != null && fetched.enabled && fetched.html.isNotBlank() && !SuroHtmlNoticeRepository.isDismissed(ctx, fetched.noticeId)) {
            notice = fetched
        }
    }

    val active = preview ?: notice?.takeIf { !isIntroActive && introSettled } ?: return

    LaunchedEffect(active.noticeId) {
        pageReady = false
        visible = false
        closing = false
        delay(1200L)
        if (!closing) pageReady = true
    }
    LaunchedEffect(pageReady, closing) {
        if (pageReady && !closing) {
            delay(380L)
            visible = true
        }
    }

    fun dismissSmoothly() {
        if (closing) return
        closing = true
        visible = false
        if (preview == null) SuroHtmlNoticeRepository.markDismissed(ctx, active.noticeId)
        scope.launch {
            delay(260L)
            if (preview != null) SuroHtmlNoticeRepository.previewFlow.value = null else notice = null
        }
    }

    val animAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (visible) 380 else 240),
        label = "noticeAlpha",
    )
    val animScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = tween(if (visible) 380 else 240),
        label = "noticeScale",
    )
    val maxHeightDp = (LocalConfiguration.current.screenHeightDp * 0.78f).dp

    Dialog(
        onDismissRequest = { dismissSmoothly() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f * animAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = visible,
                ) { dismissSmoothly() },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(max = maxHeightDp)
                    .graphicsLayer {
                        alpha = animAlpha
                        scaleX = animScale
                        scaleY = animScale
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {},
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
                        factory = { context ->
                            WebView(context).apply {
                                setBackgroundColor(AndroidColor.TRANSPARENT)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                isVerticalScrollBarEnabled = false
                                isHorizontalScrollBarEnabled = false
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                                        val uri = request?.url ?: return true
                                        if (uri.scheme.equals("https", ignoreCase = true)) {
                                            runCatching { view?.context?.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
                                        }
                                        return true
                                    }
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        pageReady = true
                                    }
                                }
                                tag = active.noticeId
                                loadDataWithBaseURL("https://suromusic.vercel.app/", wrapNoticeHtml(active.html), "text/html", "UTF-8", null)
                            }
                        },
                        update = { view ->
                            if (view.tag != active.noticeId) {
                                view.tag = active.noticeId
                                view.loadDataWithBaseURL("https://suromusic.vercel.app/", wrapNoticeHtml(active.html), "text/html", "UTF-8", null)
                            }
                        },
                    )
                }

                // Full-time floating close button pinned on top-right
                Surface(
                    onClick = { dismissSmoothly() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(34.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✕", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SuroAdminNoticePanel() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var liveNotice by remember { mutableStateOf<SuroHtmlNotice?>(null) }
    var draftHtml by remember { mutableStateOf("") }
    var draftLabel by remember { mutableStateOf("No draft loaded") }
    var showEditor by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun refreshLive() {
        scope.launch {
            busy = true
            liveNotice = SuroHtmlNoticeRepository.fetch()
            busy = false
        }
    }

    LaunchedEffect(Unit) { refreshLive() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val html = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
            if (html.isNullOrBlank()) {
                Toast.makeText(ctx, "Could not read HTML file", Toast.LENGTH_SHORT).show()
            } else if (html.length > 250_000) {
                Toast.makeText(ctx, "HTML too large (max 250 KB)", Toast.LENGTH_SHORT).show()
            } else {
                draftHtml = html
                draftLabel = "Loaded from file (${"%.1f".format(html.length / 1024f)} KB)"
                Toast.makeText(ctx, "HTML loaded — tap Preview or Publish", Toast.LENGTH_SHORT).show()
            }
            busy = false
        }
    }

    val isLive = liveNotice?.enabled == true && !liveNotice?.html.isNullOrBlank()
    val liveKb = ((liveNotice?.html?.length ?: 0) / 1024f)
    val draftKb = (draftHtml.length / 1024f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Card 1: Current Live Status
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SuroColors.SurfaceRaised,
            border = BorderStroke(1.dp, if (isLive) SuroColors.Brass else SuroColors.Divider),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("LIVE HTML NOTICE", color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                        Text(
                            text = if (isLive) "Active for all users (${"%.1f".format(liveKb)} KB)" else "Currently turned off",
                            color = SuroColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (isLive) SuroColors.Brass.copy(alpha = 0.18f) else SuroColors.Surface,
                            border = BorderStroke(1.dp, if (isLive) SuroColors.Brass else SuroColors.Divider),
                        ) {
                            Text(
                                text = if (isLive) "● LIVE" else "○ OFF",
                                color = if (isLive) SuroColors.GoldLight else SuroColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Surface(
                            onClick = { if (!busy) refreshLive() },
                            shape = CircleShape,
                            color = SuroColors.Surface,
                            border = BorderStroke(1.dp, SuroColors.Divider),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("↻", color = SuroColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (isLive) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                SuroHtmlNoticeRepository.previewFlow.value =
                                    liveNotice!!.copy(noticeId = "preview_live_${System.currentTimeMillis()}")
                            },
                            border = BorderStroke(1.dp, SuroColors.Brass),
                        ) { Text("Preview Live", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    SuroHtmlNoticeRepository.clear()
                                        .onSuccess {
                                            liveNotice = SuroHtmlNotice()
                                            Toast.makeText(ctx, "Notice turned off", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { Toast.makeText(ctx, it.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                    busy = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A1D1D)),
                        ) { Text("Turn Off", color = Color(0xFFFF8A8A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        // Card 2: Draft, Preview & Publish
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SuroColors.Surface,
            border = BorderStroke(1.dp, SuroColors.Divider),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PUBLISH NEW NOTICE", color = SuroColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)

                // Step 1: Load HTML source
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        modifier = Modifier.weight(1.3f),
                        enabled = !busy,
                        onClick = { picker.launch(arrayOf("text/html", "text/plain", "*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = SuroColors.Brass),
                    ) { Text("Upload .html", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        onClick = {
                            val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                                ?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty().trim()
                            if (clip.isBlank()) {
                                Toast.makeText(ctx, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                            } else if (clip.length > 250_000) {
                                Toast.makeText(ctx, "HTML too large (max 250 KB)", Toast.LENGTH_SHORT).show()
                            } else {
                                draftHtml = clip
                                draftLabel = "Pasted from clipboard (${"%.1f".format(clip.length / 1024f)} KB)"
                                Toast.makeText(ctx, "Pasted — tap Preview or Publish", Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = BorderStroke(1.dp, SuroColors.Divider),
                    ) { Text("Paste", color = SuroColors.TextPrimary, fontSize = 12.sp) }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        onClick = {
                            draftHtml = SuroHtmlNoticeRepository.SAMPLE_HTML
                            draftLabel = "Sample template (${"%.1f".format(draftHtml.length / 1024f)} KB)"
                        },
                        border = BorderStroke(1.dp, SuroColors.Divider),
                    ) { Text("Sample", color = SuroColors.TextPrimary, fontSize = 12.sp) }
                }

                // Draft info + editor toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (draftHtml.isBlank()) draftLabel else "$draftLabel • Ready",
                        color = if (draftHtml.isBlank()) SuroColors.TextSecondary else SuroColors.GoldLight,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = if (showEditor) "Hide Code ▲" else "Edit Code ▼",
                        color = SuroColors.Brass,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { showEditor = !showEditor }.padding(4.dp),
                    )
                }

                if (showEditor) {
                    OutlinedTextField(
                        value = draftHtml,
                        onValueChange = {
                            draftHtml = it
                            draftLabel = if (it.isBlank()) "No draft loaded" else "Custom HTML (${"%.1f".format(it.length / 1024f)} KB)"
                        },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        placeholder = { Text("Paste or write animated HTML here...", fontSize = 12.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 11.sp, color = SuroColors.TextPrimary),
                    )
                }

                // Step 2: Preview Draft & Publish Live
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = draftHtml.isNotBlank() && !busy,
                        onClick = {
                            SuroHtmlNoticeRepository.previewFlow.value =
                                SuroHtmlNotice("preview_draft_${System.currentTimeMillis()}", draftHtml, true)
                        },
                        border = BorderStroke(1.dp, SuroColors.Brass.copy(alpha = if (draftHtml.isNotBlank()) 1f else 0.3f)),
                    ) { Text("Preview Draft", color = SuroColors.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = draftHtml.isNotBlank() && draftHtml.length <= 250_000 && !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                SuroHtmlNoticeRepository.publish(draftHtml)
                                    .onSuccess { id ->
                                        liveNotice = SuroHtmlNotice(id, draftHtml, true)
                                        Toast.makeText(ctx, "HTML Notice is LIVE!", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { Toast.makeText(ctx, it.message ?: "Publish failed", Toast.LENGTH_SHORT).show() }
                                busy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuroColors.Brass),
                    ) { Text(if (busy) "Publishing..." else "Publish Live", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }

                Text(
                    text = "Tip: Transparent body supported • Auto-height up to 78% • Native ✕ button stays pinned top-right (max 250 KB, current ${"%.1f".format(draftKb)} KB).",
                    color = SuroColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

private fun wrapNoticeHtml(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.contains("<html", ignoreCase = true) || trimmed.contains("<!doctype", ignoreCase = true)) {
        return trimmed
    }
    return """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>*{box-sizing:border-box}body{margin:0;padding:16px;background:#141416;color:#FFFFFF;font-family:system-ui,-apple-system,sans-serif;}</style></head><body>$trimmed</body></html>"""
}
