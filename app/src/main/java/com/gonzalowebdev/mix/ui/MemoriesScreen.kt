package com.gonzalowebdev.mix.ui

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import java.util.Locale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gonzalowebdev.mix.data.Memory
import com.gonzalowebdev.mix.data.MemoryKind
import java.time.LocalTime

/** Saludo según la hora del día, separado en saludo y nombre. */
fun greetingParts(name: String): Pair<String, String> {
    val hour = LocalTime.now().hour
    val salute = when (hour) {
        in 5..11 -> "Buen día"
        in 12..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    return if (name.isBlank()) salute to "" else "$salute," to name
}

fun greeting(name: String): String {
    val (a, b) = greetingParts(name)
    return if (b.isBlank()) a else "$a $b"
}

private fun iconFor(m: Memory): ImageVector = when (m.kind) {
    MemoryKind.DAILY -> MixIcons.Logo
    MemoryKind.THEME -> when (m.id) {
        "mix1" -> MixIcons.Sun
        "mix2" -> MixIcons.Layers
        else -> MixIcons.Bolt
    }
    MemoryKind.LUCKY -> MixIcons.Dice
    MemoryKind.OLD_IMAGES -> MixIcons.Image
    MemoryKind.OLD_VIDEOS -> MixIcons.Videocam
    MemoryKind.RECENT_PLAYED -> MixIcons.History
    MemoryKind.RECENT_ADDED -> MixIcons.AddPhoto
}

private class PillStyle(val bg: Color, val fg: Color, val outline: Boolean)

private fun styleFor(m: Memory): PillStyle = when (m.kind) {
    MemoryKind.DAILY -> PillStyle(MixColors.Cream, MixColors.Blue, false)
    MemoryKind.THEME -> when (m.id) {
        "mix1" -> PillStyle(MixColors.Red, MixColors.Ink, false)
        "mix2" -> PillStyle(MixColors.Orange, MixColors.Ink, false)
        else -> PillStyle(MixColors.Yellow, MixColors.Ink, false)
    }
    MemoryKind.OLD_IMAGES, MemoryKind.OLD_VIDEOS -> PillStyle(MixColors.Blue, MixColors.Cream, false)
    else -> PillStyle(Color.Transparent, MixColors.Cream, true)
}

/** Pastilla de un recuerdo. La primera (el mix del día) es redonda y solo lleva la M de Mix. */
@Composable
fun MemoryPill(memory: Memory, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(120), label = "pill")
    val st = styleFor(memory)
    val round = memory.kind == MemoryKind.DAILY
    val shape = if (round) CircleShape else RoundedCornerShape(50)
    if (round) {
        // El mix del día lleva el ícono de Mix
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        ) { MixMarkBadge(46.dp) }
        return
    }
    Row(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(st.bg)
            .then(if (st.outline) Modifier.border(1.5.dp, st.fg, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .then(if (round) Modifier.size(44.dp) else Modifier.height(44.dp).padding(horizontal = 15.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (round) {
            Text("M", fontFamily = MixFonts.Display, fontSize = 19.sp, color = st.fg)
        } else {
            Icon(imageVector = iconFor(memory), contentDescription = null, tint = st.fg, modifier = Modifier.size(18.dp))
            Text(
                text = memory.title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = st.fg,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** Tarjeta de bienvenida: saludo, cifras de la biblioteca y las franjas retro. */
@Composable
fun GreetingCard(vm: MixViewModel) {
    // Las cifras son las del feed (lo que ves), no las de todo el teléfono
    val total = vm.visible.size
    val videos = remember(vm.visible) { vm.visible.count { it.isVideo } }
    val favs = remember(vm.visible, vm.favorites) { vm.visible.count { it.key in vm.favorites } }
    val (salute, name) = greetingParts(vm.prefs.userName)
    val fmt = { n: Int -> "%,d".format(Locale("es", "AR"), n) }
    val line = MixColors.Cream.copy(alpha = 0.7f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MixColors.Blue)
    ) {
        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 13.dp)) {
            Column {
                Text(
                    salute.uppercase(),
                    fontFamily = MixFonts.Display, fontSize = 20.sp, lineHeight = 20.sp, letterSpacing = (-0.6).sp,
                    color = MixColors.Cream
                )
                if (name.isNotBlank()) {
                    Text(
                        name.uppercase(),
                        fontFamily = MixFonts.Display, fontSize = 20.sp, lineHeight = 20.sp, letterSpacing = (-0.6).sp,
                        color = MixColors.Yellow
                    )
                }
            }
            Icon(
                MixIcons.ArrowUpRight,
                contentDescription = null,
                tint = MixColors.Cream,
                modifier = Modifier.align(Alignment.TopEnd).size(34.dp)
            )
        }
        Row(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 11.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .border(1.5.dp, line, RoundedCornerShape(12.dp))
        ) {
            Column(Modifier.weight(1f).padding(horizontal = 9.dp, vertical = 5.dp)) {
                Text("ARCHIVOS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = MixColors.Cream)
                Text(fmt(total), fontFamily = MixFonts.Strong, fontSize = 15.sp, color = MixColors.Cream)
            }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(line))
            Column(Modifier.weight(1f).padding(horizontal = 9.dp, vertical = 5.dp)) {
                Text("VIDEOS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = MixColors.Cream)
                Text(fmt(videos), fontFamily = MixFonts.Strong, fontSize = 15.sp, color = MixColors.Cream)
            }
            Box(Modifier.width(1.5.dp).fillMaxHeight().background(line))
            Row(
                Modifier.width(72.dp).fillMaxHeight().padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val t = total.coerceAtLeast(1).toFloat()
                listOf(
                    (total - videos) / t to MixColors.Red,
                    videos / t to MixColors.Orange,
                    (favs / t).coerceAtMost(1f) to MixColors.Yellow
                ).forEach { (frac, color) ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(MixColors.Cream.copy(alpha = 0.2f))
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(frac.coerceIn(0.04f, 1f))
                                .background(color)
                        )
                    }
                }
            }
        }
        RetroStripes(bandHeight = 5.dp)
    }
}

/** Saludo + fila de pastillas (arriba del feed de Inicio). */
@Composable
fun MemoryPills(vm: MixViewModel, memories: List<Memory>, onPlay: () -> Unit) {
    LaunchedEffect(Unit) { vm.rebuildMemories() }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        GreetingCard(vm)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(memories, key = { it.id }) { m ->
                MemoryPill(m) {
                    vm.playMemory(m)
                    onPlay()
                }
            }
        }
    }
}
