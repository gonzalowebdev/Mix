package com.gonzalowebdev.mix.ui

import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gonzalowebdev.mix.data.MediaFile
import com.gonzalowebdev.mix.data.MediaThumb
import com.gonzalowebdev.mix.data.Memory
import com.gonzalowebdev.mix.data.MemoryKind
import com.gonzalowebdev.mix.data.PlaylistWithCount
import com.gonzalowebdev.mix.data.PreviewRow
import java.time.LocalDate
import kotlin.random.Random

/** Una sugerencia que aparece entre las fotos del feed: un mix, una lista o una lista inteligente. */
class Promo(
    val id: String,
    val label: String,
    val title: String,
    val thumbs: List<Pair<String, Boolean>>,
    val onPlay: () -> Unit
)

/** Una aparición de una sugerencia en el feed, antes del archivo número [at]. */
class PromoSlot(val key: String, val at: Int, val promo: Promo, val colorIndex: Int)

private const val FIRST_PROMO_AT = 12
private const val PROMO_EVERY = 30

/**
 * Arma las sugerencias del feed: mezcla mixes, listas y listas inteligentes (en un orden que
 * cambia cada día) y las reparte a lo largo del feed para que no queden olvidadas arriba.
 */
fun buildPromoSlots(
    vm: MixViewModel,
    memories: List<Memory>,
    playlists: List<PlaylistWithCount>,
    previews: Map<Long, List<PreviewRow>>,
    visibleSize: Int,
    enabled: Boolean,
    onPlay: () -> Unit
): List<PromoSlot> {
    if (!enabled || visibleSize < FIRST_PROMO_AT + 6) return emptyList()
    val rnd = Random(LocalDate.now().toEpochDay())

    val mems = memories.map { m ->
        val kind = when (m.kind) {
            MemoryKind.THEME, MemoryKind.DAILY -> "MIX"
            else -> "RECUERDO"
        }
        Promo(
            id = "m-${m.id}",
            label = "$kind · ${m.files.size} ARCHIVOS",
            title = if (m.kind == MemoryKind.THEME) "${m.title} · ${m.subtitle}" else m.title,
            thumbs = m.files.take(3).map { it.key to it.isVideo },
            onPlay = {
                vm.playMemory(m)
                onPlay()
            }
        )
    }
    val lists = playlists.filter { it.itemCount > 0 }.map { p ->
        Promo(
            id = "l-${p.playlist.id}",
            label = "LISTA · ${p.itemCount} ELEMENTOS",
            title = p.playlist.name,
            thumbs = previews[p.playlist.id].orEmpty().take(3).map { it.uri to it.isVideo },
            onPlay = { vm.playPlaylist(p.playlist.id) { onPlay() } }
        )
    }
    val smart = vm.smartLists.mapNotNull { s ->
        val files = vm.smartMedia(s)
        if (files.isEmpty()) null else Promo(
            id = "s-${s.id}",
            label = "INTELIGENTE · ${files.size} ARCHIVOS",
            title = s.name,
            thumbs = files.take(3).map { it.key to it.isVideo },
            onPlay = {
                vm.playSmart(s)
                onPlay()
            }
        )
    }

    // Se alternan: mix, lista, lista inteligente, mix, lista…
    val groups = listOf(mems.shuffled(rnd), lists.shuffled(rnd), smart.shuffled(rnd)).filter { it.isNotEmpty() }
    if (groups.isEmpty()) return emptyList()
    val mixed = ArrayList<Promo>()
    var round = 0
    while (mixed.size < groups.sumOf { it.size }) {
        for (g in groups) if (round < g.size) mixed += g[round]
        round++
    }

    val count = ((visibleSize - FIRST_PROMO_AT) / PROMO_EVERY + 1).coerceAtMost(60)
    return List(count) { k ->
        PromoSlot(
            key = "promo:${mixed[k % mixed.size].id}:$k",
            at = FIRST_PROMO_AT + k * PROMO_EVERY,
            promo = mixed[k % mixed.size],
            colorIndex = k
        )
    }
}

