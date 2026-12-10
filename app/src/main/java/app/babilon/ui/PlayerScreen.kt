package app.babilon.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.data.Language
import app.babilon.data.Phrase
import app.babilon.data.Repository
import app.babilon.data.SubtitleTrack
import app.babilon.data.Video
import app.babilon.subtitles.Cue
import app.babilon.subtitles.CueCodec
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private sealed interface FetchState {
    data object Idle : FetchState
    data object Loading : FetchState
    data class Problem(val message: String) : FetchState
}

/** Text and times proposed for a new phrase. */
private data class PhraseDraft(val text: String, val startMs: Long, val endMs: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(videoId: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BabilonApp
    val repo = app.repository
    val video by remember(videoId) { repo.video(videoId) }.collectAsState(initial = null)
    val current = video
    // The app's outer Scaffold already applies the system bar insets.
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(current?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
            )
        },
    ) { padding ->
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            PlayerContent(current, repo, app, Modifier.padding(padding))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerContent(video: Video, repo: Repository, app: BabilonApp, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = Language.fromCode(video.language) ?: Language.ENGLISH
    // Start at the saved position so the transcript highlights where you left off.
    val controller = remember { PlayerController().apply { positionMs = video.lastPositionMs } }

    // null until the database answers; then Loaded(track or null).
    val loadedTrack by remember(video.id) { repo.subtitles(video.id).map { Loaded(it) } }.collectAsState(initial = null)
    val cues = remember(loadedTrack) { loadedTrack?.track?.let { CueCodec.decode(it.cuesJson) } ?: emptyList() }
    val phrases by remember(video.id) { repo.phrasesForVideo(video.id) }.collectAsState(initial = emptyList())
    var fetchState by remember { mutableStateOf<FetchState>(FetchState.Idle) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var draft by remember { mutableStateOf<PhraseDraft?>(null) }
    var followVideo by remember { mutableStateOf(true) }

    suspend fun fetch() {
        fetchState = FetchState.Loading
        fetchState = when (val r = repo.fetchSubtitles(video)) {
            Repository.SubtitleLoad.Ok -> FetchState.Idle
            is Repository.SubtitleLoad.NotInLanguage -> FetchState.Problem(
                "El video no tiene subtítulos en ${language.displayName.lowercase()}." +
                    if (r.available.isNotEmpty()) " Tiene: ${r.available.joinToString(", ")}." else ""
            )
            is Repository.SubtitleLoad.Failed -> FetchState.Problem("No se pudieron obtener los subtítulos (${r.reason}).")
        }
    }

    LaunchedEffect(loadedTrack) {
        if (loadedTrack != null && loadedTrack?.track == null && fetchState == FetchState.Idle) fetch()
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "archivo"
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val count = repo.importSubtitleFile(video.id, name, text)
            fetchState = if (count > 0) FetchState.Idle else FetchState.Problem("No encontré subtítulos en \"$name\". Usa un archivo .srt o .vtt.")
        }
    }

    // Progress: count the day once playback starts; remember where the video was left.
    LaunchedEffect(controller.isPlaying) { if (controller.isPlaying) repo.markActiveToday() }
    LaunchedEffect(controller.positionMs / 10_000) {
        if (controller.positionMs > 0) repo.savePosition(video.id, controller.positionMs)
    }
    DisposableEffect(video.id) {
        onDispose {
            val position = controller.positionMs
            if (position > 0) app.appScope.launch { repo.savePosition(video.id, position) }
        }
    }

    val activeIndex = CueCodec.activeIndex(cues, controller.positionMs)
    val savedStarts = remember(phrases) { phrases.map { it.startMs }.toSet() }

    val player: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            YouTubePlayerHost(
                videoId = video.youtubeId,
                startMs = video.lastPositionMs,
                controller = controller,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            controller.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp, 6.dp), style = MaterialTheme.typography.bodySmall)
            }
            ToolsRow(
                subtitleLabel = loadedTrack?.track?.let { (if (it.source == SubtitleTrack.SOURCE_FILE) "Archivo: " else "") + it.label },
                followVideo = followVideo,
                onFollowChange = { followVideo = it },
                watched = video.watched,
                onToggleWatched = { scope.launch { repo.setWatched(video, !video.watched) } },
                onSaveMoment = {
                    val now = controller.positionMs
                    val cue = cues.getOrNull(activeIndex)
                    draft = if (cue != null && now in cue.startMs..(cue.endMs + 1500)) PhraseDraft(cue.text, cue.startMs, cue.endMs)
                    else PhraseDraft("", (now - 5_000).coerceAtLeast(0), now + 500)
                    controller.pause()
                },
                onLoadFile = { filePicker.launch(arrayOf("*/*")) },
                onRetry = { scope.launch { fetch() } },
            )
        }
    }

    val transcript: @Composable (Modifier) -> Unit = { m ->
        Transcript(
            cues = cues,
            activeIndex = activeIndex,
            selected = selected,
            savedStarts = savedStarts,
            follow = followVideo,
            fetchState = fetchState,
            hasTrack = loadedTrack?.track != null,
            onLoadFile = { filePicker.launch(arrayOf("*/*")) },
            onRetry = { scope.launch { fetch() } },
            onTap = { i ->
                selected = i
                controller.seekTo(cues[i].startMs, play = false)
            },
            modifier = m,
        )
    }

    val panel: @Composable (Modifier) -> Unit = { m ->
        val index = selected
        if (index != null && index in cues.indices) {
            CuePanel(
                cue = cues[index],
                language = language,
                repo = repo,
                onReplay = { controller.playSegment(cues[index].startMs, cues[index].endMs) },
                onSave = { draft = PhraseDraft(cues[index].text, cues[index].startMs, cues[index].endMs) },
                onClose = { selected = null },
                modifier = m,
            )
        } else if (loadedTrack?.track != null) {
            Surface(m, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TouchApp, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("Toca una línea para ver su traducción y guardarla.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth >= 720.dp && maxWidth > maxHeight) {
            // Tablet / landscape: video and translation on the left, transcript on the right.
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    player(Modifier.fillMaxWidth())
                    panel(Modifier.fillMaxWidth().padding(12.dp))
                }
                transcript(Modifier.weight(0.42f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                player(Modifier.fillMaxWidth())
                HorizontalDivider()
                transcript(Modifier.weight(1f).fillMaxWidth())
                panel(Modifier.fillMaxWidth())
            }
        }
    }

    draft?.let { d ->
        PhraseEditorDialog(
            title = "Guardar frase",
            initialText = d.text,
            initialTranslation = "",
            language = language,
            repo = repo,
            onDismiss = { draft = null },
            onConfirm = { text, translation ->
                scope.launch { repo.savePhrase(video, text, translation, d.startMs, d.endMs) }
                draft = null
            },
        )
    }
}

private data class Loaded(val track: SubtitleTrack?)

@Composable
private fun ToolsRow(
    subtitleLabel: String?,
    followVideo: Boolean,
    onFollowChange: (Boolean) -> Unit,
    watched: Boolean,
    onToggleWatched: () -> Unit,
    onSaveMoment: () -> Unit,
    onLoadFile: () -> Unit,
    onRetry: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(onClick = onSaveMoment) {
            Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Guardar este momento")
        }
        Spacer(Modifier.width(8.dp))
        FilterChip(
            selected = followVideo,
            onClick = { onFollowChange(!followVideo) },
            label = { Text("Auto-desplazar") },
            leadingIcon = if (followVideo) { { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) } } else null,
        )
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Más opciones") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                subtitleLabel?.let {
                    DropdownMenuItem(text = { Text("Subtítulos: $it", style = MaterialTheme.typography.bodySmall) }, onClick = {}, enabled = false)
                }
                DropdownMenuItem(
                    text = { Text(if (watched) "Marcar como no visto" else "Marcar como visto") },
                    onClick = { menu = false; onToggleWatched() },
                )
                DropdownMenuItem(text = { Text("Cargar archivo de subtítulos") }, onClick = { menu = false; onLoadFile() })
                DropdownMenuItem(text = { Text("Volver a buscar en YouTube") }, onClick = { menu = false; onRetry() })
            }
        }
    }
}

