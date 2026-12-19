package com.metrolist.shared.ui.suro

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

@Composable
internal expect fun rememberSuroHandwrittenFonts(): SuroHandwrittenFonts

@Composable
internal expect fun rememberSuroPowerSaveMode(): Boolean

@Composable
internal expect fun rememberSuroMemoryCardSharer(): suspend (ImageBitmap, String) -> Boolean
