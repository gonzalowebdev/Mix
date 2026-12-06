package com.gonzalowebdev.mix.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFramePercent
import com.gonzalowebdev.mix.data.PlaylistEntity
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.gonzalowebdev.mix.data.SmartList
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    vm: MixViewModel,
    onOpen: (Long) -> Unit,
    onPlay: () -> Unit
) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val previews by vm.playlistPreviews.collectAsStateWithLifecycle()
    val smartLists = vm.smartLists
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val inset = LocalNavInset.current

    var showCreate by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deleting by remember { mutableStateOf<PlaylistEntity?>(null) }
    var topMenu by remember { mutableStateOf(false) }
    var smartEditor by remember { mutableStateOf(false) }
    var smartEditing by remember { mutableStateOf<SmartList?>(null) }
    var smartDeleting by remember { mutableStateOf<SmartList?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.exportTo(uri) { ok ->
                scope.launch { snackbar.showSnackbar(if (ok) "Listas exportadas" else "No se pudo exportar") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importFrom(uri) { n ->
                scope.launch {
                    snackbar.showSnackbar(if (n >= 0) "$n listas importadas" else "El archivo no es válido")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("LISTAS", style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    Box {
                        IconButton(onClick = { topMenu = true }) {
                            Icon(MixIcons.MoreVert, contentDescription = "Más opciones")
                        }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Nueva lista inteligente") },
                                onClick = {
                                    topMenu = false
                                    smartEditing = null
                                    smartEditor = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar listas") },
                                onClick = {
                                    topMenu = false
                                    exportLauncher.launch("mix-listas.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Importar listas") },
                                onClick = {
                                    topMenu = false
                                    importLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.padding(bottom = inset)
            ) {
                Icon(MixIcons.Add, contentDescription = "Nueva lista")
            }
        }
    ) { padding ->
        if (playlists.isEmpty() && smartLists.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Todavía no hay listas.\nCreá una con el botón +\no desde la biblioteca, seleccionando archivos.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = inset + 88.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (smartLists.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { BoardHeader("LISTAS INTELIGENTES") }
                    itemsIndexed(smartLists, key = { _, it -> "smart-${it.id}" }) { idx, s ->
                        val files = vm.smartMedia(s)
                        var menu by remember { mutableStateOf(false) }
                        BoardCard(
                            index = idx,
                            title = s.name,
                            count = files.size,
                            unit = "ARCHIVOS · SE ACTUALIZA SOLA",
                            previews = files.take(4).map { it.key to it.isVideo },
                            smart = true,
                            onClick = {
                                if (files.isNotEmpty()) {
                                    vm.playSmart(s)
                                    onPlay()
                                } else {
                                    scope.launch { snackbar.showSnackbar("Esta lista no tiene archivos por ahora") }
                                }
                            },
                            menuOpen = menu,
                            onMenu = { menu = it }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar") },
                                onClick = {
                                    menu = false
                                    smartEditing = s
                                    smartEditor = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar") },
                                onClick = {
                                    menu = false
                                    smartDeleting = s
                                }
                            )
                        }
                    }
                }
                if (playlists.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { BoardHeader("MIS LISTAS") }
                    itemsIndexed(playlists, key = { _, it -> it.playlist.id }) { idx, p ->
                        var menu by remember { mutableStateOf(false) }
                        BoardCard(
                            index = idx + smartLists.size,
                            title = p.playlist.name,
                            count = p.itemCount,
                            unit = "ELEMENTOS",
                            previews = previews[p.playlist.id].orEmpty().map { it.uri to it.isVideo },
                            smart = false,
                            onClick = { onOpen(p.playlist.id) },
                            menuOpen = menu,
                            onMenu = { menu = it }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Renombrar") },
                                onClick = {
                                    menu = false
                                    renaming = p.playlist
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar") },
                                onClick = {
                                    menu = false
                                    deleting = p.playlist
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        TextInputDialog(
            title = "Nueva lista",
            confirmLabel = "Crear",
            onConfirm = { name ->
                vm.createPlaylist(name, emptyList())
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }
    renaming?.let { p ->
        TextInputDialog(
            title = "Renombrar lista",
            confirmLabel = "Guardar",
            initial = p.name,
            onConfirm = { name ->
                vm.renamePlaylist(p.id, name)
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }
    deleting?.let { p ->
        ConfirmDialog(
            title = "Eliminar lista",
            message = "¿Eliminar \"${p.name}\"? Los archivos no se borran del dispositivo.",
            confirmLabel = "Eliminar",
            onConfirm = {
                vm.deletePlaylist(p.id)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
    if (smartEditor) {
        SmartListDialog(
            initial = smartEditing,
            folders = vm.folders,
            onSave = { s ->
                vm.saveSmartList(s)
                smartEditor = false
            },
            onDismiss = { smartEditor = false }
        )
    }
    smartDeleting?.let { s ->
        ConfirmDialog(
            title = "Eliminar lista inteligente",
            message = "¿Eliminar \"${s.name}\"?",
            confirmLabel = "Eliminar",
            onConfirm = {
                vm.deleteSmartList(s.id)
                smartDeleting = null
            },
            onDismiss = { smartDeleting = null }
        )
    }
}

@Composable
private fun BoardHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MixColors.Yellow,
        modifier = Modifier.padding(top = 8.dp, start = 2.dp)
    )
}

private class BoardStyle(val bg: Color, val fg: Color, val line: Color, val number: Color)

private fun boardStyle(i: Int): BoardStyle = when (i % 5) {
    0 -> BoardStyle(MixColors.Blue, MixColors.Cream, MixColors.Cream.copy(alpha = 0.5f), MixColors.Cream)
    1 -> BoardStyle(MixColors.Red, MixColors.Ink, Color(0x80000000), MixColors.Ink)
    2 -> BoardStyle(MixColors.Cream, MixColors.Blue, MixColors.Blue.copy(alpha = 0.6f), MixColors.Blue)
    3 -> BoardStyle(MixColors.Orange, MixColors.Ink, Color(0x80000000), MixColors.Ink)
    else -> BoardStyle(MixColors.Yellow, MixColors.Ink, Color(0x80000000), MixColors.Ink)
}

/** Tarjeta de lista: nombre, cantidad en grande y una portada chica con las primeras miniaturas. */
@Composable
private fun BoardCard(
    index: Int,
    title: String,
    count: Int,
    unit: String,
    previews: List<Pair<String, Boolean>>,
    smart: Boolean,
    onClick: () -> Unit,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val st = boardStyle(index)
    BentoCard(
        color = st.bg,
        lineColor = st.line,
        modifier = Modifier.fillMaxWidth().height(176.dp).clickable(onClick = onClick)
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = title.uppercase(),
                    fontFamily = MixFonts.Card,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = st.fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 30.dp)
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (smart) {
                            Icon(
                                MixIcons.AutoAwesome,
                                contentDescription = "Lista inteligente",
                                tint = st.fg,
                                modifier = Modifier.padding(end = 4.dp).size(12.dp)
                            )
                        }
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = st.fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = count.toString(),
                        fontFamily = MixFonts.Display,
                        fontSize = 44.sp,
                        letterSpacing = (-2).sp,
                        color = st.number,
                        maxLines = 1
                    )
                }
                if (previews.isNotEmpty()) {
                    ThumbUri(
                        previews[0].first, previews[0].second, 200,
                        Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                    )
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) {
            IconButton(
                onClick = { onMenu(true) },
                modifier = Modifier.padding(8.dp).size(32.dp)
            ) {
                Icon(MixIcons.MoreVert, contentDescription = "Opciones de $title", tint = st.fg, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenu(false) }) { menuContent() }
        }
    }
}
