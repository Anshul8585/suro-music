package com.metrolist.shared.ui.menu

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.DropdownMenuPopup
import com.metrolist.shared.ui.components.Scrollbar
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.tv.RequestTvFocus
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.verticalScrollWithDrag

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> BoxScope.ExpressiveSelectionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<T>,
    selectedOption: T?,
    onOptionSelected: (T) -> Unit,
    optionLabel: @Composable (T) -> String,
    anchorOffset: IntOffset = IntOffset.Zero,
    optionIcon: (@Composable (T) -> Unit)? = null,
    optionSupportingText: (@Composable (T) -> String?)? = null,
    optionEnabled: (T) -> Boolean = { true },
) {
    val haptic = rememberMetrolistHaptics()
    Box(
        Modifier.matchParentSize().layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints())
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(anchorOffset.x, anchorOffset.y) }
        },
    ) {
        DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismissRequest) {
            var appeared by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { appeared = true }

            val animAlpha by animateFloatAsState(
                targetValue = if (appeared) 1f else 0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "menuAlpha",
            )
            val animScale by animateFloatAsState(
                targetValue = if (appeared) 1f else 0.90f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "menuScale",
            )
            val animShiftY by animateFloatAsState(
                targetValue = if (appeared) 0f else -14f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "menuShiftY",
            )

            var searchQuery by remember { mutableStateOf("") }
            val showSearch = options.size > 6
            val labeledOptions = options.map { it to optionLabel(it) }
            val filteredOptions =
                if (!showSearch || searchQuery.isBlank()) {
                    labeledOptions
                } else {
                    val q = searchQuery.trim()
                    labeledOptions.filter { (_, label) -> label.contains(q, ignoreCase = true) }
                }

            val scrollState = rememberScrollState()

            Box(
                modifier =
                    Modifier.graphicsLayer {
                        alpha = animAlpha
                        scaleX = animScale
                        scaleY = animScale
                        translationY = animShiftY
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    },
            ) {
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(0, 1),
                ) {
                    if (showSearch) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search (${options.size})...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        inner()
                                    },
                                )
                                if (searchQuery.isNotEmpty()) {
                                    Text(
                                        text = "✕",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.clickable { searchQuery = "" }.padding(horizontal = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        Column(
                            modifier = Modifier.heightIn(max = 296.dp).verticalScrollWithDrag(scrollState),
                        ) {
                            if (filteredOptions.isEmpty()) {
                                Text(
                                    text = "No matches",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            } else {
                                filteredOptions.forEachIndexed { index, (option, label) ->
                                    val shapes = groupedMenuItemShapes(index, filteredOptions.size)
                                    val onClick = {
                                        haptic.perform(HapticEvent.PRESS)
                                        onOptionSelected(option)
                                        onDismissRequest()
                                    }
                                    val text: @Composable () -> Unit = { Text(label) }
                                    val leadingIcon: (@Composable () -> Unit)? = optionIcon?.let { { it(option) } }
                                    val supportingText: (@Composable () -> Unit)? = optionSupportingText?.invoke(option)?.let { { Text(it) } }
                                    val focusRequester = remember { FocusRequester() }
                                    val initiallyFocused = if (selectedOption == null) index == 0 else option == selectedOption
                                    if (initiallyFocused) RequestTvFocus(focusRequester)
                                    val itemModifier =
                                        Modifier.focusRequester(focusRequester).tvFocusHighlight(
                                            shape = if (option == selectedOption) shapes.selectedShape else shapes.shape,
                                            scale = 1f,
                                        )
                                    if (selectedOption == null) {
                                        DropdownMenuItem(
                                            onClick = onClick,
                                            text = text,
                                            shape = shapes.shape,
                                            modifier = itemModifier,
                                            leadingIcon = leadingIcon,
                                            supportingText = supportingText,
                                            enabled = optionEnabled(option),
                                        )
                                    } else {
                                        SelectableDropdownMenuItem(
                                            selected = option == selectedOption,
                                            onClick = onClick,
                                            text = text,
                                            shapes = shapes,
                                            modifier = itemModifier,
                                            leadingIcon = leadingIcon,
                                            supportingText = supportingText,
                                            enabled = optionEnabled(option),
                                            selectedLeadingIcon = {
                                                Icon(
                                                    MetrolistIcons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (scrollState.maxValue in 1 until Int.MAX_VALUE) {
                            Box(Modifier.matchParentSize()) {
                                Scrollbar(
                                    state = scrollState,
                                    modifier = Modifier.align(Alignment.CenterEnd).padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun Modifier.trackPressPosition(onPress: (Offset) -> Unit): Modifier =
    composed {
        val currentOnPress by rememberUpdatedState(onPress)
        navigationPopupSource().pointerInput(Unit) {
            awaitEachGesture {
                currentOnPress(awaitFirstDown(requireUnconsumed = false).position)
            }
        }
    }
