package com.smsnova.messenger.ui.designsystem.overlay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.delay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.perf.TrackRecompositions
import com.smsnova.messenger.perf.PerfLabels
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.theme.LocalNova
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * One in-window overlay system for every menu, sheet and dialog of SMS Nova.
 * No extra Android windows are created, so every surface has the same metrics,
 * the same scrim and the same animation.
 */

/** The single source of truth for overlay metrics; the self-test compares these numbers. */
object NovaDesignMetrics {
    const val MENU_RADIUS_DP = 16
    const val MENU_ROW_HEIGHT_DP = 46
    const val MENU_MIN_WIDTH_DP = 200
    const val MENU_MAX_WIDTH_DP = 280
    const val MENU_INNER_PADDING_DP = 6
    const val MENU_LABEL_SP = 15
    const val SHEET_TOP_RADIUS_DP = 28
    const val DIALOG_RADIUS_DP = 28
    const val DIALOG_MAX_WIDTH_DP = 320
    const val SNACKBAR_RADIUS_DP = 28
    const val AURORA_BG = 0x0A0E1AL
    const val AURORA_ACCENT1 = 0x2DD4BFL
    const val AURORA_ACCENT2 = 0x7C6CFFL
    const val AURORA_SURFACE = 0x121A2BL
}

data class NovaMenuItemSpec(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val dividerBefore: Boolean = false,
    val onClick: () -> Unit,
)

data class DialogSpec(
    val title: String,
    val body: String? = null,
    val confirmLabel: String,
    val dismissLabel: String? = null,
    val destructive: Boolean = false,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit,
)

sealed interface Overlay {
    val id: Long
}

class MenuOverlay(
    override val id: Long,
    val anchor: Rect,
    val items: List<NovaMenuItemSpec>? = null,
    val content: (@Composable ColumnScope.() -> Unit)? = null,
    val onDismissRequest: (() -> Unit)? = null,
) : Overlay

class SheetOverlay(
    override val id: Long,
    val title: String? = null,
    val footer: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    val content: @Composable (dismiss: () -> Unit) -> Unit,
    val onDismissRequest: (() -> Unit)? = null,
) : Overlay

class DialogOverlay(
    override val id: Long,
    val spec: DialogSpec? = null,
    val content: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    val onDismissRequest: (() -> Unit)? = null,
) : Overlay

class CustomOverlay(
    override val id: Long,
    val content: @Composable (dismiss: () -> Unit) -> Unit,
) : Overlay

class OverlayController {
    val stack = mutableStateListOf<Overlay>()
    private var nextId = 1L

    fun nextId(): Long = nextId++

    fun showMenu(
        anchor: Rect,
        items: List<NovaMenuItemSpec>? = null,
        content: (@Composable ColumnScope.() -> Unit)? = null,
        onDismissRequest: (() -> Unit)? = null,
    ): Long {
        val id = nextId()
        stack += MenuOverlay(id, anchor, items, content, onDismissRequest)
        return id
    }

    fun showSheet(
        title: String? = null,
        footer: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
        onDismissRequest: (() -> Unit)? = null,
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ): Long {
        val id = nextId()
        stack += SheetOverlay(id, title, footer, content, onDismissRequest)
        return id
    }

    fun showDialog(spec: DialogSpec): Long {
        val id = nextId()
        stack += DialogOverlay(id, spec = spec, onDismissRequest = spec.onDismiss)
        return id
    }

    fun showDialog(
        onDismissRequest: (() -> Unit)? = null,
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ): Long {
        val id = nextId()
        stack += DialogOverlay(id, content = content, onDismissRequest = onDismissRequest)
        return id
    }

    fun showCustom(content: @Composable (dismiss: () -> Unit) -> Unit): Long {
        val id = nextId()
        stack += CustomOverlay(id, content)
        return id
    }

    fun dismiss(id: Long) {
        stack.removeAll { it.id == id }
    }

    fun dismissTop() {
        stack.removeLastOrNull()
    }

    fun dismissAll() {
        stack.clear()
    }
}

/**
 * Null when no [NovaOverlayHost] is present (for example inside the OTP window).
 * A null controller makes overlay calls a no-op instead of crashing the process.
 */
val LocalOverlay = compositionLocalOf<OverlayController?> { null }

/** True when the given overlay is the top of the stack. */
val LocalTopOverlayId = staticCompositionLocalOf<Long> { -1L }

