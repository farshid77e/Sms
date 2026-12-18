package com.smsnova.messenger.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.RCS
import kotlin.math.abs
import kotlin.math.roundToInt

/** Rounded settings card: 24 dp shape, no shadow. */
@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = if (onClick != null) modifier.fillMaxWidth().clickable(onClick = onClick) else modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(4.dp), content = content)
    }
}

@Composable
fun SettingsRow(
    icon: Painter? = null,
    accent: Int = 0,
    title: String,
    subtitle: String? = null,
    showDivider: Boolean = true,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit,
) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                androidx.compose.foundation.layout.Box(Modifier.clip(RoundedCornerShape(14.dp))) {
                    NovaTile(icon, index = accent, size = 40.dp)
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                NovaText(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                )
                if (!subtitle.isNullOrBlank()) {
                    NovaText(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = if (icon != null) 68.dp else 16.dp, end = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                thickness = 0.5.dp,
            )
        }
    }
}

/** Rounded switch row with accent track, optional icon, subtitle and disabled state. */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: Painter? = null,
    accent: Int = 0,
    enabled: Boolean = true,
    showDivider: Boolean = false,
) {
    SettingsCard(modifier) {
        SettingsRow(
            icon = icon,
            accent = accent,
            title = title,
            subtitle = subtitle,
            showDivider = showDivider,
            enabled = enabled,
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                ),
            )
        }
    }
}

