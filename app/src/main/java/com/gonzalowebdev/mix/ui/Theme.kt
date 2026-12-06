package com.gonzalowebdev.mix.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Typography
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gonzalowebdev.mix.R

/** Paleta de Mix: negro puro, azul, crema y las tres franjas retro (rojo, naranja, amarillo). */
object MixColors {
    val Black = Color(0xFF000000)
    val Graphite = Color(0xFF151515)
    val Blue = Color(0xFF1E4585)
    val Cream = Color(0xFFEAE2D3)
    val Bone = Cream
    val Red = Color(0xFFD0503F)
    val Orange = Color(0xFFE2702F)
    val Yellow = Color(0xFFF0A23B)
    val Ink = Color(0xFF101010)
}

private val MixDarkScheme = darkColorScheme(
    primary = MixColors.Yellow,
    onPrimary = MixColors.Ink,
    primaryContainer = MixColors.Yellow,
    onPrimaryContainer = MixColors.Ink,
    inversePrimary = Color(0xFFB36F12),
    secondary = MixColors.Orange,
    onSecondary = MixColors.Ink,
    secondaryContainer = MixColors.Cream,
    onSecondaryContainer = MixColors.Ink,
    tertiary = MixColors.Red,
    onTertiary = MixColors.Ink,
    tertiaryContainer = MixColors.Blue,
    onTertiaryContainer = MixColors.Cream,
    background = MixColors.Black,
    onBackground = MixColors.Cream,
    surface = MixColors.Black,
    onSurface = MixColors.Cream,
    surfaceVariant = MixColors.Graphite,
    onSurfaceVariant = Color(0xFFA8A296),
    surfaceTint = Color.Transparent,
    inverseSurface = MixColors.Cream,
    inverseOnSurface = MixColors.Ink,
    error = Color(0xFFFF7A66),
    onError = MixColors.Ink,
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF2B2B2B),
    scrim = Color.Black,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080808),
    surfaceContainer = Color(0xFF0E0E0E),
    surfaceContainerHigh = MixColors.Graphite,
    surfaceContainerHighest = Color(0xFF1C1C1C)
)

/** Tipografías: Archivo expandida (títulos y números), Space Mono (datos) y Michroma (nombres de tarjetas). */
@OptIn(ExperimentalTextApi::class)
object MixFonts {
    private fun archivo(weight: Int, width: Float) = FontFamily(
        Font(
            R.font.archivo,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width))
        )
    )

    /** Títulos y números grandes: negra y expandida. */
    val Display = archivo(900, 125f)

    /** Nombres y subtítulos: gruesa, algo expandida. */
    val Strong = archivo(800, 112f)

    /** Texto corrido. */
    val Body = archivo(500, 100f)

    /** Datos técnicos y etiquetas. */
    val Mono = FontFamily(
        Font(R.font.space_mono_regular, FontWeight.Normal),
        Font(R.font.space_mono_bold, FontWeight.Bold)
    )

    /** Nombres de tarjetas (carpetas). */
    val Card = FontFamily(Font(R.font.michroma, FontWeight.Normal))
}

private fun mixTypography(): Typography {
    val t = Typography()
    fun TextStyle.display() = copy(fontFamily = MixFonts.Display)
    fun TextStyle.strong() = copy(fontFamily = MixFonts.Strong)
    fun TextStyle.body() = copy(fontFamily = MixFonts.Body)
    fun TextStyle.mono() = copy(fontFamily = MixFonts.Mono, fontWeight = FontWeight.Bold)
    return Typography(
        displayLarge = t.displayLarge.display(),
        displayMedium = t.displayMedium.display(),
        displaySmall = t.displaySmall.display(),
        headlineLarge = t.headlineLarge.display(),
        headlineMedium = t.headlineMedium.display(),
        headlineSmall = t.headlineSmall.display().copy(fontSize = 21.sp, letterSpacing = (-0.8).sp),
        titleLarge = t.titleLarge.display().copy(fontSize = 17.sp, letterSpacing = (-0.5).sp),
        titleMedium = t.titleMedium.strong().copy(fontSize = 15.sp, letterSpacing = (-0.2).sp),
        titleSmall = t.titleSmall.strong().copy(fontSize = 13.sp, letterSpacing = (-0.1).sp),
        bodyLarge = t.bodyLarge.body().copy(fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = t.bodyMedium.body().copy(fontSize = 13.5.sp, lineHeight = 20.sp),
        bodySmall = t.bodySmall.body().copy(fontSize = 12.sp),
        labelLarge = t.labelLarge.mono().copy(fontSize = 12.sp, letterSpacing = 0.5.sp),
        labelMedium = t.labelMedium.mono().copy(fontSize = 11.sp, letterSpacing = 0.5.sp),
        labelSmall = t.labelSmall.mono().copy(fontSize = 10.sp, letterSpacing = 0.5.sp)
    )
}

/** Barra de selección: crema con texto azul, redondeada (se le aplica el modifier de abajo). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun selectionBarColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = MixColors.Cream,
    titleContentColor = MixColors.Blue,
    navigationIconContentColor = MixColors.Blue,
    actionIconContentColor = MixColors.Blue
)

private val MixShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

/** Tema propio de Mix: siempre oscuro, negro puro con azul, crema y franjas retro. */
@Composable
fun MixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MixDarkScheme,
        typography = mixTypography(),
        shapes = MixShapes,
        content = content
    )
}
