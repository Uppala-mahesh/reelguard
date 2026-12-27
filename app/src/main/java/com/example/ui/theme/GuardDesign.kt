package com.example.ui.theme

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.*
import com.example.R
import com.example.data.GuardAppearance
import com.example.data.VesperMood

data class GuardPalette(
    val background: Color, val surface: Color, val lifted: Color, val line: Color,
    val text: Color, val muted: Color, val faint: Color, val accent: Color,
    val warning: Color, val success: Color, val segments: List<Color>,
    val display: FontFamily, val appearance: GuardAppearance,
)
val GuardSans = FontFamily(Font(R.font.manrope_regular), Font(R.font.manrope_bold, FontWeight.Bold))
val GuardMono = FontFamily(Font(R.font.dm_mono))
private val TraceryPalette = GuardPalette(
    Color(0xFF172B26),Color(0xFF203A32),Color(0xFF29473B),Color(0xFF486155),
    Color(0xFFF0E9D6),Color(0xFFC2CCBC),Color(0xFFA4B3A4),Color(0xFFD5B879),
    Color(0xFFF0AC9B),Color(0xFFC1D5AE),
    listOf(Color(0xFFD0B679),Color(0xFF93AB8E),Color(0xFFC19789),Color(0xFF8BACAA),Color(0xFFB5AE87)),
    FontFamily(Font(R.font.cormorant)), GuardAppearance.TRACERY
)
private val NocturnePalette = GuardPalette(
    Color(0xFF131414),Color(0xFF1B1C1C),Color(0xFF232423),Color(0xFF454742),
    Color(0xFFEEEAE2),Color(0xFFB7B8AF),Color(0xFFA0A29A),Color(0xFFD2BA89),
    Color(0xFFD99B8C),Color(0xFFC5D1BD),
    listOf(Color(0xFFD2BA89),Color(0xFFB3B9B0),Color(0xFF8D968A),Color(0xFF7E827B),Color(0xFF6B7069)),
    FontFamily(Font(R.font.bodoni)), GuardAppearance.NOCTURNE
)
fun guardPalette(appearance: GuardAppearance): GuardPalette =
    if (appearance == GuardAppearance.NOCTURNE) NocturnePalette else TraceryPalette
val LocalGuardPalette = staticCompositionLocalOf { TraceryPalette }

fun vesperAsset(appearance: GuardAppearance, mood: VesperMood): Int =
    if (appearance == GuardAppearance.TRACERY) when (mood) {
        VesperMood.CALM -> R.drawable.vesper_tracery_calm
        VesperMood.NEAR -> R.drawable.vesper_tracery_near
        VesperMood.LAST -> R.drawable.vesper_tracery_last
        VesperMood.LIMIT -> R.drawable.vesper_tracery_limit
        VesperMood.PAUSED -> R.drawable.vesper_tracery_paused
    } else when (mood) {
        VesperMood.CALM -> R.drawable.vesper_nocturne_calm
        VesperMood.NEAR -> R.drawable.vesper_nocturne_near
        VesperMood.LAST -> R.drawable.vesper_nocturne_last
        VesperMood.LIMIT -> R.drawable.vesper_nocturne_limit
        VesperMood.PAUSED -> R.drawable.vesper_nocturne_paused
    }

@Composable fun GuardTheme(appearance: GuardAppearance, content: @Composable () -> Unit) {
    val p = guardPalette(appearance)
    val typography = androidx.compose.material3.Typography(
        titleLarge = androidx.compose.ui.text.TextStyle(fontFamily = p.display),
        bodyMedium = androidx.compose.ui.text.TextStyle(fontFamily = GuardSans),
        bodyLarge = androidx.compose.ui.text.TextStyle(fontFamily = GuardSans),
        labelLarge = androidx.compose.ui.text.TextStyle(fontFamily = GuardSans, fontWeight = FontWeight.Bold)
    )
    CompositionLocalProvider(LocalGuardPalette provides p) {
        androidx.compose.material3.MaterialTheme(
            colorScheme = androidx.compose.material3.darkColorScheme(
                primary = p.accent, onPrimary = p.background, secondary = p.success,
                background = p.background, onBackground = p.text, surface = p.surface,
                onSurface = p.text, surfaceVariant = p.lifted, onSurfaceVariant = p.muted,
                error = p.warning, outline = p.line
            ), typography = typography, content = content
        )
    }
}
