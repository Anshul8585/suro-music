package com.metrolist.shared.ui.suro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap

@Composable
internal actual fun rememberSuroHandwrittenFonts(): SuroHandwrittenFonts =
    remember { SuroHandwrittenFonts() }

@Composable
internal actual fun rememberSuroPowerSaveMode(): Boolean = false

@Composable
internal actual fun rememberSuroMemoryCardSharer(): suspend (ImageBitmap, String) -> Boolean =
    remember { { _, _ -> false } }
