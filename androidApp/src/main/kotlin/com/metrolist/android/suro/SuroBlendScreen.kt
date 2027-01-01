package com.metrolist.android.suro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BlendVoid: Color @Composable get() = MaterialTheme.colorScheme.background
private val BlendSurface: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainer
private val BlendGlass: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
private val BlendBorder: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
private val BlendCyan: Color @Composable get() = MaterialTheme.colorScheme.primary
private val BlendViolet: Color @Composable get() = MaterialTheme.colorScheme.secondary
private val BlendRose: Color @Composable get() = MaterialTheme.colorScheme.tertiary
private val BlendText: Color @Composable get() = MaterialTheme.colorScheme.onBackground
private val BlendMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
fun SuroBlendScreen(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Join
    var inviteCode by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SuroBlendResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(BlendSurface.copy(alpha = 0.65f), BlendVoid, BlendVoid),
                    ),
                ),
    ) {
        // Subtle ambient top aura
        DualAuraBackdrop(modifier = Modifier.fillMaxWidth().height(290.dp))

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlendTactilePill(
                    onClick = onDismiss,
                    containerColor = Color(0x1AFFFFFF),
                    borderColor = Color(0x28FFFFFF),
                ) {
                    Text("← Back", color = BlendText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                Text(
                    text = "SURO BLEND",
                    color = BlendCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )

                Spacer(Modifier.width(64.dp))
            }

            Spacer(Modifier.height(14.dp))

            // Hero Orbiting Aura Emblem + Title
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OrbitingBlendEmblem(modifier = Modifier.size(92.dp))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Merge Your Music Taste",
                    color = BlendText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Match songs, artists & late-night vibes with a friend",
                    color = BlendMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(20.dp))

            // Segmented Pill Tabs
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x14FFFFFF))
                        .border(1.dp, Color(0x1EFFFFFF), RoundedCornerShape(999.dp))
                        .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("Invite a Friend", "Join with Code").forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (active) {
                                        Brush.horizontalGradient(listOf(BlendCyan, BlendViolet))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    },
                                ).clickable {
                                    selectedTab = idx
                                    errorMsg = null
                                }.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) BlendVoid else BlendMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "blend_tab",
                modifier = Modifier.weight(1f),
            ) { tab ->
                if (tab == 0) {
                    // INVITE TAB
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(BlendSurface.copy(alpha = 0.85f))
                                    .border(1.dp, BlendBorder, RoundedCornerShape(24.dp))
                                    .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = if (inviteCode.isBlank()) "YOUR BLEND PASS" else "SHARE THIS CODE",
                                color = BlendMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 2.4.sp,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = inviteCode.ifBlank { "SURO • • • •" },
                                color = if (inviteCode.isBlank()) BlendMuted.copy(alpha = 0.5f) else BlendText,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 4.sp,
                            )
                            Spacer(Modifier.height(16.dp))

                            BlendTactileButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        errorMsg = null
                                        runCatching { SuroBlendManager.createBlendInvite() }
                                            .onSuccess { inviteCode = it }
                                            .onFailure { errorMsg = it.localizedMessage }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                gradient = listOf(BlendCyan, BlendViolet),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        color = BlendVoid,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = if (inviteCode.isBlank()) "Generate Blend Code" else "Generate New Code",
                                        color = BlendVoid,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            if (inviteCode.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BlendTactilePill(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Suro Blend", inviteCode))
                                            scope.launch {
                                                copiedFeedback = true
                                                delay(1800)
                                                copiedFeedback = false
                                            }
                                        },
                                        containerColor = Color(0x18FFFFFF),
                                        borderColor = Color(0x28FFFFFF),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = if (copiedFeedback) "Copied ✓" else "Copy Code",
                                            color = BlendText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    BlendTactilePill(
                                        onClick = {
                                            val share =
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, "Join my Suro Blend! Code: $inviteCode")
                                                }
                                            context.startActivity(Intent.createChooser(share, "Share Suro Blend"))
                                        },
                                        containerColor = BlendCyan.copy(alpha = 0.22f),
                                        borderColor = BlendBorder,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = "Share Invite",
                                            color = BlendCyan,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFF87171),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    // JOIN TAB
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = joinInput,
                                onValueChange = { joinInput = it.uppercase().take(12) },
                                placeholder = { Text("SURO-XXXX", color = BlendMuted.copy(alpha = 0.6f)) },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BlendCyan,
                                        unfocusedBorderColor = BlendBorder,
                                        focusedTextColor = BlendText,
                                        unfocusedTextColor = BlendText,
                                        focusedContainerColor = BlendSurface.copy(alpha = 0.7f),
                                        unfocusedContainerColor = BlendSurface.copy(alpha = 0.5f),
                                    ),
                                modifier = Modifier.weight(1f),
                            )
                            BlendTactileButton(
                                enabled = !busy && joinInput.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        errorMsg = null
                                        runCatching { SuroBlendManager.joinAndComputeBlend(joinInput) }
                                            .onSuccess { result = it }
                                            .onFailure { errorMsg = it.localizedMessage }
                                        busy = false
                                    }
                                },
                                gradient = listOf(BlendCyan, BlendViolet),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        color = BlendVoid,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Text("Match", color = BlendVoid, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFF87171),
                                fontSize = 12.sp,
                            )
                        }

                        result?.let { blend ->
                            BlendMatchResultCard(blend = blend, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlendMatchResultCard(
    blend: SuroBlendResult,
    modifier: Modifier = Modifier,
) {
    val animatedPercent by animateFloatAsState(
        targetValue = if (blend.isLocked) 0f else blend.totalMatchPercent / 100f,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "blend_ring",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x2838BDF8), Color(0x1CA78BFA), BlendSurface),
                        ),
                    ).border(1.dp, BlendBorder, RoundedCornerShape(24.dp))
                    .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "${blend.friendAName}  ×  ${blend.friendBName}",
                color = BlendMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(12.dp))
            if (blend.isLocked) {
                Text(
                    text = "Play ${blend.songsNeeded} more songs together to unlock your live Vibe Match",
                    color = BlendText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            } else {
                val arcCyan = BlendCyan
                val arcViolet = BlendViolet
                val arcRose = BlendRose
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = Color(0x24FFFFFF),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(arcCyan, arcViolet, arcRose, arcCyan)),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedPercent,
                            useCenter = false,
                            style = stroke,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(animatedPercent * 100f).toInt()}%",
                            color = BlendText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("VIBE", color = BlendCyan, fontSize = 10.sp, letterSpacing = 1.6.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BlendMiniStat("Songs", blend.commonSongsPercent, BlendCyan, Modifier.weight(1f))
                    BlendMiniStat("Artists", blend.sharedArtistsPercent, BlendViolet, Modifier.weight(1f))
                    BlendMiniStat("Timing", blend.timingMatchPercent, BlendRose, Modifier.weight(1f))
                }
            }
        }

        if (blend.blendedSongs.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(blend.blendedSongs, key = { it.id }) { song ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(BlendGlass)
                                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(BlendCyan.copy(alpha = 0.25f), BlendViolet.copy(alpha = 0.25f)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("♪", color = BlendCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                color = BlendText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artist,
                                color = BlendMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlendMiniStat(
    label: String,
    percent: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x12FFFFFF))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$percent%", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(label, color = BlendMuted, fontSize = 10.sp)
    }
}

@Composable
private fun DualAuraBackdrop(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "blend_backdrop")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
        label = "aura_phase",
    )
    val auraCyan = BlendCyan
    val auraViolet = BlendViolet
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val c1 = Offset(w * (0.32f + 0.08f * cos(phase)), h * (0.34f + 0.06f * sin(phase)))
        val c2 = Offset(w * (0.68f - 0.08f * cos(phase)), h * (0.38f - 0.06f * sin(phase)))
        drawCircle(
            brush = Brush.radialGradient(listOf(auraCyan.copy(alpha = 0.20f), Color.Transparent), center = c1, radius = w * 0.55f),
            center = c1,
            radius = w * 0.55f,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(auraViolet.copy(alpha = 0.18f), Color.Transparent), center = c2, radius = w * 0.55f),
            center = c2,
            radius = w * 0.55f,
        )
    }
}

