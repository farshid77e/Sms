package com.smsnova.messenger.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PinDots(count: Int, filled: Int, modifier: Modifier = Modifier) {
    val tokens = com.smsnova.messenger.ui.theme.LocalNova.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(count.coerceIn(4, 8)) { i ->
            Box(
                Modifier
                    .size(if (filled > i) 16.dp else 14.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < filled) androidx.compose.ui.graphics.Brush.linearGradient(listOf(tokens.accent1, tokens.accent2))
                        else androidx.compose.ui.graphics.SolidColor(tokens.hairline)
                    ),
            )
        }
    }
}

@Composable
fun PinKeypad(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf(' ', '0', '⌫'),
    )
    val tokens = com.smsnova.messenger.ui.theme.LocalNova.current
    Column(modifier = modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Numbers always read left-to-right (1 2 3 / 4 5 6 / ...), even in RTL languages.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
        ) {
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                row.forEach { d ->
                    if (d == ' ') {
                        Spacer(Modifier.size(76.dp))
                    } else {
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(if (d == '⌫') Color.Transparent else tokens.surfaceHigh)
                                .clickable(enabled = enabled) {
                                    if (d == '⌫') onDelete() else onDigit(d)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = d.toString(),
                                fontSize = if (d == '⌫') 24.sp else 26.sp,
                                fontWeight = FontWeight.Medium,
                                color = tokens.textPrimary,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
