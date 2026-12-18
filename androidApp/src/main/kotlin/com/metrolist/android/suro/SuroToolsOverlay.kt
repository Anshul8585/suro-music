package com.metrolist.android.suro

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val PanelBg = Color(0xFF0B1020)
private val PanelBorder = Color(0x2838BDF8)
private val AccentCyan = Color(0xFF38BDF8)
private val TextMain = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)

fun dispatchSuroMediaKey(
    context: Context,
    keyCode: Int,
) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val now = SystemClock.uptimeMillis()
    audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
    audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
}

@Composable
fun SuroToolsDialog(
    onDismiss: () -> Unit,
    onEnterPocketMode: () -> Unit,
) {
    val ambient by SuroAmbientEngine.state.collectAsState()
    val haptic = LocalHapticFeedback.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = PanelBg,
            shape = RoundedCornerShape(24.dp),
            modifier =
                Modifier
                    .fillMaxWidth(0.92f)
                    .border(1.dp, PanelBorder, RoundedCornerShape(24.dp)),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Suro Sound & Pocket", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onDismiss) {
                        Text("Done", color = AccentCyan)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Ambient Sound Layer", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuroAmbientMode.entries.forEach { mode ->
                        val active = ambient.mode == mode
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) AccentCyan else Color(0x14FFFFFF))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SuroAmbientEngine.setMode(mode)
                                    }.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) Color(0xFF03050C) else TextMain,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (ambient.mode != SuroAmbientMode.OFF) {
                    Spacer(Modifier.height(10.dp))
                    Text("Ambient Volume", color = TextMuted, fontSize = 11.sp)
                    Slider(
                        value = ambient.volume,
                        onValueChange = { SuroAmbientEngine.setVolume(it) },
                    )
                }

                Spacer(Modifier.height(16.dp))
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x1838BDF8))
                            .border(1.dp, PanelBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDismiss()
                                onEnterPocketMode()
                            }.padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column {
                        Text("Enter OLED Pocket Mode", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tap = Play/Pause · Swipe = Next/Prev · Long-press = Exit",
                            color = TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SuroPocketModeOverlay(onExit: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExit()
                        },
                    )
                }.pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccum > 110f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                            } else if (dragAccum < -110f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
                            }
                            dragAccum = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SURO POCKET", color = Color(0x38FFFFFF), fontSize = 12.sp, letterSpacing = 4.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Tap Play/Pause · Swipe Skip · Long-Press Exit",
                color = Color(0x26FFFFFF),
                fontSize = 11.sp,
            )
        }
    }
}
