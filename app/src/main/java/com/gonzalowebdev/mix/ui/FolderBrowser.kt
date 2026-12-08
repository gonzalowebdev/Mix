package com.gonzalowebdev.mix.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gonzalowebdev.mix.data.MediaFile
import com.gonzalowebdev.mix.data.MediaThumb

@Composable
internal fun Thumb(file: MediaFile, size: Int, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(file.key, size) {
        ImageRequest.Builder(context).data(MediaThumb(file.uri, file.isVideo)).size(size).build()
    }
    AsyncImage(model = request, contentDescription = file.name, contentScale = ContentScale.Crop, modifier = modifier)
}

private class FolderStyle(val bg: Color, val fg: Color, val line: Color, val number: Color)

private fun folderStyle(i: Int): FolderStyle = when (i) {
    0 -> FolderStyle(MixColors.Red, MixColors.Ink, Color(0x80000000), MixColors.Ink)
    else -> when ((i - 1) % 5) {
        0 -> FolderStyle(MixColors.Blue, MixColors.Cream, MixColors.Cream.copy(alpha = 0.5f), MixColors.Cream)
        1 -> FolderStyle(MixColors.Cream, MixColors.Blue, MixColors.Blue.copy(alpha = 0.6f), MixColors.Blue)
        2 -> FolderStyle(MixColors.Yellow, MixColors.Ink, Color(0x80000000), MixColors.Ink)
        3 -> FolderStyle(MixColors.Graphite, MixColors.Cream, Color(0xFF333333), MixColors.Orange)
        else -> FolderStyle(MixColors.Orange, MixColors.Ink, Color(0x80000000), MixColors.Ink)
    }
}

/** Todas las carpetas del dispositivo, en tarjetas de colores; al tocar una se entra a explorarla. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderBrowserScreen(vm: MixViewModel, onOpen: (String) -> Unit) {
    val folders = vm.allFolders
    Scaffold(
        topBar = { TopAppBar(title = { Text("CARPETAS", style = MaterialTheme.typography.headlineSmall) }) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            RetroStripes()
            if (folders.isEmpty() && vm.loading) {
                DelayedSkeleton { CardsSkeleton(columns = 2, cardHeight = 170.dp, rows = 4) }
                return@Column
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = LocalNavInset.current + 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    folders,
                    key = { _, f -> f.id },
                    span = { i, _ -> if (i == 0) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
                ) { i, f ->
                    val st = folderStyle(i)
                    val big = i == 0
                    val tall = ((i - 1) / 2) % 2 == 0
                    BentoCard(
                        color = st.bg,
                        lineColor = st.line,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (big) 230.dp else if (tall) 190.dp else 150.dp)
                            .clickable { onOpen(f.id) }
                    ) {
                        Thumb(
                            f.sample, 200,
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .size(if (big) 64.dp else 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(
                            Modifier.fillMaxSize().padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                f.name.uppercase(),
                                fontFamily = MixFonts.Card,
                                fontSize = if (big) 14.sp else 11.sp,
                                color = st.fg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(if (big) 0.7f else 0.62f)
                            )
                            Column {
                                Text(
                                    "CARPETA %02d".format(i + 1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = st.fg
                                )
                                Text(
                                    f.count.toString(),
                                    fontFamily = MixFonts.Display,
                                    fontSize = if (big) 84.sp else if (tall) 50.sp else 38.sp,
                                    letterSpacing = (-3).sp,
                                    color = st.number,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Los archivos de una carpeta; al tocar uno se reproduce la carpeta desde ahí. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(vm: MixViewModel, folderId: String, onBack: () -> Unit, onPlay: () -> Unit) {
    val files = remember(vm.allMedia, folderId) {
        vm.allMedia.filter { it.folderId == folderId }.sortedByDescending { it.dateTaken }
    }
    val name = files.firstOrNull()?.folder ?: "Carpeta"
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${files.size} archivos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MixIcons.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(files, key = { it.key }, contentType = { it.isVideo }) { file ->
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            vm.playQueue(files.map { it.toQueueItem() }, files.indexOfFirst { it.key == file.key })
                            onPlay()
                        }
                ) {
                    Thumb(file, 300, Modifier.fillMaxSize())
                    if (file.isVideo) {
                        Row(
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(5.dp)
                                .background(Color(0x99000000), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(MixIcons.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(formatDuration(file.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
