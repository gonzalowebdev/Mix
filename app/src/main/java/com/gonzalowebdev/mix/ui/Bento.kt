package com.gonzalowebdev.mix.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Tarjeta de color con un marco fino por dentro (el estilo "bento" de Mix). */
@Composable
fun BentoCard(
    color: Color,
    modifier: Modifier = Modifier,
    lineColor: Color = Color(0x80000000),
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(color)) {
        Box(
            Modifier
                .matchParentSize()
                .padding(7.dp)
                .border(1.5.dp, lineColor, RoundedCornerShape(20.dp))
        )
        content()
    }
}

/** Las tres franjas retro: rojo, naranja y amarillo. */
@Composable
fun RetroStripes(modifier: Modifier = Modifier, bandHeight: androidx.compose.ui.unit.Dp = 6.dp) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(bandHeight).background(MixColors.Red))
        Box(Modifier.fillMaxWidth().height(bandHeight).background(MixColors.Orange))
        Box(Modifier.fillMaxWidth().height(bandHeight).background(MixColors.Yellow))
    }
}
