/*
 * Copyright (C) 2026 RisingOS (revived) Android Project
 * Copyright (C) 2026 Lunaris CLO
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lunaris.lockstyles.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.lunaris.lockstyles.R

enum class CustomizerTab { CLOCK, FONT, WALLPAPER, SHORTCUTS, DEPTH, WIDGETS, AVATAR }

data class CustomizerTabSpec(val tab: CustomizerTab, val icon: ImageVector, val label: String)

private val DETENTS = floatArrayOf(0.42f, 0.52f, 0.84f)
private const val START_DETENT = 1

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockscreenConfigPanel(
    visible: Boolean,
    tabs: List<CustomizerTabSpec>,
    selectedTab: CustomizerTab,
    onTabChange: (CustomizerTab) -> Unit,
    onDismiss: () -> Unit,
    selfScrolling: (CustomizerTab) -> Boolean = { false },
    content: @Composable (CustomizerTab) -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    var detent by rememberSaveable { mutableIntStateOf(START_DETENT) }
    var dragging by remember { mutableStateOf(false) }
    val height = remember { Animatable(screenPx * DETENTS[START_DETENT]) }
    // Start slightly below resting position so the first-startup entrance glides in immediately.
    val shift = remember { Animatable(screenPx * DETENTS[START_DETENT] * 0.45f) }
    val slideSpec = remember {
        spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }
    val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val spatialOffset = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LaunchedEffect(visible, screenPx) {
        if (visible) {
            height.snapTo(screenPx * DETENTS[detent])
            shift.animateTo(0f, slideSpec)
        } else {
            shift.animateTo(height.value + with(density) { 48.dp.toPx() }, slideSpec)
        }
    }
    if (!visible && shift.value >= height.value) return

    val dragState = rememberDraggableState { delta ->
        scope.launch {
            height.snapTo((height.value - delta).coerceIn(screenPx * 0.34f, screenPx * DETENTS.last() + 48f))
        }
    }
    val dragModifier = Modifier.draggable(
        dragState,
        Orientation.Vertical,
        onDragStarted = { dragging = true },
        onDragStopped = { velocity ->
            dragging = false
            val projected = height.value - velocity * 0.12f
            if (velocity > 2000f || projected < screenPx * 0.34f) {
                onDismiss()
            } else {
                val target = DETENTS.indices.minBy { abs(screenPx * DETENTS[it] - projected) }
                if (target != detent) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                detent = target
                scope.launch { height.animateTo(screenPx * DETENTS[target], slideSpec) }
            }
        },
    )

    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.fillMaxSize().clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            )
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(density) { height.value.toDp() })
                .graphicsLayer { translationY = shift.value }
                .clip(shape)
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            colors.outlineVariant.copy(alpha = 0.55f),
                            Color.Transparent,
                        )
                    ),
                    shape,
                ),
            color = colors.surfaceContainerLow.copy(alpha = 0.93f),
            tonalElevation = 3.dp,
            shadowElevation = 20.dp,
        ) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                Column(dragModifier) {
                    val grab by animateFloatAsState(if (dragging) 1f else 0f, fastSpatialFloat, label = "grab")
                    Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .width((36 + 16 * grab).dp)
                                .height(4.dp)
                                .background(
                                    colors.onSurfaceVariant.copy(alpha = 0.28f + 0.32f * grab),
                                    RoundedCornerShape(2.dp),
                                )
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(android.R.string.cancel),
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        // Frosted segmented pill bar (Clock | Font | Wallpaper | ...)
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHighest.copy(alpha = 0.72f))
                                .padding(3.dp),
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                tabs.forEach { spec ->
                                    SegmentedTabPill(
                                        selected = spec.tab == selectedTab,
                                        label = spec.label,
                                        onClick = {
                                            if (spec.tab != selectedTab) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTabChange(spec.tab)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(spatialOffset) { it / 10 * dir } + fadeIn(fastEffects)) togetherWith
                            (slideOutHorizontally(spatialOffset) { -it / 10 * dir } + fadeOut(fastEffects))
                    },
                    label = "tab_content",
                ) { target ->
                    if (selfScrolling(target)) {
                        Box(Modifier.fillMaxSize().padding(top = 6.dp)) { content(target) }
                    } else {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) { content(target) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SegmentedTabPill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fastEffectsColor = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val bg by animateColorAsState(
        if (selected) colors.surface else Color.Transparent,
        fastEffectsColor,
        label = "pill_bg",
    )
    val fg by animateColorAsState(
        if (selected) colors.onSurface else colors.onSurfaceVariant,
        fastEffectsColor,
        label = "pill_fg",
    )
    Box(
        Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.role = Role.Tab
                this.selected = selected
            }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
