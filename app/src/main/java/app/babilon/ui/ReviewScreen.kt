package app.babilon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.data.Card
import app.babilon.data.CardWithPhrase
import app.babilon.data.Language
import app.babilon.srs.Fsrs
import app.babilon.srs.Rating
import kotlinx.coroutines.launch

@Composable
fun ReviewScreen(onOpenVideos: () -> Unit) {
    val app = LocalContext.current.applicationContext as BabilonApp
    val repo = app.repository
    val scope = rememberCoroutineScope()
    var queue by remember { mutableStateOf<List<CardWithPhrase>?>(null) }
    var doneThisSession by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    val controller = remember { PlayerController() }

    LaunchedEffect(Unit) { queue = repo.reviewQueue() }

    val items = queue
    if (items == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val item = items.firstOrNull()
    if (item == null) {
        EmptyReview(doneThisSession, onOpenVideos)
        return
    }

    val card = item.card
    val phrase = item.phrase
    val language = Language.fromCode(phrase.language) ?: Language.ENGLISH
    val listen = card.direction == Card.DIRECTION_LISTEN

    // Listening cards play the original moment straight away; production cards only after answering.
    LaunchedEffect(card.id, doneThisSession, controller.player) {
        revealed = false
        typed = ""
        if (listen) controller.loadSegment(phrase.youtubeId, phrase.startMs, phrase.endMs) else controller.pause()
    }

    fun answer(rating: Rating) {
        scope.launch {
            val updated = repo.rate(card, rating)
            doneThisSession++
            val rest = items.drop(1)
            // "Otra vez" comes back at the end of this session.
            queue = if (rating == Rating.AGAIN) rest + item.copy(card = updated) else rest.ifEmpty { repo.reviewQueue() }
        }
    }

    val playerBlock: @Composable (Modifier) -> Unit = { m ->
        Box(m.aspectRatio(16f / 9f)) {
            YouTubePlayerHost(videoId = null, startMs = 0, controller = controller, modifier = Modifier.fillMaxSize())
            if (!listen && !revealed) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.VisibilityOff, null)
                        Text("El audio se oye al mostrar la respuesta", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    val cardBlock: @Composable (Modifier) -> Unit = { m ->
        Column(m.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${language.displayName} · ${if (listen) "Escuchar" else "Decirlo"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                Text("Quedan ${items.size}", style = MaterialTheme.typography.labelMedium)
            }
            LinearProgressIndicator(
                progress = { doneThisSession.toFloat() / (doneThisSession + items.size).coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
            )
            controller.error?.let {
                Text("$it. Repasa con el texto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (listen) {
                Text("¿Qué dice?", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { controller.loadSegment(phrase.youtubeId, phrase.startMs, phrase.endMs) }) {
                    Icon(Icons.Filled.Replay, null, Modifier.size(18.dp))
                    Text("  Escuchar otra vez")
                }
            } else {
                Text("¿Cómo se dice?", style = MaterialTheme.typography.titleMedium)
                Text(phrase.translation.ifBlank { "(sin traducción)" }, style = MaterialTheme.typography.headlineSmall)
                if (!revealed) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text("Escríbelo o dilo en voz alta (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (!revealed) {
                Button(
                    onClick = {
                        revealed = true
                        if (!listen) controller.loadSegment(phrase.youtubeId, phrase.startMs, phrase.endMs)
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Mostrar respuesta") }
            } else {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(phrase.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        if (listen) Text(phrase.translation, style = MaterialTheme.typography.bodyLarge)
                        if (!listen && typed.isNotBlank()) {
                            Text("Tu respuesta: $typed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            if (!listen) {
                                OutlinedButton(onClick = { controller.loadSegment(phrase.youtubeId, phrase.startMs, phrase.endMs) }) {
                                    Icon(Icons.Filled.Replay, null, Modifier.size(18.dp))
                                    Text("  Escuchar")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Editar frase") }
                            IconButton(onClick = {
                                scope.launch {
                                    repo.deletePhrase(phrase)
                                    queue = items.filter { it.phrase.id != phrase.id }
                                }
                            }) { Icon(Icons.Filled.Delete, "Borrar frase") }
                        }
                    }
                }
                RatingButtons(repo.previewIntervals(card), ::answer)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 720.dp && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                playerBlock(Modifier.weight(1f))
                cardBlock(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                playerBlock(Modifier.fillMaxWidth())
                cardBlock(Modifier.fillMaxWidth().weight(1f).padding(16.dp))
            }
        }
    }

    if (editing) {
        PhraseEditorDialog(
            title = "Editar frase",
            initialText = phrase.text,
            initialTranslation = phrase.translation,
            language = language,
            repo = repo,
            onDismiss = { editing = false },
            onConfirm = { text, translation ->
                editing = false
                scope.launch {
                    repo.updatePhrase(phrase, text, translation)
                    val updated = phrase.copy(text = text.trim(), translation = translation.trim())
                    queue = items.map { if (it.phrase.id == phrase.id) it.copy(phrase = updated) else it }
                }
            },
        )
    }
}

@Composable
private fun RatingButtons(intervals: Map<Rating, Long>, onRate: (Rating) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Rating.entries.forEach { rating ->
            val colors = when (rating) {
                Rating.AGAIN -> ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                Rating.GOOD -> ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                Rating.EASY -> ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                Rating.HARD -> ButtonDefaults.filledTonalButtonColors()
            }
            FilledTonalButton(
                onClick = { onRate(rating) },
                colors = colors,
                modifier = Modifier.weight(1f).height(64.dp),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(rating.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(Fsrs.formatInterval(intervals[rating] ?: 0), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun EmptyReview(done: Int, onOpenVideos: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.widthIn(max = 420.dp)) {
            Text(if (done > 0) "Repaso terminado" else "Nada que repasar", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (done > 0) "Repasaste $done tarjetas. Lo siguiente: un video nuevo."
                else "Guarda frases mientras ves un video y aparecerán aquí.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onOpenVideos) { Text("Ir a mis videos") }
        }
    }
}
