package com.gonzalowebdev.mix.ui

import android.graphics.Bitmap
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
    )
}

@Composable
private fun ScanStatus(vm: MixViewModel) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp)
    ) {
        when {
            vm.faceScanRunning -> {
                val total = vm.faceScanTotal.coerceAtLeast(1)
                Text(
                    "Analizando ${vm.faceScanDone} de ${vm.faceScanTotal} fotos",
                    style = MaterialTheme.typography.titleSmall
                )
                LinearProgressIndicator(
                    progress = { vm.faceScanDone.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)
                )
                Text(
                    "Se hace dentro del teléfono y sigue desde donde quedó si cerrás la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { vm.pauseFaceScan() }) { Text("Pausar") }
            }
            !vm.faceScanEnabled && vm.people.isEmpty() -> {
                Text("Agrupar por personas", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Mix busca rostros en tus fotos y junta las de la misma persona. " +
                        "Todo se procesa en tu teléfono, nada sale de él. La primera vez puede tardar bastante " +
                        "con muchas fotos y usa batería; conviene dejarlo cargando.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                )
                Button(onClick = { vm.startFaceScan() }) { Text("Empezar análisis") }
            }
            else -> {
                Text(
                    "${vm.people.count { it.photoKeys.size >= 2 }} personas encontradas",
                    style = MaterialTheme.typography.titleSmall
                )
                if (vm.faceBusy) {
                    Text(
                        "Agrupando…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Row(Modifier.padding(top = 4.dp)) {
                    TextButton(onClick = { vm.startFaceScan() }, enabled = !vm.faceBusy) {
                        Text(if (vm.faceScanEnabled) "Buscar fotos nuevas" else "Reanudar")
                    }
                    TextButton(onClick = { vm.regroupFaces() }, enabled = !vm.faceBusy) { Text("Reagrupar") }
                    TextButton(onClick = { vm.resetFaces() }, enabled = !vm.faceBusy) { Text("Reiniciar") }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(vm: MixViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val people = vm.people
    val shown = remember(people) { people.filter { it.photoKeys.size >= 2 } }
    val hidden = people.size - shown.size
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personas", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(MixIcons.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { ScanStatus(vm) }
            items(shown, key = { it.id }) { p ->
                Column(
                    Modifier.clickable { onOpen(p.id) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FaceAvatar(p, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(
                        p.name ?: "Sin nombre",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "${p.photoKeys.size} fotos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (hidden > 0 || vm.unmatchedFaces > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "${vm.unmatchedFaces + hidden} rostros no se agruparon: se ven poco claros o no hay otra foto parecida con seguridad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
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
