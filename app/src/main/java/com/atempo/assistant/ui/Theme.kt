package com.atempo.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ATEMPO design system — minimalismo VIP.
 * Inspiração: Aesop, Hermès, Linear, Arc.
 */

object Palette {
    val Bg = Color(0xFF0A0A0A)              // preto profundo
    val Surface = Color(0xFF111111)          // elevação subtil
    val SurfaceHi = Color(0xFF181818)        // elevação acima
    val Hairline = Color(0xFF1F1F1F)         // divisores muito finos
    val HairlineStrong = Color(0xFF2A2A2A)   // divisores ligeiros

    val TextHi = Color(0xFFF5F1EA)           // creme quente (off-white)
    val TextMed = Color(0xFF8A8580)          // cinza quente médio
    val TextLow = Color(0xFF4A4843)          // cinza profundo
    val TextMute = Color(0xFF2E2D2A)         // quase-bg

    val Accent = Color(0xFFD4A574)           // dourado champanhe
    val AccentSoft = Color(0x33D4A574)       // dourado a 20%

    val Live = Color(0xFF7A9477)             // verde sage
    val Idle = Color(0xFF4A4843)
    val Alert = Color(0xFFB8716E)            // terracota
}

object Type {
    // Em Android, FontFamily.Serif resolve para Noto Serif. Suficientemente elegante.
    val Display = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Light,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    )
    val Headline = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    )
    val Numeral = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Light,
        fontSize = 44.sp,
        letterSpacing = (-1).sp,
    )
    val Body = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    )
    val Small = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    )
    val Caption = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = Palette.TextMed,
    )
    val Label = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 1.6.sp,
    )
}

@Composable
fun AtempoTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Palette.Accent,
        onPrimary = Palette.Bg,
        secondary = Palette.TextHi,
        background = Palette.Bg,
        onBackground = Palette.TextHi,
        surface = Palette.Surface,
        onSurface = Palette.TextHi,
        surfaceVariant = Palette.SurfaceHi,
        outline = Palette.Hairline,
        error = Palette.Alert,
    )
    MaterialTheme(colorScheme = colors, content = content)
}

/** Divisor hairline reutilizável. */
@Composable
fun Hairline(modifier: Modifier = Modifier, strong: Boolean = false) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(if (strong) Palette.HairlineStrong else Palette.Hairline)
    )
}
