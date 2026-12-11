package com.beatlab.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.beatlab.app.R

/** Tokens from docs/DESIGN.md. */
object BL {
    val Bg = Color(0xFF0E0F13)
    val Surface = Color(0xFF181A21)
    val SurfaceVariant = Color(0xFF23262F)
    val SurfaceDim = Color(0xFF121318)
    val Cell = Color(0xFF1C1E25)
    val CellBeat = Color(0xFF262932)
    val Outline = Color(0xFF262932)
    val OutlineStrong = Color(0xFF33363F)
    val Text = Color(0xFFF2F3F5)
    val Muted = Color(0xFF9AA0AE)
    val Disabled = Color(0xFF6B7080)
    val Lime = Color(0xFFC6F432)
    val OnLime = Color(0xFF0E0F13)
    val Orange = Color(0xFFFF6A3D)
    val Gold = Color(0xFFFFC94D)
    val Sky = Color(0xFF7FD4FF)
    val Purple = Color(0xFFB79CFF)
    val GoldDim = Color(0xFF2A2416)

    /** Colour per sound id (pads, dots). */
    val SoundColors = listOf(Lime, Orange, Sky, Sky, Orange, Orange, Lime, Lime, Purple, Purple, Sky, Sky, Gold, Gold, Purple, Gold)
    /** Pattern A, B, C colours. */
    val PatternColors = listOf(Lime, Sky, Gold)
}

val NumberFont = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, color = BL.Text),
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = BL.Text),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text),
    bodyLarge = TextStyle(fontSize = 15.sp, color = BL.Text),
    bodyMedium = TextStyle(fontSize = 13.sp, color = BL.Text),
    bodySmall = TextStyle(fontSize = 12.sp, color = BL.Muted),
    labelSmall = TextStyle(fontSize = 11.sp, color = BL.Muted),
)

@Composable
fun BeatlabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = BL.Lime, onPrimary = BL.OnLime, background = BL.Bg, onBackground = BL.Text,
            surface = BL.Surface, onSurface = BL.Text, surfaceVariant = BL.SurfaceVariant, outline = BL.Outline,
            secondary = BL.Orange, tertiary = BL.Gold, error = BL.Orange,
        ),
        typography = AppTypography,
        content = content,
    )
}
