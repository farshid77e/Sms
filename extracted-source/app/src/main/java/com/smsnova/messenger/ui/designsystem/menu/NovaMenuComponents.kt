package com.smsnova.messenger.ui.designsystem.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smsnova.messenger.R
import com.smsnova.messenger.ui.designsystem.NovaText
import com.smsnova.messenger.ui.theme.LocalNova

@Composable
private fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
private fun Color.luminance(): Float = (red * 0.299f + green * 0.587f + blue * 0.114f)

@Composable
fun NovaTint.color(): Color = color(isDark())

@Composable
private fun rowHeight(): Dp = 46.dp

private val SHEET_BG = Color(0xFF14161A)
private val PILL_BG = Color(0xFF262B34)
private val PILL_PRESSED = Color(0xFF2B303A)
private val TEXT_PRIMARY = Color(0xFFF1F5F9)
private val LABEL_GRAY = Color(0xFF8A93A3)
private val DANGER = Color(0xFFFF6B6B)

@Composable
fun rememberDrawablePainter(drawable: Drawable?): Painter {
    return remember(drawable) {
        if (drawable == null) ColorPainter(Color.Transparent)
        else {
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 24
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 24
            BitmapPainter(drawable.toBitmap(w, h).asImageBitmap())
        }
    }
}

@Composable
fun safeMenuPainter(resId: Int): Painter {
    val context = LocalContext.current
    val drawable = remember(resId, context) { runCatching { AppCompatResources.getDrawable(context, resId) }.getOrNull() }
    return rememberDrawablePainter(drawable)
}