/** El feed con las sugerencias intercaladas (grilla de mosaico). */
fun LazyStaggeredGridScope.feedItems(
    visible: List<MediaFile>,
    promos: List<PromoSlot>,
    itemContent: @Composable (MediaFile) -> Unit,
    promoContent: @Composable (PromoSlot) -> Unit
) {
    var start = 0
    for (slot in promos) {
        val at = slot.at.coerceIn(start, visible.size)
        if (at > start) {
            items(visible.subList(start, at), key = { it.key }, contentType = { it.isVideo }) { itemContent(it) }
        }
        item(key = slot.key, span = StaggeredGridItemSpan.FullLine, contentType = "promo") { promoContent(slot) }
        start = at
    }
    if (start < visible.size) {
        items(visible.subList(start, visible.size), key = { it.key }, contentType = { it.isVideo }) { itemContent(it) }
    }
}

/** El feed con las sugerencias intercaladas (grilla cuadrada). */
fun LazyGridScope.feedItems(
    visible: List<MediaFile>,
    promos: List<PromoSlot>,
    itemContent: @Composable (MediaFile) -> Unit,
    promoContent: @Composable (PromoSlot) -> Unit
) {
    var start = 0
    for (slot in promos) {
        val at = slot.at.coerceIn(start, visible.size)
        if (at > start) {
            items(visible.subList(start, at), key = { it.key }, contentType = { it.isVideo }) { itemContent(it) }
        }
        item(key = slot.key, span = { GridItemSpan(maxLineSpan) }, contentType = "promo") { promoContent(slot) }
        start = at
    }
    if (start < visible.size) {
        items(visible.subList(start, visible.size), key = { it.key }, contentType = { it.isVideo }) { itemContent(it) }
    }
}

private class PromoStyle(val bg: Color, val fg: Color, val line: Color)

private fun promoStyle(i: Int): PromoStyle = when (i % 5) {
    0 -> PromoStyle(MixColors.Blue, MixColors.Cream, MixColors.Cream.copy(alpha = 0.5f))
    1 -> PromoStyle(MixColors.Red, MixColors.Ink, Color(0x80000000))
    2 -> PromoStyle(MixColors.Cream, MixColors.Blue, MixColors.Blue.copy(alpha = 0.6f))
    3 -> PromoStyle(MixColors.Orange, MixColors.Ink, Color(0x80000000))
    else -> PromoStyle(MixColors.Yellow, MixColors.Ink, Color(0x80000000))
}

@Composable
internal fun ThumbUri(uri: String, isVideo: Boolean, size: Int, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(uri, size) {
        ImageRequest.Builder(context).data(MediaThumb(Uri.parse(uri), isVideo)).size(size).build()
    }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}

/** Tarjeta de sugerencia: al tocarla se reproduce. */
@Composable
fun PromoCard(slot: PromoSlot) {
    val st = promoStyle(slot.colorIndex)
    val p = slot.promo
    BentoCard(
        color = st.bg,
        lineColor = st.line,
        modifier = Modifier.fillMaxWidth().height(132.dp).clickable { p.onPlay() }
    ) {
        Row(Modifier.fillMaxSize().padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 12.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(p.label, style = MaterialTheme.typography.labelSmall, color = st.fg, maxLines = 1)
                Text(
                    p.title.uppercase(),
                    fontFamily = MixFonts.Card,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = st.fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(st.fg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(MixIcons.PlayArrow, contentDescription = "Reproducir", tint = st.bg, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        "REPRODUCIR",
                        style = MaterialTheme.typography.labelSmall,
                        color = st.fg,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            Box(Modifier.width(118.dp).fillMaxHeight()) {
                p.thumbs.forEachIndexed { i, (uri, video) ->
                    ThumbUri(
                        uri, video, 220,
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (i * 27).dp, y = (if (i % 2 == 0) -8 else 8).dp)
                            .graphicsLayer { rotationZ = (i - 1) * 5f }
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(2.dp, st.bg, RoundedCornerShape(16.dp))
                    )
                }
            }
        }
    }
}
