package com.gonzalowebdev.mix.ui

import android.graphics.Bitmap
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gonzalowebdev.mix.data.MediaFile
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import com.gonzalowebdev.mix.data.MediaThumb
import com.gonzalowebdev.mix.data.PersonUi
import kotlin.math.max
import kotlin.math.min

/** Recorta la foto alrededor del rostro (la caja viene normalizada de 0 a 1). */
private class FaceCropTransformation(
    private val l: Float,
    private val t: Float,
    private val r: Float,
    private val b: Float
) : Transformation {
    override val cacheKey: String = "face:$l:$t:$r:$b"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        val cx = (l + r) / 2f * w
        val cy = (t + b) / 2f * h
        val half = max((r - l) * w, (b - t) * h) * 1.6f / 2f
        val x0 = max(0f, cx - half).toInt().coerceIn(0, w - 1)
        val y0 = max(0f, cy - half).toInt().coerceIn(0, h - 1)
        val x1 = min(w.toFloat(), cx + half).toInt().coerceIn(x0 + 1, w)
        val y1 = min(h.toFloat(), cy + half).toInt().coerceIn(y0 + 1, h)
        return Bitmap.createBitmap(input, x0, y0, x1 - x0, y1 - y0)
    }
}

@Composable
private fun FaceAvatar(p: PersonUi, modifier: Modifier) {
    val context = LocalContext.current
    val request = remember(p.coverKey, p.l, p.t, p.r, p.b) {
        ImageRequest.Builder(context)
            .data(MediaThumb(Uri.parse(p.coverKey), false))
            .size(768)
            .transformations(FaceCropTransformation(p.l, p.t, p.r, p.b))
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = p.name,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.5.dp, Color(0xFF333333), CircleShape)
    )
}