/** Modern rounded slider row: slim track, accent fill, clean thumb with halo and value pill. */
@Composable
fun SettingsSliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    step: Float? = null,
    steps: Int = 0,
    decimals: Int = 0,
    description: String? = null,
    icon: Painter? = null,
    accent: Int = 0,
    enabled: Boolean = true,
    valueText: String? = null,
) {
    var local by remember { mutableStateOf(value) }
    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val effectiveStep = step ?: if (steps > 0) rangeSpan / (steps + 1) else null
    LaunchedEffect(value) {
        if (effectiveStep == null || abs(value - local) > effectiveStep / 2f) local = value
    }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val formatted = if (decimals == 0) local.roundToInt().toString() else "%.${decimals}f".format(local)
    val label = valueText ?: when {
        title.isBlank() -> formatted
        else -> title
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val activeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumbBodyColor = MaterialTheme.colorScheme.surface
    val fraction = ((local.coerceIn(valueRange.start, valueRange.endInclusive) - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
    val haloRadius = 16.dp
    val thumbRadius = 11.dp
    val trackHeight = 8.dp

    fun snap(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        return if (effectiveStep != null) {
            (valueRange.start + ((clamped - valueRange.start) / effectiveStep).roundToInt() * effectiveStep)
                .coerceIn(valueRange.start, valueRange.endInclusive)
        } else clamped
    }

    SettingsCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    NovaTile(icon, index = accent, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    NovaText(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                    )
                    if (!description.isNullOrBlank()) {
                        NovaText(
                            description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RCS(12.dp),
                    color = activeColor.copy(alpha = if (enabled) 0.14f else 0.08f),
                    contentColor = activeColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    NovaText(
                        formatted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .pointerInput(enabled, valueRange, effectiveStep, rtl) {
                        if (!enabled) return@pointerInput
                        fun updateFromX(x: Float) {
                            val width = size.width.toFloat()
                            val pad = haloRadius.toPx()
                            val usable = (width - 2f * pad).coerceAtLeast(1f)
                            val f = if (rtl) ((width - pad - x) / usable) else ((x - pad) / usable)
                            val next = snap(valueRange.start + f.coerceIn(0f, 1f) * rangeSpan)
                            if (next != local) {
                                local = next
                                currentOnValueChange(next)
                            }
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            updateFromX(down.position.x)
                            down.consume()
                            drag(down.id) { change ->
                                updateFromX(change.position.x)
                                change.consume()
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val pad = haloRadius.toPx()
                    val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                    val cy = size.height / 2f
                    val trackH = trackHeight.toPx()
                    val trackTop = cy - trackH / 2f
                    val corner = CornerRadius(trackH / 2f, trackH / 2f)
                    val startX = pad
                    val endX = size.width - pad
                    val thumbX = if (rtl) endX - fraction * usable else startX + fraction * usable
                    drawRoundRect(
                        color = inactiveColor,
                        topLeft = Offset(startX, trackTop),
                        size = Size(usable, trackH),
                        cornerRadius = corner,
                    )
                    val activeLeft = if (rtl) thumbX else startX
                    val activeRight = if (rtl) endX else thumbX
                    val activeWidth = (activeRight - activeLeft).coerceAtLeast(0f)
                    if (activeWidth > 0f) {
                        drawRoundRect(
                            color = activeColor,
                            topLeft = Offset(activeLeft, trackTop),
                            size = Size(activeWidth, trackH),
                            cornerRadius = corner,
                        )
                    }
                    drawCircle(
                        color = activeColor.copy(alpha = 0.16f),
                        radius = haloRadius.toPx(),
                        center = Offset(thumbX, cy),
                    )
                    drawCircle(
                        color = thumbBodyColor,
                        radius = thumbRadius.toPx(),
                        center = Offset(thumbX, cy),
                    )
                    drawCircle(
                        color = activeColor,
                        radius = thumbRadius.toPx(),
                        center = Offset(thumbX, cy),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawCircle(
                        color = activeColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(thumbX, cy),
                    )
                }
            }
        }
    }
}

/** Single-choice chip group. Chips wrap; set [scrollable] for long horizontal rows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingsChipGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
) {
    if (scrollable) {
        Row(
            modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (value, label) ->
                SettingsChip(label, selected == value, enabled) { onSelect(value) }
            }
        }
    } else {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                SettingsChip(label, selected == value, enabled) { onSelect(value) }
            }
        }
    }
}

/** Multi-choice chip group. Each chip toggles independently. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingsChipGroup(
    options: List<Pair<T, String>>,
    selected: Set<T>,
    onToggle: (T, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
) {
    if (scrollable) {
        Row(
            modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (value, label) ->
                val isSelected = value in selected
                SettingsChip(label, isSelected, enabled) { onToggle(value, !isSelected) }
            }
        }
    } else {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value in selected
                SettingsChip(label, isSelected, enabled) { onToggle(value, !isSelected) }
            }
        }
    }
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RCS(20.dp)
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = when {
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }.let { if (enabled) it else it.copy(alpha = 0.5f) },
        contentColor = contentColor.copy(alpha = if (enabled) 1f else 0.45f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            NovaText(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

/** Rounded checkbox with accent fill and check icon. */
@Composable
fun SettingsCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val shape = RCS(7.dp)
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(shape)
            .background(
                when {
                    checked -> MaterialTheme.colorScheme.primary
                    else -> Color.Transparent
                }.let { if (enabled) it else it.copy(alpha = 0.4f) }
            )
            .border(
                width = if (checked) 0.dp else 1.5.dp,
                color = if (checked) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 1f else 0.4f),
                shape = shape,
            )
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Rounded selectable card with accent border/fill and check icon for selected state. */
@Composable
fun SettingsChoiceCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val shape = RCS(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                NovaText(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                )
                if (!subtitle.isNullOrBlank()) {
                    NovaText(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f),
                    )
                }
            }
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (content != null) {
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Rounded solid color swatch with accent ring and check icon when selected. */
@Composable
fun SettingsColorSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = null,
) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 3.dp else 1.dp, ring, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier.size(size * 0.52f).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.34f),
                )
            }
        }
    }
}

/** Gradient color swatch (palette / accent picker) with accent ring and check icon. */
@Composable
fun SettingsGradientSwatch(
    brush: Brush,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = null,
) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(brush)
            .border(if (selected) 3.dp else 1.dp, ring, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier.size(size * 0.52f).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.34f),
                )
            }
        }
    }
}

/** Rounded accent dialog button for settings dialogs. */
@Composable
fun SettingsDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val shape = RCS(18.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            NovaText(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}
