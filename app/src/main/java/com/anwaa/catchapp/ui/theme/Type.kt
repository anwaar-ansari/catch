@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.anwaa.catchapp.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.anwaa.catchapp.R

private fun fraunces(weight: Float, opsz: Float = 48f, soft: Float = 60f) = Font(
    resId = R.font.fraunces,
    weight = FontWeight(weight.toInt()),
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(
        FontVariation.Setting("wght", weight),
        FontVariation.Setting("opsz", opsz),
        FontVariation.Setting("SOFT", soft),
        FontVariation.Setting("WONK", 0f),
    ),
)

private fun manrope(weight: Float) = Font(
    resId = R.font.manrope,
    weight = FontWeight(weight.toInt()),
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(
        FontVariation.Setting("wght", weight),
    ),
)

val FrauncesFamily = FontFamily(
    fraunces(480f, opsz = 40f),
    fraunces(560f, opsz = 44f),
    fraunces(640f, opsz = 56f),
    fraunces(700f, opsz = 72f),
)

val ManropeFamily = FontFamily(
    manrope(400f),
    manrope(500f),
    manrope(600f),
    manrope(700f),
    manrope(800f),
)

private val cleanPlatform = PlatformTextStyle(includeFontPadding = false)
private val trimBoth = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun base(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    family: FontFamily,
    letterSpacing: Float = 0f,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
    platformStyle = cleanPlatform,
    lineHeightStyle = trimBoth,
)

val CatchTypography = Typography(
    displayLarge = base(46, 50, FontWeight.SemiBold, FrauncesFamily, -0.6f),
    displayMedium = base(38, 43, FontWeight.SemiBold, FrauncesFamily, -0.4f),
    displaySmall = base(32, 37, FontWeight.SemiBold, FrauncesFamily, -0.3f),
    headlineLarge = base(28, 33, FontWeight.SemiBold, FrauncesFamily, -0.2f),
    headlineMedium = base(24, 29, FontWeight.SemiBold, FrauncesFamily, -0.1f),
    headlineSmall = base(21, 26, FontWeight.SemiBold, FrauncesFamily),
    titleLarge = base(19, 25, FontWeight.Bold, ManropeFamily, -0.1f),
    titleMedium = base(16, 22, FontWeight.Bold, ManropeFamily),
    titleSmall = base(14, 20, FontWeight.Bold, ManropeFamily),
    bodyLarge = base(16, 24, FontWeight.Medium, ManropeFamily),
    bodyMedium = base(14, 21, FontWeight.Medium, ManropeFamily),
    bodySmall = base(12, 18, FontWeight.Medium, ManropeFamily),
    labelLarge = base(15, 20, FontWeight.Bold, ManropeFamily, 0.1f),
    labelMedium = base(13, 18, FontWeight.Bold, ManropeFamily, 0.2f),
    labelSmall = base(11, 16, FontWeight.Bold, ManropeFamily, 0.4f),
)

val CatchSerif = FrauncesFamily
val CatchSans = ManropeFamily
