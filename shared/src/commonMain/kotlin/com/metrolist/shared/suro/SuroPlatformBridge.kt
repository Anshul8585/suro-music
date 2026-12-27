package com.metrolist.shared.suro
import com.metrolist.shared.ui.theme.SuroPassIntroId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
object SuroPlatformBridge {
    var onApplyTheme: ((String) -> Unit)? = null
    var onApplyFont: ((String) -> Unit)? = null
    var onApplyIcon: ((String) -> Unit)? = null
    var onApplyIntro: ((String) -> Unit)? = null
    var onApplyBadge: ((String) -> Unit)? = null
    var onApplyBrassRing: ((Boolean) -> Unit)? = null
    var onApplyDayNight: ((Boolean) -> Unit)? = null
    var onResetDefaults: (() -> Unit)? = null
    private val _previewIntro = MutableStateFlow<SuroPassIntroId?>(null)
    val previewIntro = _previewIntro.asStateFlow()
    fun requestIntroPreview(id: String) { _previewIntro.value = SuroPassIntroId.byId(id) }
    fun clearIntroPreview() { _previewIntro.value = null }
}