@Composable
fun NovaOverlayHost(content: @Composable () -> Unit) {
    val controller = remember { OverlayController() }
    TrackRecompositions("NovaOverlayHost")
    CompositionLocalProvider(LocalOverlay provides controller) {
        Box(Modifier.fillMaxSize()) {
            content()
            // The overlay layer alone reads the stack, so opening a menu does
            // not recompose the page behind it.
            OverlayLayer(controller)
        }
    }
}

@Composable
private fun OverlayLayer(controller: OverlayController) {
    val stack = controller.stack
    LaunchedEffect(stack.size) {
        val top = stack.lastOrNull()
        when (top) {
            is MenuOverlay -> PerfLabels.pulse(PerfLabels.MENU_OPEN, 400L)
            is SheetOverlay -> PerfLabels.pulse(PerfLabels.SHEET_OPEN, 400L)
            is DialogOverlay -> PerfLabels.pulse(PerfLabels.DIALOG_OPEN, 400L)
            else -> Unit
        }
    }
    stack.forEach { overlay ->
        key(overlay.id) {
            CompositionLocalProvider(LocalTopOverlayId provides (stack.lastOrNull()?.id ?: -1L)) {
                RenderOverlay(overlay) {
                    when (overlay) {
                        is MenuOverlay -> overlay.onDismissRequest?.invoke()
                        is SheetOverlay -> overlay.onDismissRequest?.invoke()
                        is DialogOverlay -> overlay.onDismissRequest?.invoke()
                        is CustomOverlay -> Unit
                    }
                    controller.dismiss(overlay.id)
                }
            }
        }
    }
    BackHandler(enabled = stack.isNotEmpty()) { controller.dismissTop() }
}

@Composable
private fun RenderOverlay(overlay: Overlay, onDismiss: () -> Unit) {
    when (overlay) {
        is MenuOverlay -> MenuOverlayView(overlay, onDismiss)
        is SheetOverlay -> SheetOverlayView(overlay, onDismiss)
        is DialogOverlay -> DialogOverlayView(overlay, onDismiss)
        is CustomOverlay -> Box(Modifier.fillMaxSize()) { overlay.content(onDismiss) }
    }
}

/* ------------------------------------------------------------------ */
/* Menu                                                               */
/* ------------------------------------------------------------------ */

@Composable
private fun MenuOverlayView(overlay: MenuOverlay, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        NovaMenuSurface(overlay.anchor, onDismiss) {
            if (overlay.items != null) {
                overlay.items.forEachIndexed { index, item ->
                    if (item.dividerBefore && index > 0) NovaMenuDividerLine()
                    NovaMenuRow(
                        label = item.label,
                        destructive = item.destructive,
                        icon = item.icon,
                        onClick = {
                            onDismiss()
                            item.onClick()
                        },
                    )
                }
            } else {
                overlay.content?.invoke(this)
            }
        }
    }
}

@Composable
private fun NovaMenuSurface(
    anchor: Rect,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalNova.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val config = LocalConfiguration.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }
    val gapPx = with(density) { 8.dp.toPx() }
    val shape = RoundedCornerShape(NovaDesignMetrics.MENU_RADIUS_DP.dp)
    var cardSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    val xRaw = if (layoutDirection == LayoutDirection.Rtl) anchor.right - cardSize.width else anchor.left
    val x = xRaw.coerceIn(gapPx, (screenWidthPx - cardSize.width - gapPx).coerceAtLeast(gapPx))
    val below = anchor.bottom + gapPx
    val above = anchor.top - cardSize.height - gapPx
    val y = if (cardSize.height > 0 && below + cardSize.height > screenHeightPx - gapPx) {
        above.coerceAtLeast(gapPx)
    } else {
        below
    }
    val originX = if (layoutDirection == LayoutDirection.Rtl) 1f else 0f

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .widthIn(min = NovaDesignMetrics.MENU_MIN_WIDTH_DP.dp, max = NovaDesignMetrics.MENU_MAX_WIDTH_DP.dp)
                .heightIn(max = (config.screenHeightDp * 0.7f).dp)
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .clip(shape)
                .background(Color(0xFF14161A))
                .border(1.dp, tokens.hairline, shape)
                .onGloballyPositioned { cardSize = it.size }
                .verticalScroll(rememberScrollState())
                .padding(vertical = NovaDesignMetrics.MENU_INNER_PADDING_DP.dp),
            content = content,
        )
    }
}

