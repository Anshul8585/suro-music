package com.metrolist.shared.equalizer.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.equalizer.Suro16DSpatializer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared holder for the active platform SuroUltraAiController so KMP audio engine,
 * Spatial Audio sheet, and Settings -> Storage can access it cleanly.
 */
object SuroUltraAiRegistry {
    val sharedSpatializer: Suro16DSpatializer = Suro16DSpatializer()

    private val _controller = MutableStateFlow<SuroUltraAiController?>(null)
    val controllerFlow: StateFlow<SuroUltraAiController?> = _controller.asStateFlow()

    val controller: SuroUltraAiController?
        get() = _controller.value

    private val _isUltraAiSelected = mutableStateOf(false)
    val isUltraAiSelected: Boolean
        get() = _isUltraAiSelected.value

    fun attach(controller: SuroUltraAiController) {
        _controller.value = controller
    }

    fun setUltraAiSelected(selected: Boolean) {
        _isUltraAiSelected.value = selected
    }
}
