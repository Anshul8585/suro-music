package com.metrolist.android.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.annotation.Keep
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

@Keep
private class SuroIntroBridge(
    private val onDone: () -> Unit,
) {
    @JavascriptInterface
    fun onIntroFinished() {
        onDone()
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun SuroIntroOverlay() {
    var exiting by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    if (finished) return

    // Non-skippable: blocks back button while intro plays
    BackHandler(enabled = !finished) {}

    // Safety fallback so user can never get stuck on any device
    LaunchedEffect(Unit) {
        delay(5200L)
        exiting = true
    }

    LaunchedEffect(exiting) {
        if (exiting) {
            delay(620L)
            finished = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (exiting) 0f else 1f,
        animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing),
        label = "suroIntroAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (exiting) 1.09f else 1f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "suroIntroScale",
    )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                }.background(Color(0xFF020303))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {},
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(AndroidColor.parseColor("#020303"))
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    setOnTouchListener { _, _ -> true }
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = true
                    addJavascriptInterface(
                        SuroIntroBridge { post { exiting = true } },
                        "SuroIntroBridge",
                    )
                    loadUrl("file:///android_asset/suro_intro.html")
                }
            },
            onRelease = { webView ->
                webView.stopLoading()
                webView.destroy()
            },
        )
    }
}