@Composable
private fun Transcript(
    cues: List<Cue>,
    activeIndex: Int,
    selected: Int?,
    savedStarts: Set<Long>,
    follow: Boolean,
    fetchState: FetchState,
    hasTrack: Boolean,
    onLoadFile: () -> Unit,
    onRetry: () -> Unit,
    onTap: (Int) -> Unit,
    modifier: Modifier,
) {
    if (!hasTrack) {
        Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (fetchState) {
                FetchState.Loading, FetchState.Idle -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Buscando subtítulos…")
                }
                is FetchState.Problem -> {
                    Text(fetchState.message, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Puedes cargar un archivo .srt o .vtt, o ver el video y usar \"Guardar este momento\" para anotar frases a mano.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onLoadFile) { Text("Cargar archivo") }
                        OutlinedButton(onClick = onRetry) { Text("Reintentar") }
                    }
                }
            }
        }
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, follow) {
        if (follow && activeIndex >= 0) listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
    }
    LazyColumn(modifier, state = listState) {
        itemsIndexed(cues, key = { i, _ -> i }) { i, cue ->
            val isActive = i == activeIndex
            val isSelected = i == selected
            val background = when {
                isSelected -> MaterialTheme.colorScheme.secondaryContainer
                isActive -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            }
            Row(
                Modifier.fillMaxWidth().background(background).clickable { onTap(i) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    formatTime(cue.startMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(52.dp).padding(top = 3.dp),
                )
                Text(
                    cue.text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (cue.startMs in savedStarts) {
                    Icon(Icons.Filled.Bookmark, "Guardada", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp).padding(start = 4.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CuePanel(
    cue: Cue,
    language: Language,
    repo: Repository,
    onReplay: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    var lineTranslation by remember(cue) { mutableStateOf<String?>(null) }
    var word by remember(cue) { mutableStateOf<String?>(null) }
    var wordTranslation by remember(cue) { mutableStateOf<String?>(null) }
    LaunchedEffect(cue) { lineTranslation = translateOrMessage(repo, language, cue.text) }
    LaunchedEffect(word) {
        val w = word ?: return@LaunchedEffect
        wordTranslation = null
        wordTranslation = translateOrMessage(repo, language, w)
    }
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                words(cue.text, language).forEach { w ->
                    AssistChip(onClick = { word = w }, label = { Text(w) })
                }
            }
            word?.let { w ->
                Text("$w → ${wordTranslation ?: "…"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Text(lineTranslation ?: "Traduciendo… (la primera vez se descarga el idioma)", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onSave) {
                    Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Guardar frase")
                }
                OutlinedButton(onClick = onReplay) {
                    Icon(Icons.Filled.Replay, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Escuchar")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Cerrar") }
            }
        }
    }
}

/** Words to offer as chips. Japanese has no spaces: the whole line stays one chip for now. */
private fun words(text: String, language: Language): List<String> {
    if (!language.splitsWordsBySpaces) return listOf(text)
    return text.split(Regex("\\s+"))
        .map { it.trim { c -> !c.isLetterOrDigit() && c != '\'' && c != '’' } }
        .filter { it.isNotEmpty() }
}

suspend fun translateOrMessage(repo: Repository, language: Language, text: String): String = try {
    repo.translator.translate(language, text)
} catch (e: Exception) {
    "No se pudo traducir: ${e.message ?: "sin conexión para descargar el idioma"}"
}

@Composable
fun PhraseEditorDialog(
    title: String,
    initialText: String,
    initialTranslation: String,
    language: Language,
    repo: Repository,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var text by remember { mutableStateOf(initialText) }
    var translation by remember { mutableStateOf(initialTranslation) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (initialTranslation.isEmpty() && initialText.isNotBlank()) translation = translateOrMessage(repo, language, initialText)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Frase en ${language.displayName.lowercase()}") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = translation, onValueChange = { translation = it }, label = { Text("Traducción") }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { scope.launch { translation = translateOrMessage(repo, language, text) } }, enabled = text.isNotBlank()) {
                    Text("Traducir automáticamente")
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(text, translation) }, enabled = text.isNotBlank()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

fun formatTime(ms: Long): String {
    val total = ms / 1000
    return if (total >= 3600) "%d:%02d:%02d".format(total / 3600, total / 60 % 60, total % 60)
    else "%d:%02d".format(total / 60, total % 60)
}
