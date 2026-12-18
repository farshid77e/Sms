@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
package com.smsnova.messenger.ui.theme

import com.smsnova.messenger.ui.designsystem.NovaText

import androidx.compose.ui.text.ExperimentalTextApi

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.smsnova.messenger.R

private val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.vazirmatn, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.vazirmatn, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.vazirmatn, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

@OptIn(ExperimentalTextApi::class)
fun fontFamilyFor(index: Int): FontFamily = when (index) {
    1 -> FontFamily(Font(R.font.sahel))
    2 -> FontFamily(Font(R.font.shabnam))
    3 -> FontFamily(Font(R.font.samim))
    4 -> FontFamily.Default
    5 -> FontFamily(Font(R.font.iransans))
    else -> VazirmatnFamily
}