@Composable
private fun ScanStatus(vm: MixViewModel) {
    val running = vm.faceScanRunning
    val hasData = vm.people.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        if (!running && !hasData && !vm.faceScanEnabled) {
            BentoCard(MixColors.Blue, Modifier.fillMaxWidth(), lineColor = MixColors.Cream.copy(alpha = 0.5f)) {
                Column(Modifier.padding(18.dp)) {
                    Text("AGRUPAR POR PERSONAS", style = MaterialTheme.typography.titleSmall, color = MixColors.Cream)
                    Text(
                        "Mix busca rostros en tus fotos y junta las de la misma persona. " +
                            "Todo se procesa en tu teléfono, nada sale de él. La primera vez puede tardar bastante " +
                            "con muchas fotos y usa batería; conviene dejarlo cargando.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MixColors.Cream.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                    )
                    Button(onClick = { vm.startFaceScan() }) { Text("EMPEZAR ANÁLISIS") }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BentoCard(MixColors.Red, Modifier.weight(1f).height(128.dp)) {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text("PERSONAS", style = MaterialTheme.typography.labelSmall, color = MixColors.Ink)
                        Text(
                            vm.people.size.toString(),
                            fontFamily = MixFonts.Display, fontSize = 60.sp, letterSpacing = (-3).sp,
                            color = MixColors.Ink, maxLines = 1
                        )
                    }
                }
                BentoCard(MixColors.Blue, Modifier.weight(1.25f).height(128.dp), lineColor = MixColors.Cream.copy(alpha = 0.5f)) {
                    val total = vm.faceScanTotal.coerceAtLeast(1)
                    val frac = if (running) vm.faceScanDone.toFloat() / total else if (vm.faceScanEnabled) 1f else 0f
                    val label = when {
                        vm.faceBusy -> "AGRUPANDO"
                        running -> "ANALIZANDO"
                        vm.faceScanEnabled -> "AL DÍA"
                        else -> "EN PAUSA"
                    }
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MixColors.Cream)
                        Column {
                            Text(
                                "${(frac * 100).toInt()}%",
                                fontFamily = MixFonts.Display, fontSize = 28.sp, letterSpacing = (-1).sp,
                                color = MixColors.Cream
                            )
                            Box(
                                Modifier
                                    .padding(top = 6.dp, bottom = 5.dp)
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(MixColors.Cream.copy(alpha = 0.2f))
                            ) {
                                Row(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight()) {
                                    Box(Modifier.weight(1f).fillMaxHeight().background(MixColors.Red))
                                    Box(Modifier.weight(1f).fillMaxHeight().background(MixColors.Orange))
                                    Box(Modifier.weight(1f).fillMaxHeight().background(MixColors.Yellow))
                                }
                            }
                            Text(
                                if (running) "${vm.faceScanDone} / ${vm.faceScanTotal} FOTOS" else "${vm.faceScanTotal} FOTOS",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = MixColors.Cream
                            )
                        }
                    }
                }
            }
            if (running) {
                Text(
                    "Se hace dentro del teléfono y sigue desde donde quedó si cerrás la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                )
                TextButton(onClick = { vm.pauseFaceScan() }) { Text("PAUSAR") }
            } else {
                Row(Modifier.padding(top = 6.dp)) {
                    TextButton(onClick = { vm.startFaceScan() }, enabled = !vm.faceBusy) {
                        Text(if (vm.faceScanEnabled) "BUSCAR NUEVAS" else "REANUDAR")
                    }
                    TextButton(onClick = { vm.regroupFaces() }, enabled = !vm.faceBusy) { Text("REAGRUPAR") }
                    TextButton(onClick = { vm.resetFaces() }, enabled = !vm.faceBusy) { Text("REINICIAR") }
                }
            }
        }
        vm.faceScanError?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** Elegir una persona (para agregarle fotos o unir otras con ella). */
@Composable
fun PickPersonDialog(
    title: String,
    people: List<PersonUi>,
    exclude: Set<Long>,
    allowCreate: Boolean,
    onPick: (PersonUi) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    val options = remember(people, exclude) { people.filter { it.id !in exclude } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (allowCreate) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text("Nueva persona") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (newName.isNotBlank()) {
                        TextButton(onClick = { onCreate(newName.trim()) }) { Text("Crear y agregar") }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (options.isEmpty()) {
                    Text("No hay otras personas.")
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(options, key = { it.id }) { o ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(o) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FaceAvatar(o, Modifier.size(44.dp))
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(o.name ?: "Sin nombre", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${o.photoKeys.size} fotos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PeopleScreen(vm: MixViewModel, onOpen: (Long) -> Unit, onPlay: () -> Unit) {
    val context = LocalContext.current
    val people = vm.people
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val byKey = remember(vm.allMedia) { vm.allMedia.associateBy { it.key } }
    val selected = remember { mutableStateListOf<Long>() }
    val selecting = selected.isNotEmpty()
    var menu by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showMerge by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(people) { selected.removeAll { id -> people.none { it.id == id } } }
    BackHandler(enabled = selecting) { selected.clear() }

    fun selectedFiles(): List<MediaFile> =
        people.filter { it.id in selected }.flatMap { it.photoKeys }.distinct().mapNotNull { byKey[it] }

    fun toggle(id: Long) {
        if (id in selected) selected.remove(id) else selected.add(id)
    }

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(26.dp)),
                    colors = selectionBarColors(),
                    title = { Text("${selected.size} SELECC.", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = { selected.clear() }) { Icon(MixIcons.Close, contentDescription = "Cancelar") }
                    },
                    actions = {
                        IconButton(onClick = {
                            selected.clear()
                            selected.addAll(people.map { it.id })
                        }) { Icon(MixIcons.SelectAll, contentDescription = "Seleccionar todo") }
                        IconButton(onClick = {
                            val f = selectedFiles()
                            if (f.isNotEmpty()) {
                                vm.playQueue(f.map { it.toQueueItem() }, 0)
                                selected.clear()
                                onPlay()
                            }
                        }) { Icon(MixIcons.PlayArrow, contentDescription = "Reproducir") }
                        IconButton(onClick = { showAdd = true }) {
                            Icon(MixIcons.PlaylistAdd, contentDescription = "Agregar a lista")
                        }
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(MixIcons.MoreVert, contentDescription = "Más opciones")
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Unir con otra persona…") },
                                    onClick = {
                                        menu = false
                                        showMerge = true
                                    }
                                )
                                if (selected.size >= 2) {
                                    DropdownMenuItem(
                                        text = { Text("Unir entre sí") },
                                        onClick = {
                                            menu = false
                                            val target = people.filter { it.id in selected }.maxByOrNull { it.photoKeys.size }
                                            if (target != null) {
                                                vm.mergeInto(selected.toList(), target.id)
                                                selected.clear()
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Compartir") },
                                    onClick = {
                                        menu = false
                                        val f = selectedFiles()
                                        shareUris(context, f.map { it.uri }, f.all { !it.isVideo }, f.all { it.isVideo })
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Eliminar…") },
                                    onClick = {
                                        menu = false
                                        confirmDelete = true
                                    }
                                )
                            }
                        }
                    }
                )
            } else {
                TopAppBar(title = { Text("Personas", style = MaterialTheme.typography.headlineSmall) })
            }
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = LocalNavInset.current + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { ScanStatus(vm) }
            items(people, key = { it.id }) { p ->
                val isSel = p.id in selected
                Column(
                    Modifier.combinedClickable(
                        onClick = { if (selecting) toggle(p.id) else onOpen(p.id) },
                        onLongClick = { toggle(p.id) }
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        FaceAvatar(p, Modifier.fillMaxSize())
                        if (isSel) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MixColors.Red.copy(alpha = 0.45f))
                                    .border(2.5.dp, MixColors.Yellow, CircleShape)
                            )
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MixColors.Yellow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(MixIcons.Check, contentDescription = "Seleccionada", tint = MixColors.Ink, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Text(
                        (p.name ?: "Sin nombre").uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "${p.photoKeys.size} FOTOS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (vm.unmatchedFaces > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "${vm.unmatchedFaces} rostros no se agruparon: se ven poco claros o no hay otra foto parecida con seguridad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddToPlaylistDialog(
            playlists = playlists,
            onPick = { pl ->
                vm.addToPlaylist(pl.playlist.id, selectedFiles().map { it.toQueueItem() })
                selected.clear()
                showAdd = false
                Toast.makeText(context, "Agregado a \"${pl.playlist.name}\"", Toast.LENGTH_SHORT).show()
            },
            onCreate = { name ->
                vm.createPlaylist(name, selectedFiles().map { it.toQueueItem() })
                selected.clear()
                showAdd = false
                Toast.makeText(context, "Lista \"$name\" creada", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showAdd = false }
        )
    }

    if (showMerge) {
        PickPersonDialog(
            title = "Unir con…",
            people = people,
            exclude = selected.toSet(),
            allowCreate = false,
            onPick = { target ->
                vm.mergeInto(selected.toList(), target.id)
                selected.clear()
                showMerge = false
            },
            onCreate = {},
            onDismiss = { showMerge = false }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar ${selected.size} personas?") },
            text = { Text("Las fotos no se borran. Esos rostros dejan de agruparse como personas.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deletePeople(selected.toList())
                    selected.clear()
                    confirmDelete = false
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

/** Las fotos de una persona; al tocar una se reproducen todas desde ahí. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PersonDetailScreen(vm: MixViewModel, personId: Long, onBack: () -> Unit, onPlay: () -> Unit) {
    val person = vm.people.firstOrNull { it.id == personId }
    val byKey = remember(vm.allMedia) { vm.allMedia.associateBy { it.key } }
    val files = remember(person, byKey) {
        person?.photoKeys?.mapNotNull { byKey[it] }?.sortedByDescending { it.dateTaken } ?: emptyList()
    }
    var renaming by remember { mutableStateOf(false) }
    var merging by remember { mutableStateOf(false) }
    var removeKey by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            person?.name ?: "Sin nombre",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${files.size} fotos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MixIcons.ArrowBack, contentDescription = "Volver") }
                },
                actions = {
                    TextButton(onClick = { merging = true }) { Text("Unir") }
                    TextButton(onClick = {
                        draft = person?.name ?: ""
                        renaming = true
                    }) { Text("Nombre") }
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
            items(files, key = { it.key }) { file ->
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(
                            onClick = {
                                vm.playQueue(files.map { it.toQueueItem() }, files.indexOfFirst { it.key == file.key })
                                onPlay()
                            },
                            onLongClick = { removeKey = file.key }
                        )
                ) {
                    Thumb(file, 300, Modifier.fillMaxSize())
                }
            }
        }
    }

    removeKey?.let { key ->
        AlertDialog(
            onDismissRequest = { removeKey = null },
            title = { Text("¿Esta foto no es ${person?.name ?: "esta persona"}?") },
            text = { Text("Se saca de este grupo y no vuelve a entrar.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeFromPerson(personId, key)
                    removeKey = null
                }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { removeKey = null }) { Text("Cancelar") } }
        )
    }

    if (merging) {
        val others = vm.people.filter { it.id != personId }
        AlertDialog(
            onDismissRequest = { merging = false },
            title = { Text("Unir con…") },
            text = {
                if (others.isEmpty()) {
                    Text("No hay otras personas.")
                } else {
                    LazyColumn(Modifier.fillMaxWidth()) {
                        items(others, key = { it.id }) { o ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        vm.mergePeople(personId, o.id)
                                        merging = false
                                        onBack()
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FaceAvatar(o, Modifier.size(48.dp))
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(o.name ?: "Sin nombre", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${o.photoKeys.size} fotos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { merging = false }) { Text("Cancelar") } }
        )
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Nombre") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renamePerson(personId, draft)
                    renaming = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } }
        )
    }
}
