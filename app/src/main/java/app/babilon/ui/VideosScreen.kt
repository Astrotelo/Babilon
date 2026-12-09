package app.babilon.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.data.Language
import app.babilon.data.Repository
import app.babilon.data.Video
import kotlinx.coroutines.launch

/**
 * The list of saved videos per language. [sharedLink] is a link that arrived through
 * "Compartir → Babilon"; it opens the add dialog straight away.
 */
@Composable
fun VideosScreen(sharedLink: String?, onSharedLinkHandled: () -> Unit, onOpenVideo: (String) -> Unit) {
    val repo = (LocalContext.current.applicationContext as BabilonApp).repository
    val scope = rememberCoroutineScope()
    val videos by repo.videos.collectAsState(initial = emptyList())
    val settings by repo.languageSettings.collectAsState(initial = emptyList())
    val enabled = settings.filter { it.enabled }.mapNotNull { Language.fromCode(it.code) }.sortedBy { it.ordinal }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var showWatched by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sharedLink) {
        if (sharedLink != null) {
            adding = sharedLink
            onSharedLinkHandled()
        }
    }

    val shown = videos.filter { (filter == null || it.language == filter) && (showWatched || !it.watched) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Todos") })
                enabled.forEach { l ->
                    FilterChip(selected = filter == l.code, onClick = { filter = l.code }, label = { Text(l.displayName) })
                }
                FilterChip(selected = showWatched, onClick = { showWatched = !showWatched }, label = { Text("Mostrar vistos") })
            }
            if (shown.isEmpty()) {
                EmptyVideos()
            } else {
                LazyColumn(state = rememberLazyListState(), contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(shown, key = { it.id }) { video ->
                        VideoRow(
                            video = video,
                            onOpen = { onOpenVideo(video.id) },
                            onToggleWatched = { scope.launch { repo.setWatched(video, !video.watched) } },
                            onDelete = { scope.launch { repo.deleteVideo(video) } },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = "" },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Añadir video") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    adding?.let { initial ->
        AddVideoDialog(
            initialLink = initial,
            languages = enabled.ifEmpty { Language.entries },
            defaultLanguage = Language.fromCode(filter ?: "") ?: enabled.firstOrNull { it != Language.ENGLISH } ?: enabled.firstOrNull() ?: Language.ENGLISH,
            repo = repo,
            onDismiss = { adding = null },
            onOpen = { id ->
                adding = null
                onOpenVideo(id)
            },
        )
    }
}

@Composable
private fun VideoRow(video: Video, onOpen: () -> Unit, onToggleWatched: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val language = Language.fromCode(video.language)
    ListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        leadingContent = {
            if (video.watched) Icon(Icons.Filled.CheckCircle, "Visto", tint = MaterialTheme.colorScheme.secondary)
            else Icon(Icons.Outlined.PlayCircle, null, tint = MaterialTheme.colorScheme.primary)
        },
        overlineContent = {
            Text(
                buildString {
                    append(language?.displayName ?: video.language)
                    if (video.lastPositionMs > 0 && !video.watched) append(" · vas en ${formatTime(video.lastPositionMs)}")
                }
            )
        },
        headlineContent = { Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opciones") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (video.watched) "Marcar como no visto" else "Marcar como visto") },
                        onClick = { menu = false; onToggleWatched() },
                    )
                    DropdownMenuItem(text = { Text("Quitar de la lista") }, onClick = { menu = false; onDelete() })
                }
            }
        },
    )
}

@Composable
private fun EmptyVideos() {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tu lista está vacía", style = MaterialTheme.typography.titleLarge)
        Text(
            "En la app de YouTube, abre un video, toca Compartir y elige Babilon. " +
                "También puedes pegar el enlace con \"Añadir video\".",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Para empezar un idioma desde cero, busca canales para principiantes, por ejemplo " +
                "\"Easy Italian\" o \"italiano per principianti\".",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVideoDialog(
    initialLink: String,
    languages: List<Language>,
    defaultLanguage: Language,
    repo: Repository,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var link by remember { mutableStateOf(initialLink) }
    var language by remember { mutableStateOf(defaultLanguage) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (link.isBlank()) {
            clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                ?.takeIf { "youtu" in it }?.let { link = it }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Añadir video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it; error = null },
                    label = { Text("Enlace de YouTube") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Idioma del video", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { l ->
                        FilterChip(selected = language == l, onClick = { language = l }, label = { Text(l.displayName) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && link.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch {
                        when (val r = repo.addVideo(link, language)) {
                            is Repository.AddResult.Added -> onOpen(r.videoId)
                            is Repository.AddResult.AlreadyThere -> onOpen(r.videoId)
                            Repository.AddResult.InvalidLink -> error = "No reconozco ese enlace de YouTube"
                        }
                        busy = false
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                Text("Añadir y abrir")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } },
    )
}
