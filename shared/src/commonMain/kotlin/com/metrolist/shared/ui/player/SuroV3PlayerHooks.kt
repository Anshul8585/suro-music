package com.metrolist.shared.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

typealias SuroV3StageRenderer = @Composable (
    isPlaying: Boolean,
    trackTitle: String,
    artistName: String,
    playbackProgress: Float,
    onSeekProgress: (Float) -> Unit,
    modifier: Modifier,
) -> Unit

object SuroV3PlayerHooks {
    var vinylStageRenderer: SuroV3StageRenderer? = null
    var cassetteStageRenderer: SuroV3StageRenderer? = null
}
