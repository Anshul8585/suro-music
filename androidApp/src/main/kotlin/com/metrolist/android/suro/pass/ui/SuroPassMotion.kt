package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroMotion
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
import com.metrolist.shared.ui.theme.suroPressScale
import com.metrolist.shared.ui.theme.suroUiFontFamily
import kotlinx.coroutines.launch

/**
 * Zero-snap motion & native Obsidian Olive x Warm Brass primitives shared by all Suro Pass sheets.
 * Mirrors Suro4DAudioSheet and SuroShareSheet geometry (18dp cards, 48dp CTA pill, 1dp hairlines).
 */
object SuroPassMotion {
    const val DampingRatio = 0.82f
    const val RevealDurationMs = 280
    const val ContentFadeMs = 240

    fun <T> dampedSpring(): FiniteAnimationSpec<T> =
        spring(
            dampingRatio = DampingRatio,
            stiffness = Spring.StiffnessMediumLow,
        )

    fun colorSpec(): FiniteAnimationSpec<Color> =
        tween(durationMillis = SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo)

    fun <T> sheetRevealTween(): FiniteAnimationSpec<T> =
        tween(
            durationMillis = RevealDurationMs,
            easing = SuroMotion.EaseOutExpo,
        )
}

@Composable
internal fun SuroPassSheetSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            SuroColors.SurfaceGlass,
                            SuroColors.Background,
                        ),
                    ),
                ).padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
    ) {
        AnimatedVisibility(
            visible = revealed,
            enter =
                fadeIn(tween(SuroPassMotion.ContentFadeMs, easing = SuroMotion.EaseOutExpo)) +
                    expandVertically(
                        animationSpec = SuroPassMotion.dampedSpring(),
                        expandFrom = Alignment.Top,
                    ),
            exit =
                fadeOut(tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo)) +
                    shrinkVertically(animationSpec = SuroPassMotion.dampedSpring()),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SuroPassDragHandle() {
    Box(
        modifier =
            Modifier
                .padding(top = 10.dp, bottom = 4.dp)
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(SuroColors.Divider.copy(alpha = 0.85f)),
    )
}

@Composable
internal fun SuroPrimaryCtaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (enabled) SuroColors.Brass else SuroColors.SurfaceRaised,
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroPrimaryCtaBg",
    )
    val fg by animateColorAsState(
        targetValue = if (enabled) Color(0xFF1A1006) else SuroColors.TextSecondary,
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroPrimaryCtaFg",
    )

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .suroPressScale(interactionSource, pressedScale = 0.97f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled && !loading,
                    onClick = onClick,
                ),
        shape = CircleShape,
        color = bg,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = fg,
                )
            } else {
                Text(
                    text = text,
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                )
            }
        }
    }
}

@Composable
internal fun SuroSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentSuccess: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (accentSuccess) SuroColors.Sage else SuroColors.Divider,
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroSecBorder",
    )
    val textColor by animateColorAsState(
        targetValue =
            when {
                accentSuccess -> SuroColors.Sage
                enabled -> SuroColors.TextPrimary
                else -> SuroColors.TextSecondary
            },
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroSecText",
    )

    Surface(
        modifier =
            modifier
                .height(44.dp)
                .suroPressScale(interactionSource, pressedScale = 0.97f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
        shape = CircleShape,
        color = SuroColors.SurfaceRaised,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
internal fun SuroRecessedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val borderColor by animateColorAsState(
        targetValue = if (isError) SuroColors.Error else SuroColors.Divider,
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroFieldBorder",
    )

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SuroColors.BgSecondary)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = SuroColors.TextSecondary.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = keyboardOptions,
                visualTransformation = visualTransformation,
                cursorBrush = SolidColor(SuroColors.Brass),
                textStyle =
                    TextStyle(
                        color = SuroColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = suroUiFontFamily(),
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
internal fun SuroRadioDot(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) SuroColors.GoldLight else SuroColors.Divider,
        animationSpec = tween(SuroMotion.MicroMs, easing = SuroMotion.EaseOutExpo),
        label = "suroRadioBorder",
    )
    Box(
        modifier =
            modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 5.dp else 1.5.dp,
                    color = borderColor,
                    shape = CircleShape,
                ),
    )
}

@Composable
internal fun SuroPassBadge(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = true,
) {
    Box(
        modifier =
            modifier
                .clip(CircleShape)
                .background(
                    if (highlighted) SuroColors.Brass.copy(alpha = 0.22f) else SuroColors.SurfaceRaised,
                ).border(
                    1.dp,
                    if (highlighted) SuroColors.GoldLight.copy(alpha = 0.55f) else SuroColors.Divider,
                    CircleShape,
                ).padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = if (highlighted) SuroColors.GoldLight else SuroColors.Accent,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

internal val LocalSuroSheetDismiss = compositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun <T> SuroPassAnimatedTabContent(
    targetState: T,
    label: String = "suroTabContent",
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            (
                fadeIn(tween(220, easing = SuroMotion.EaseOutExpo)) +
                    slideInVertically(
                        animationSpec = tween(220, easing = SuroMotion.EaseOutExpo),
                        initialOffsetY = { it / 16 },
                    )
            ) togetherWith
                (
                    fadeOut(tween(150, easing = SuroMotion.EaseOutExpo)) +
                        slideOutVertically(
                            animationSpec = tween(150, easing = SuroMotion.EaseOutExpo),
                            targetOffsetY = { -it / 24 },
                        )
                )
        },
        label = label,
    ) { state ->
        content(state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SuroPassSheetContainer(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }

    val smoothDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            scope
                .launch {
                    runCatching { sheetState.hide() }
                }.invokeOnCompletion {
                    onDismiss()
                }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SuroColors.Surface,
        scrimColor = Color(0xCC060908),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { SuroPassDragHandle() },
    ) {
        CompositionLocalProvider(LocalSuroSheetDismiss provides smoothDismiss) {
            SuroPassSheetSurface(content = content)
        }
    }
}

@Composable
internal fun SuroPassSheetHeader(
    title: String,
    subtitle: String,
    badgeText: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f, fill = false),
                    fontFamily = suroDisplayFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = SuroColors.TextPrimary,
                )
                SuroPassBadge(text = badgeText)
            }
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = SuroColors.TextSecondary,
            )
        }
        val effectiveClose = LocalSuroSheetDismiss.current ?: onClose
        Surface(
            modifier =
                Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .clickable {
                        effectiveClose()
                    },
            shape = CircleShape,
            color = SuroColors.SurfaceRaised,
            border = BorderStroke(1.dp, SuroColors.Divider),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Close",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SuroColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
internal fun SuroPassBrassBadge(text: String) {
    SuroPassBadge(text = text)
}

@Composable
internal fun SuroPassSectionDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = SuroColors.Divider.copy(alpha = 0.65f),
    )
}

@Composable
internal fun SuroPassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SuroPrimaryCtaButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
internal fun SuroPassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SuroSecondaryPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
internal fun SuroPassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = SuroColors.TextSecondary,
        )
        SuroRecessedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
        )
    }
}
