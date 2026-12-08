package com.example.murmur.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.murmur.R

/** Apple SF Pro Text font family bundled locally for crisp iOS-grade typography. */
val SfProFontFamily = FontFamily(
  Font(R.font.sf_pro_text_regular, FontWeight.Normal),
  Font(R.font.sf_pro_text_medium, FontWeight.Medium),
  Font(R.font.sf_pro_text_semibold, FontWeight.SemiBold),
  Font(R.font.sf_pro_text_bold, FontWeight.Bold),
)

val Typography = Typography(
  displaySmall = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 34.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.7).sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 26.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.45).sp,
  ),
  headlineSmall = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 21.sp,
    lineHeight = 27.sp,
    letterSpacing = (-0.3).sp,
  ),
  titleLarge = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = (-0.25).sp,
  ),
  titleMedium = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = (-0.15).sp,
  ),
  titleSmall = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 19.sp,
    letterSpacing = (-0.08).sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.1).sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.05).sp,
  ),
  labelLarge = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 18.sp,
    letterSpacing = (-0.05).sp,
  ),
  labelMedium = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = SfProFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.1.sp,
  ),
)

val LiveTranscriptStyle = TextStyle(
  fontFamily = SfProFontFamily,
  fontWeight = FontWeight.Normal,
  fontSize = 22.sp,
  lineHeight = 31.sp,
  letterSpacing = (-0.2).sp,
)

val TabularTimerStyle = TextStyle(
  fontFamily = SfProFontFamily,
  fontWeight = FontWeight.SemiBold,
  fontSize = 13.sp,
  lineHeight = 16.sp,
  fontFeatureSettings = "tnum",
)
