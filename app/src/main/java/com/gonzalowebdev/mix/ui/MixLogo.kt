package com.gonzalowebdev.mix.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

/**
 * Letras del logo, sacadas de la tipografía Gasoek One como trazados y centradas por su contorno real
 * (el centro del dibujo está en 0,0 y la altura es 100), así quedan bien centradas en cualquier tamaño.
 */
private object LogoPaths {
    const val M = "M47.41 -50Q56.83 -50 62.32 -47.02Q67.82 -44.03 70.49 -38.78Q73.16 -33.52 74.02 -26.61Q74.88 -19.7 75.04 -11.85V49.84L31.24 50V-8.24Q31.24 -8.71 30.69 -10.6Q30.14 -12.48 27 -12.48Q23.86 -12.48 23.31 -10.6Q22.76 -8.71 22.76 -8.24V49.84L-19 50V-8.24Q-19 -8.71 -19.54 -10.6Q-20.09 -12.48 -23.23 -12.48Q-26.37 -12.48 -26.92 -10.6Q-27.47 -8.71 -27.47 -8.24V49.84H-73.94V-13.27Q-73.94 -18.29 -73.86 -27.86Q-73.78 -37.44 -75.04 -47.49H-35.16Q-33.28 -37.6 -33.28 -27.08H-31.87Q-31.87 -33.2 -29.43 -38.38Q-27 -43.56 -21.51 -46.78Q-16.01 -50 -6.91 -50Q3.3 -50 8.95 -47.1Q14.6 -44.19 17.19 -39.01Q19.78 -33.83 20.41 -27.08H21.82Q21.82 -33.2 24.25 -38.38Q26.69 -43.56 32.34 -46.78Q37.99 -50 47.41 -50Z"
    const val M_WIDTH = 150.08f
    const val MIX = "M-26.52 -29.13Q-19.07 -29.13 -14.72 -26.77Q-10.37 -24.41 -8.26 -20.25Q-6.15 -16.09 -5.47 -10.62Q-4.78 -5.16 -4.66 1.06V49.88L-39.32 50V3.91Q-39.32 3.54 -39.75 2.05Q-40.19 0.56 -42.67 0.56Q-45.16 0.56 -45.59 2.05Q-46.02 3.54 -46.02 3.91V49.88L-79.07 50V3.91Q-79.07 3.54 -79.5 2.05Q-79.94 0.56 -82.42 0.56Q-84.91 0.56 -85.34 2.05Q-85.78 3.54 -85.78 3.91V49.88H-122.55V-0.06Q-122.55 -4.04 -122.48 -11.61Q-122.42 -19.19 -123.42 -27.14H-91.86Q-90.37 -19.32 -90.37 -10.99H-89.25Q-89.25 -15.84 -87.33 -19.94Q-85.4 -24.04 -81.06 -26.58Q-76.71 -29.13 -69.5 -29.13Q-61.43 -29.13 -56.96 -26.83Q-52.48 -24.53 -50.43 -20.43Q-48.39 -16.34 -47.89 -10.99H-46.77Q-46.77 -15.84 -44.84 -19.94Q-42.92 -24.04 -38.45 -26.58Q-33.98 -29.13 -26.52 -29.13ZM0.19 -30.5V-50H35.96V-30.5ZM35.96 49.88H0.19V-27.14H35.96ZM82.17 -3.29 84.29 -27.14H122.8L110.62 9.75L123.42 49.88H85.16L82.17 22.67H81.06L78.45 49.88H39.81L51.99 9.75L40.43 -27.14H78.45L81.06 -3.29Z"
    const val MIX_WIDTH = 246.83f
}

private val LogoCore = androidx.compose.ui.graphics.Color(0xFF0F0907)
private val LogoLetters = androidx.compose.ui.graphics.Color(0xFFF4ECD6)

/** Logo horizontal "mix": pastilla con anillo amarillo, anillo rojo y núcleo oscuro. */
@Composable
fun MixPillLogo(height: Dp, modifier: Modifier = Modifier) {
    val path = remember { PathParser().parsePathString(LogoPaths.MIX).toPath() }
    // Proporciones (sobre la altura): anillo amarillo 0,14 · rojo 0,09 · letras 0,38 de alto
    val letterH = 0.38f
    val padX = 0.24f
    val widthFactor = LogoPaths.MIX_WIDTH / 100f * letterH + 2 * padX + 2 * 0.23f
    Canvas(modifier.size(height * widthFactor, height)) {
        val h = size.height
        val w = size.width
        fun ring(inset: Float, color: androidx.compose.ui.graphics.Color) {
            val i = inset * h
            val ph = h - 2 * i
            drawRoundRect(color, Offset(i, i), Size(w - 2 * i, ph), CornerRadius(ph / 2f))
        }
        ring(0f, MixColors.Yellow)
        ring(0.14f, MixColors.Red)
        ring(0.23f, LogoCore)
        val s = h * letterH / 100f
        withTransform({
            translate(w / 2f, h / 2f)
            scale(s, s, pivot = Offset.Zero)
        }) { drawPath(path, LogoLetters) }
    }
}

/** Ícono redondo con la "m": mismos anillos que el logo. */
@Composable
fun MixMarkBadge(size: Dp, modifier: Modifier = Modifier) {
    val path = remember { PathParser().parsePathString(LogoPaths.M).toPath() }
    Canvas(modifier.size(size)) {
        val d = this.size.minDimension
        val c = Offset(d / 2f, d / 2f)
        drawCircle(MixColors.Yellow, radius = d / 2f, center = c)
        drawCircle(MixColors.Red, radius = d / 2f - 0.10f * d, center = c)
        drawCircle(LogoCore, radius = d / 2f - 0.19f * d, center = c)
        val targetW = 0.52f * d
        val s = targetW / LogoPaths.M_WIDTH
        withTransform({
            translate(c.x, c.y)
            scale(s, s, pivot = Offset.Zero)
        }) { drawPath(path, LogoLetters) }
    }
}