@Composable
fun NovaMenuRowView(
    item: NovaMenuItem,
    popup: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalNova.current
    val tint = item.tint.color()
    val h = rowHeight()
    val iconSize = 30.dp
    val iconGlyph = 20.dp
    val corner = 23.dp
    val hasSubmenu = item.children.isNotEmpty() || item.trailing is NovaMenuItem.Trailing.Chevron
    val expandedRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "chevronRot",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val rowModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp)
        .height(h)
        .background(if (pressed) PILL_PRESSED else PILL_BG, RoundedCornerShape(corner))
        .clip(RoundedCornerShape(corner))
        .clickable(interactionSource = interactionSource, indication = null) {
            if (item.children.isNotEmpty()) {
                onToggle()
            } else {
                onDismiss()
                item.onClick()
            }
        }
        .padding(start = 14.dp, end = 14.dp)

    Column {
        run {
            Row(
                modifier = rowModifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Icon without circle
                Icon(
                    painter = safeMenuPainter(item.icon),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                // Text on the LEFT of icon (RTL end), right-aligned
                Column(Modifier.weight(1f)) {
                    val _label = if (item.label != 0) stringResource(item.label) else (item.labelText ?: "")
                                            NovaText(
                        text = _label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (item.destructive) DANGER else TEXT_PRIMARY,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    )
                    item.subtitle?.let {
                        NovaText(
                            text = it,
                            fontSize = 12.sp,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Chevron on far LEFT (RTL end) only for submenus
                if (hasSubmenu) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painter = safeMenuPainter(R.drawable.ic_arrow_back),
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = expandedRotation },
                    )
                }
                // Value trailing
                when (item.trailing) {
                    is NovaMenuItem.Trailing.Value -> {
                        Spacer(Modifier.width(6.dp))
                        NovaText(
                            text = (item.trailing as NovaMenuItem.Trailing.Value).text,
                            fontSize = 12.sp,
                            color = tokens.textSecondary,
                        )
                    }
                    NovaMenuItem.Trailing.Check -> {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            painter = safeMenuPainter(R.drawable.novai_check),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    else -> Unit
                }
            }
        }
        if (item.children.isNotEmpty() && expanded) {
            Column(Modifier.padding(start = 12.dp, top = 6.dp)) {
                item.children.forEach { child ->
                    val childTint = child.tint.color()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(46.dp)
                            .background(PILL_BG, RoundedCornerShape(23.dp))
                            .clip(RoundedCornerShape(28.dp))
                            .clickable {
                                onDismiss()
                                child.onClick()
                            }
                            .padding(start = 14.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = safeMenuPainter(child.icon),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        val _cl = if (child.label != 0) stringResource(child.label) else (child.labelText ?: "")
                        NovaText(
                            _cl,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (child.destructive) DANGER else TEXT_PRIMARY,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                                        )
        }
        Spacer(Modifier.height(4.dp))
    }
}
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun NovaActionSheet(
    title: String,
    subtitle: String? = null,
    items: List<NovaMenuItem>,
    onDismiss: () -> Unit = {},
) {
    val tokens = LocalNova.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(SHEET_BG)
            .border(1.dp, tokens.hairline, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(bottom = 8.dp),
    ) {
        // drag handle
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(width = 32.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(tokens.textTertiary.copy(alpha = 0.5f)))
        }
        if (title.isNotBlank()) {
            NovaText(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                color = LABEL_GRAY,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Start,
            )
        }
        subtitle?.let {
            Spacer(Modifier.height(2.dp))
            NovaText(it, fontSize = 13.sp, color = tokens.textSecondary, modifier = Modifier.padding(horizontal = 20.dp))
        }
        if (title.isNotBlank() || subtitle != null) Spacer(Modifier.height(8.dp))
        var expandedId by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (0.88f * 800).dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            var seenDanger = false
            items.forEachIndexed { index, item ->
                if (item.destructive && !seenDanger && items.any { !it.destructive }) {
                    seenDanger = true
                    Spacer(Modifier.height(6.dp))
                } else if (item.destructive) {
                    seenDanger = true
                }
                NovaMenuRowView(
                    item = item,
                    popup = false,
                    expanded = expandedId == item.id,
                    onToggle = { expandedId = if (expandedId == item.id) null else item.id },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
fun NovaPopupMenu(
    anchor: androidx.compose.ui.geometry.Rect,
    items: List<NovaMenuItem>,
    onDismiss: () -> Unit = {},
) {
    val tokens = LocalNova.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .width(280.dp)
            .clip(shape)
            .background(SHEET_BG)
            .border(1.dp, tokens.hairline, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        var expandedId by remember { mutableStateOf<String?>(null) }
        items.take(10).forEach { item ->
            NovaMenuRowView(
                item = item,
                popup = true,
                expanded = expandedId == item.id,
                onToggle = { expandedId = if (expandedId == item.id) null else item.id },
                onDismiss = onDismiss,
            )
        }
        if (items.size > 10) {
            NovaText("…", color = tokens.textSecondary, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
fun NovaChoiceSheet(
    title: String,
    options: List<NovaMenuItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit = {},
) {
    NovaActionSheet(
        title = title,
        items = options.map { item ->
            item.copy(
                trailing = if (item.id == selectedId) NovaMenuItem.Trailing.Check else item.trailing,
                onClick = {
                    onDismiss()
                    onSelect(item.id)
                },
            )
        },
        onDismiss = onDismiss,
    )
}

@Composable
fun NovaChoiceSheet(
    title: String,
    options: List<String>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title.isNotBlank()) {
            NovaText(title, fontSize = 13.sp, fontWeight = FontWeight.Normal, color = LABEL_GRAY, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        options.forEachIndexed { index, label ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 0.dp)
                    .height(46.dp)
                    .background(if (index == selectedId) PILL_PRESSED else PILL_BG, RoundedCornerShape(23.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .clickable {
                        onDismiss()
                        onSelect(index)
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NovaText(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TEXT_PRIMARY, modifier = Modifier.weight(1f))
                if (index == selectedId) {
                    Icon(
                        painter = safeMenuPainter(R.drawable.novai_check),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun NovaConfirmDialog(
    title: String,
    body: String? = null,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit = {},
    cancelLabel: String = "لغو",
) {
    val tokens = LocalNova.current
    Column(
        modifier = Modifier
            .widthIn(min = 280.dp, max = 340.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(SHEET_BG)
            .border(1.dp, tokens.hairline, RoundedCornerShape(28.dp))
            .padding(24.dp),
    ) {
        NovaText(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TEXT_PRIMARY)
        body?.let {
            Spacer(Modifier.height(10.dp))
            NovaText(it, fontSize = 14.sp, color = tokens.textSecondary)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfaceHigh)
                    .clickable { onDismiss() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) { NovaText(cancelLabel, color = tokens.textSecondary) }
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (destructive) DANGER else tokens.accent1)
                    .clickable { onDismiss(); onConfirm() }
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            ) { NovaText(confirmLabel, color = Color.White, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun NovaMessageSheet(
    onDismiss: () -> Unit = {},
    items: List<NovaMenuItem>,
) {
    Column(Modifier.fillMaxWidth().background(SHEET_BG)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("👍", "❤️", "😂", "🔥", "😮", "😢").forEach { e ->
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(LocalNova.current.surfaceHigh)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) { NovaText(e, fontSize = 20.sp) }
            }
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(LocalNova.current.surfaceHigh),
                contentAlignment = Alignment.Center,
            ) { NovaText("+", fontSize = 20.sp) }
        }
        Spacer(Modifier.height(4.dp))
        NovaActionSheet(title = "", items = items, onDismiss = onDismiss)
    }
}