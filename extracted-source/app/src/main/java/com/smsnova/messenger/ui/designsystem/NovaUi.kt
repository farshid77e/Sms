@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.smsnova.messenger.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smsnova.messenger.ui.theme.Col
import com.smsnova.messenger.ui.theme.RCS
import com.smsnova.messenger.R
import com.smsnova.messenger.util.NovaDigits

/** Aurora brand gradient: violet to mint. */
val NovaBrandColors = listOf(Color(0xFF6C5CE7), Color(0xFF22D3C5))
val NovaBrandGradient = Brush.linearGradient(NovaBrandColors)

private val tileBrushes = listOf(
    listOf(Color(0xFF6C5CE7), Color(0xFF9B8CFF)),
    listOf(Color(0xFF22D3C5), Color(0xFF3B82F6)),
    listOf(Color(0xFFFF8A65), Color(0xFFFF4D8D)),
    listOf(Color(0xFFF59E0B), Color(0xFFEF4444)),
    listOf(Color(0xFF10B981), Color(0xFF22D3C5)),
    listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)),
    listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)),
)

fun tileBrush(index: Int): Brush {
    val raw = index % tileBrushes.size
    val i = if (raw < 0) raw + tileBrushes.size else raw
    return Brush.linearGradient(tileBrushes[i])
}

fun avatarBrush(seed: String): Brush {
    if (seed.isBlank()) return tileBrush(0)
    val raw = seed.hashCode() % tileBrushes.size
    val index = if (raw < 0) raw + tileBrushes.size else raw
    return tileBrush(index)
}

private fun initialsOf(name: String): String {
    val cleaned = name.trim()
    if (cleaned.isEmpty()) return ""
    if (cleaned.none { it.isLetter() }) {
        val digits = cleaned.filter { it.isDigit() }
        if (digits.isNotEmpty()) return digits.takeLast(2)
        return ""
    }
    val parts = cleaned.split(' ', '.', '-', '_', '+').filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
        parts[0].length >= 2 -> parts[0].take(2)
        else -> parts[0]
    }.uppercase()
}

/** Circular gradient avatar with the contact initials. */
@Composable
fun NovaAvatar(name: String, size: Dp = 52.dp, colorIndex: Int? = null, shape: Int = 1, address: String? = null, photoUri: String? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sizePx = with(density) { size.roundToPx() }
    val info = androidx.compose.runtime.produceState<com.smsnova.messenger.util.ContactInfo?>(null, address, photoUri) {
        value = if (photoUri != null) null else if (address != null && com.smsnova.messenger.util.AppSettings.showContactPhotos(context)) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.smsnova.messenger.util.ContactsRepository.lookup(context, address)
            }
        } else null
    }.value
    val uri = photoUri ?: info?.preferredPhotoUri
    val photo = androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, uri, info, sizePx) {
        value = if (uri != null && com.smsnova.messenger.util.AppSettings.showContactPhotos(context)) {
            if (info != null && photoUri == null) {
                com.smsnova.messenger.util.ContactsRepository.loadPhoto(context, info, sizePx)
            } else {
                com.smsnova.messenger.util.ContactsRepository.loadPhoto(context, uri, sizePx)
            }
        } else null
    }.value
    val initials = remember(name) { initialsOf(name) }
    val avatarShape = when (shape) { 0 -> CircleShape; 2 -> RoundedCornerShape(4.dp); else -> RoundedCornerShape(18.dp) }
    if (photo != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(avatarShape),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Image(
                bitmap = photo,
                contentDescription = name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    val brush = remember(name, colorIndex) {
        if (colorIndex != null) tileBrush(colorIndex) else avatarBrush(name)
    }
    if (com.smsnova.messenger.perf.PerfFlags.plainAvatars) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(avatarShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.default_avatar),
                contentDescription = name,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(size * 0.72f),
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(avatarShape)
            .background(brush),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.default_avatar),
            contentDescription = name,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.size(size * 0.72f),
        )
    }
}

/** Returns black or white depending on the luminance of [accent], for >=4.5:1 contrast. */
fun accentOnColor(accent: Color): Color {
    val lum = 0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue
    return if (lum > 0.5f) Color(0xFF1A1A1A) else Color.White
}

