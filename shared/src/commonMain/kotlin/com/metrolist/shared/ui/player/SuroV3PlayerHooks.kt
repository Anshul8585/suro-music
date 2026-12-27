package com.metrolist.shared.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

object SuroV3PlayerHooks {
    var vinylStageRenderer: (@Composable (isPlaying: Boolean, modifier: Modifier) -> Unit)? = null
    var cassetteStageRenderer: (@Composable (isPlaying: Boolean, modifier: Modifier) -> Unit)? = null
}