@Composable
private fun OrbitingBlendEmblem(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "blend_emblem")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit_phase",
    )
    val orbCyan = BlendCyan
    val orbViolet = BlendViolet
    val orbRose = BlendRose
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sep = size.minDimension * (0.16f + 0.04f * sin(phase))
        val r = size.minDimension * 0.28f
        val left = Offset(cx - sep, cy)
        val right = Offset(cx + sep, cy)

        drawCircle(
            brush = Brush.radialGradient(listOf(orbCyan.copy(alpha = 0.55f), Color.Transparent), center = left, radius = r * 1.45f),
            center = left,
            radius = r * 1.45f,
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(orbRose.copy(alpha = 0.48f), Color.Transparent), center = right, radius = r * 1.45f),
            center = right,
            radius = r * 1.45f,
        )
        drawCircle(color = orbCyan, radius = r, center = left, style = Stroke(width = 2.2.dp.toPx()))
        drawCircle(color = orbViolet, radius = r, center = right, style = Stroke(width = 2.2.dp.toPx()))
    }
}

@Composable
private fun BlendTactileButton(
    onClick: () -> Unit,
    gradient: List<Color>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "blend_btn_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 16.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "blend_btn_corner",
    )

    Box(
        modifier =
            modifier
                .scale(scale)
                .height(48.dp)
                .clip(RoundedCornerShape(corner))
                .background(
                    Brush.horizontalGradient(
                        if (enabled) gradient else gradient.map { it.copy(alpha = 0.35f) },
                    ),
                ).clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun BlendTactilePill(
    onClick: () -> Unit,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 500f),
        label = "blend_pill_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 12.dp else 999.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "blend_pill_corner",
    )

    Box(
        modifier =
            modifier
                .scale(scale)
                .clip(RoundedCornerShape(corner))
                .background(containerColor)
                .border(1.dp, borderColor, RoundedCornerShape(corner))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}