/** Small gradient badge for the unread counter. */
@Composable
fun UnreadBadge(count: Int) {
    val bg = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .background(bg, CircleShape)
            .size(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) NovaDigits.toPersian("99+") else NovaDigits.toPersian(count.toString()),
            color = accentOnColor(bg),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontSize = 10.sp,
                lineHeight = 10.sp,
                textAlign = TextAlign.Center,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

/** Gradient-filled round icon container. */
@Composable
fun GradientMark(modifier: Modifier = Modifier, size: Dp = 44.dp, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(NovaBrandGradient),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Rounded square icon tile with a gradient, like the colorful settings tiles. */
@Composable
fun NovaTile(
    icon: Painter,
    index: Int = 0,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(tileBrush(index)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

/** Small rounded label used above a group of cards. */
@Composable
fun NovaSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier.padding(start = 8.dp, top = 14.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Compact header with a round back button. */
@Composable
fun NovaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = onBack,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        androidx.compose.ui.res.painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.back),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** Large title block used at the top of the main screens. */
@Composable
fun NovaHeroHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    com.smsnova.messenger.perf.TrackRecompositions("InboxHeader")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                androidx.compose.ui.res.painterResource(R.drawable.ic_chat_bubble),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        actions()
    }
}

/** Rounded filter or tab pill. */
@Composable
fun NovaFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Int? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) accentOnColor(MaterialTheme.colorScheme.primary)
        else MaterialTheme.colorScheme.onSurface,
        onClick = onClick,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            if (count != null && count > 0) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = NovaDigits.toPersian(count.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** Modern tab pill for the inbox: gradient fill when selected, soft outline when not. */
@Composable
fun NovaTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Int? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .then(
                if (selected) Modifier.shadow(6.dp, shape, spotColor = MaterialTheme.colorScheme.primary)
                else Modifier
            )
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(NovaBrandGradient)
                } else {
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
            )
            if (count != null && count > 0) {
                Spacer(Modifier.width(7.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) Color.White.copy(alpha = 0.24f)
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = NovaDigits.toPersian(count.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                    )
                }
            }
        }
    }
}

/** Rounded card container. */
@Composable
fun NovaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val base = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow)
    Surface(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
        color = Color.Transparent,
        content = content,
    )
}

/** Centered placeholder used by empty lists. */
@Composable
fun NovaEmptyState(
    icon: Painter,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Small trailing chevron used by settings rows. */
@Composable
fun NovaChevron() {
    Text(
        "›",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun IconButtonBox(onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(onClick = onClick) { content() }
}

@Composable
fun NovaMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val overlay = com.smsnova.messenger.ui.designsystem.overlay.LocalOverlay.current
    val anchor = remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val overlayId = remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    androidx.compose.foundation.layout.Box(
        modifier
            .size(0.dp)
            .onGloballyPositioned { coords ->
                val bounds = coords.parentLayoutCoordinates?.boundsInRoot() ?: coords.boundsInRoot()
                if (anchor.value != bounds) anchor.value = bounds
            },
    )
    if (overlay == null) return
    androidx.compose.runtime.LaunchedEffect(expanded, anchor.value) {
        if (expanded && anchor.value != androidx.compose.ui.geometry.Rect.Zero && overlayId.value == null) {
            overlayId.value = overlay.showMenu(anchor.value, content = { content() }, onDismissRequest = onDismissRequest)
        }
        if (!expanded && overlayId.value != null) {
            overlay.dismiss(overlayId.value!!)
            overlayId.value = null
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { overlayId.value?.let { overlay.dismiss(it) }; overlayId.value = null }
    }
}

@Composable
fun NovaDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit = {},
    dismissButton: @Composable () -> Unit = {},
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.material3.MaterialTheme.shapes.large,
    content: @Composable (androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
) {
    val overlay = com.smsnova.messenger.ui.designsystem.overlay.LocalOverlay.current ?: return
    val overlayId = remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        overlayId.value = overlay.showDialog(onDismissRequest = onDismissRequest) { dismiss ->
            androidx.compose.foundation.layout.Column {
                title?.invoke()
                if (text != null) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    text()
                }
                if (content != null) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    androidx.compose.foundation.layout.Column(content = content)
                }
                androidx.compose.foundation.layout.Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.clickable { dismiss() }) { dismissButton() }
                    Box(Modifier.clickable { dismiss() }) { confirmButton() }
                }
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { overlayId.value?.let { overlay.dismiss(it) }; overlayId.value = null }
    }
}

@Composable
fun NovaSheet(
    onDismissRequest: () -> Unit,
    containerColor: androidx.compose.ui.graphics.Color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
    shape: androidx.compose.ui.graphics.Shape? = null,
    dragHandle: (@Composable () -> Unit)? = null,
    title: String? = null,
    footer: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    val overlay = com.smsnova.messenger.ui.designsystem.overlay.LocalOverlay.current ?: return
    val overlayId = remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        overlayId.value = overlay.showSheet(
            title = title,
            footer = footer,
            onDismissRequest = onDismissRequest,
            content = content,
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { overlayId.value?.let { overlay.dismiss(it) }; overlayId.value = null }
    }
}

