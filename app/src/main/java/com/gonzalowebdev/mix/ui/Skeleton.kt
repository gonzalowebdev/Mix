package com.gonzalowebdev.mix.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Un solo brillo que recorre todos los bloques (barato: se lee recién al dibujar). */
@Composable
fun rememberShimmerPhase(): State<Float> {
    val t = rememberInfiniteTransition(label = "skeleton")
    return t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "skeletonPhase"
    )
}

/** Bloque gris con un brillo que pasa, para mostrar mientras carga. */
fun Modifier.skeleton(phase: State<Float>, shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    this.clip(shape).drawBehind {
        drawRect(Color(0xFF151515))
        val w = size.width.coerceAtLeast(1f)
        val x = (phase.value * 3f - 1f) * w
        drawRect(
            Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0x22FFFFFF), Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + w, size.height * 0.4f)
            )
        )
    }

/** Solo aparece si la carga tarda un poco: así no parpadea cuando es instantánea. */
@Composable
fun DelayedSkeleton(delayMs: Long = 150L, content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        show = true
    }
    if (show) content()
}

/** El feed mientras carga: tarjeta de bienvenida, pastillas y fotos de distintas alturas. */
@Composable
fun FeedSkeleton() {
    val phase = rememberShimmerPhase()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val colW = (maxWidth - 14.dp * 2 - 8.dp) / 2
        val left = listOf(1.2f, 0.8f, 1.1f, 1.4f)
        val right = listOf(0.85f, 1.35f, 0.9f, 1.2f)
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Spacer12()
            Row(Modifier.fillMaxWidth().height(118.dp).skeleton(phase, RoundedCornerShape(26.dp))) {}
            Spacer12()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.size(44.dp).skeleton(phase, CircleShape)) {}
                repeat(3) { Row(Modifier.width(104.dp).height(44.dp).skeleton(phase, RoundedCornerShape(50))) {} }
            }
            Spacer12()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.width(colW), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    left.forEach { Row(Modifier.fillMaxWidth().height(colW * it).skeleton(phase)) {} }
                }
                Column(Modifier.width(colW), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    right.forEach { Row(Modifier.fillMaxWidth().height(colW * it).skeleton(phase)) {} }
                }
            }
        }
    }
}

@Composable
private fun Spacer12() {
    androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
}

/** Tarjetas de carpetas (o listas) mientras carga. */
@Composable
fun CardsSkeleton(columns: Int = 2, cardHeight: Dp = 170.dp, rows: Int = 4) {
    val phase = rememberShimmerPhase()
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(columns) {
                    Row(Modifier.weight(1f).height(cardHeight).skeleton(phase, RoundedCornerShape(26.dp))) {}
                }
            }
        }
    }
}