@Composable
fun NovaMenuRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
) {
    val tokens = LocalNova.current
    val h = 46.dp
    val iconColor = if (destructive) Color(0xFFFF6B6B) else tokens.accent1
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(h)
            .background(if (pressed) Color(0xFF2B303A) else Color(0xFF1F232B), RoundedCornerShape(23.dp))
            .clip(RoundedCornerShape(23.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(start = 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        NovaText(
            label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (destructive) Color(0xFFFF6B6B) else Color(0xFFF2F5FA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
        )
    }
                Spacer(Modifier.height(4.dp))
}


@Composable
private fun NovaMenuDividerLine() {
                Spacer(Modifier.height(4.dp))
}

/* ------------------------------------------------------------------ */
/* Sheet                                                              */
/* ------------------------------------------------------------------ */

@Composable
private fun SheetOverlayView(overlay: SheetOverlay, onDismiss: () -> Unit) {
    val tokens = LocalNova.current
    val config = LocalConfiguration.current
    val offset = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(topStart = NovaDesignMetrics.SHEET_TOP_RADIUS_DP.dp, topEnd = NovaDesignMetrics.SHEET_TOP_RADIUS_DP.dp)
    LaunchedEffect(Unit) { offset.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
    val dragState = rememberDraggableState { delta ->
        scope.launch {
            offset.snapTo((offset.value + delta / 800f).coerceIn(0f, 1f))
            if (offset.value >= 0.22f) onDismiss()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { scope.launch { offset.animateTo(1f, tween(120)); onDismiss() } },
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = offset.value * 700f }
                .shadow(16.dp, shape)
                .clip(shape)
                .background(Color(0xFF14161A))
                .heightIn(max = (config.screenHeightDp * 0.85f).dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = dragState,
                        onDragStopped = { scope.launch { if (offset.value < 0.22f) offset.animateTo(0f) } },
                    )
                    .padding(top = 12.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 32.dp, height = 4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tokens.textTertiary.copy(alpha = 0.5f)),
                )
            }
            if (overlay.title != null) {
                NovaText(
                    overlay.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF8A93A3),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                )
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                overlay.content(onDismiss)
            }
            overlay.footer?.let { footer ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    footer(onDismiss)
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Dialog                                                             */
/* ------------------------------------------------------------------ */

@Composable
private fun DialogOverlayView(overlay: DialogOverlay, onDismiss: () -> Unit) {
    val tokens = LocalNova.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val cardWidth = minOf(maxWidth * 0.94f, NovaDesignMetrics.DIALOG_MAX_WIDTH_DP.dp)
            Box(
                Modifier
                    .width(cardWidth)
                    .shadow(12.dp, RoundedCornerShape(NovaDesignMetrics.DIALOG_RADIUS_DP.dp))
                    .clip(RoundedCornerShape(NovaDesignMetrics.DIALOG_RADIUS_DP.dp))
                    .background(tokens.surface)
                    .border(1.dp, tokens.hairline, RoundedCornerShape(28.dp))
                    .padding(24.dp),
            ) {
                val spec = overlay.spec
                if (spec != null) {
                    Column {
                        NovaText(spec.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = tokens.textPrimary)
                        if (spec.body != null) {
                            Spacer(Modifier.height(10.dp))
                            NovaText(spec.body, fontSize = 14.sp, color = tokens.textSecondary)
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        ) {
                            if (spec.dismissLabel != null) {
                                NovaText(
                                    spec.dismissLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = tokens.textSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onDismiss(); spec.onDismiss() }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (spec.destructive) tokens.debit else tokens.accent1)
                                    .clickable { onDismiss(); spec.onConfirm() }
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            ) {
                                NovaText(
                                    spec.confirmLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                } else {
                    overlay.content?.invoke(onDismiss)
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Snackbar                                                           */
/* ------------------------------------------------------------------ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaSnackbarHost(hostState: SnackbarHostState) {
    val tokens = LocalNova.current
    val data = hostState.currentSnackbarData ?: return
    LaunchedEffect(data) {
        val durationMs = when (data.visuals.duration) {
            androidx.compose.material3.SnackbarDuration.Short -> 4000L
            androidx.compose.material3.SnackbarDuration.Long -> 10000L
            else -> return@LaunchedEffect
        }
        delay(durationMs)
        data.dismiss()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .padding(16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(tokens.surfaceHigh)
                .border(1.dp, tokens.hairline, RoundedCornerShape(NovaDesignMetrics.SNACKBAR_RADIUS_DP.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaText(data.visuals.message, fontSize = 14.sp, color = tokens.textPrimary)
            data.visuals.actionLabel?.let { label ->
                Spacer(Modifier.width(12.dp))
                NovaText(
                    label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { data.performAction() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