/** Single-choice sheet used by every settings dropdown. */
@Composable
fun NovaChoiceSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    NovaSheet(onDismissRequest = onDismiss, title = title) { dismiss ->
        androidx.compose.foundation.layout.Column(Modifier.padding(bottom = 12.dp)) {
            options.forEachIndexed { index, label ->
                NovaMenuItem(
                    text = {
                        NovaText(
                            label,
                            fontSize = 15.sp,
                            fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (index == selectedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (index == selectedIndex) {
                        {
                            Icon(
                                androidx.compose.ui.res.painterResource(R.drawable.ic_done),
                                contentDescription = stringResource(R.string.selected),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else null,
                    onClick = {
                        dismiss()
                        onSelect(index)
                    },
                )
            }
        }
    }
}

/** Capsule menu row used by every NovaMenu. */
@Composable
fun NovaMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(46.dp)
            .background(if (pressed) Color(0xFF2B303A) else Color(0xFF1F232B), RoundedCornerShape(23.dp))
            .clip(RoundedCornerShape(28.dp))
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(Modifier.size(30.dp).clip(CircleShape).background((if (destructive) Color(0xFFFF6B6B) else MaterialTheme.colorScheme.primary).copy(alpha = 0.20f)), contentAlignment = Alignment.Center) { leadingIcon() }
            Spacer(Modifier.width(12.dp))
        }
        Box(Modifier.weight(1f)) { text() }
        if (trailingIcon != null) {
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(20.dp)) { trailingIcon() }
        }
    }
    Spacer(Modifier.height(6.dp))
}

/** Spacer used between menu groups. */
@Composable
fun NovaMenuDivider(modifier: Modifier = Modifier) {
    Spacer(modifier.height(12.dp))
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun PagerState.selectionFraction(index: Int): Float =
    (1f - kotlin.math.abs((currentPage + currentPageOffsetFraction) - index)).coerceIn(0f, 1f)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NovaTabChip(
    index: Int,
    state: PagerState,
    label: String,
    badge: String?,
    icon: Int? = null,
    onClick: () -> Unit,
) {
    val animated = !com.smsnova.messenger.perf.PerfFlags.noTabAnim
    val fraction = remember(state, index) {
        androidx.compose.runtime.derivedStateOf { state.selectionFraction(index) }
    }
    var badgePulse by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(badge) {
        if (badge == null) return@LaunchedEffect
        badgePulse = true
        kotlinx.coroutines.delay(800L)
        badgePulse = false
    }
    val badgeScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (badgePulse) 1.25f else 1f,
        animationSpec = androidx.compose.animation.core.tween(800),
        label = "badgePulse",
    )
    fun f(): Float {
        val raw = fraction.value
        return if (animated) raw else if (raw > 0.5f) 1f else 0f
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = androidx.compose.animation.core.tween(120),
        label = "tabScale",
    )
    Box(
        modifier = Modifier
            .height(36.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                androidx.compose.material3.Icon(
                    painter = androidx.compose.ui.res.painterResource(icon),
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.Unspecified,
                    modifier = Modifier.size(16.dp).graphicsLayer { alpha = 0.35f + 0.65f * f() }.clearAndSetSemantics {},
                )
            }
            Box {
                androidx.compose.material3.Text(
                    text = label,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
                    color = Col(0xFFC7D0DE.toInt()),
                    modifier = Modifier.graphicsLayer { alpha = 1f - f() },
                )
                androidx.compose.material3.Text(
                    text = label,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
                    color = accentOnColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.graphicsLayer { alpha = f() },
                )
            }
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .graphicsLayer { scaleX = badgeScale; scaleY = badgeScale },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = 1f - f() }
                            .background(Col(0xFF1B1F26.toInt())),
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = f() }
                            .background(androidx.compose.ui.graphics.Color.White),
                    )
                    Box(contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Text(
                            text = badge,
                            fontSize = 10.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = Col(0xFFCBD5E1.toInt()),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = TextStyle(
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            modifier = Modifier.graphicsLayer { alpha = 1f - f() }.align(Alignment.Center),
                            maxLines = 1,
                            softWrap = false,
                        )
                        androidx.compose.material3.Text(
                            text = badge,
                            fontSize = 10.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            color = Col(0xFF3B82F6.toInt()),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = TextStyle(
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            modifier = Modifier.graphicsLayer { alpha = f() }.align(Alignment.Center),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
