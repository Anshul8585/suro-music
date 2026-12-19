package com.metrolist.android.suro

import androidx.compose.runtime.Composable
import com.metrolist.shared.viewmodels.PlayerViewModel

@Composable
fun SuroLivingCanvasScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit,
) {
    com.metrolist.shared.ui.suro.SuroLivingCanvasScreen(
        playerViewModel = playerViewModel,
        onClose = onClose,
    )
}
