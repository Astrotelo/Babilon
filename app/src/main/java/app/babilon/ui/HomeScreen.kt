package app.babilon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.data.Language
import app.babilon.data.Video
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WEEKLY_GOAL_DAYS = 5

/**
 * "Today's session" first: what to review and what to keep watching, focus language before
 * English. Progress comes after, smaller.
 */
@Composable
fun HomeScreen(onReview: () -> Unit, onOpenVideo: (String) -> Unit, onOpenVideos: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as BabilonApp).repository
    val days by remember { repo.activeDaysThisWeek() }.collectAsState(initial = 0)
    val phrases by remember { repo.phraseCount() }.collectAsState(initial = 0)
    val reviews by remember { repo.reviewsThisWeek() }.collectAsState(initial = 0)
    val due by remember { repo.dueCount() }.collectAsState(initial = 0)
    val videos by repo.videos.collectAsState(initial = emptyList())
    val settings by repo.languageSettings.collectAsState(initial = emptyList())

    val enabled = settings.filter { it.enabled }.mapNotNull { Language.fromCode(it.code) }
    val focus = enabled.firstOrNull { it != Language.ENGLISH }
    val ordered = listOfNotNull(focus, Language.ENGLISH.takeIf { it in enabled })

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es")))
            Text(
                "Babilon · ${today.replaceFirstChar { it.uppercase() }}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Sesión de hoy", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)

            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 1. Review
                    if (due > 0) {
                        Button(onClick = onReview, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Icon(Icons.Filled.Style, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (due == 1) "Repasar 1 tarjeta" else "Repasar $due tarjetas")
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Nada que repasar por ahora", style = MaterialTheme.typography.bodyLarge)
                        }
                    }

                    HorizontalDivider()

                    // 2. Keep watching, focus language first
                    if (ordered.isEmpty()) {
                        Text("Elige un idioma en foco en Ajustes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ordered.forEachIndexed { index, language ->
                        val next = videos.firstOrNull { it.language == language.code && !it.watched }
                        ContinueRow(
                            role = if (language == Language.ENGLISH && focus != null) "Mantenimiento · ${language.displayName}" else "En foco · ${language.displayName}",
                            video = next,
                            primary = index == 0,
                            onOpen = { if (next != null) onOpenVideo(next.id) else onOpenVideos() },
                        )
                    }
                }
            }

            Text("Esta semana", style = MaterialTheme.typography.titleMedium)
            WeekSegments(days)
            Text(
                "$days de $WEEKLY_GOAL_DAYS días · " +
                    (if (phrases == 1) "1 frase guardada" else "$phrases frases guardadas") + " · " +
                    (if (reviews == 1) "1 repaso" else "$reviews repasos"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ContinueRow(role: String, video: Video?, primary: Boolean, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(role, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (video == null) {
            Text("No hay videos pendientes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onOpen) { Text("Añadir un video") }
            return
        }
        Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val label = if (video.lastPositionMs > 0) "Continuar desde ${formatTime(video.lastPositionMs)}" else "Empezar"
        if (primary) {
            FilledTonalButton(onClick = onOpen) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        } else {
            OutlinedButton(onClick = onOpen) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        }
    }
}

/** One segment per day of the weekly goal. */
@Composable
private fun WeekSegments(days: Int) {
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = "$days de $WEEKLY_GOAL_DAYS días esta semana" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(WEEKLY_GOAL_DAYS) { i ->
            Box(
                Modifier.weight(1f).height(10.dp).background(
                    if (i < days) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
                    RoundedCornerShape(5.dp),
                )
            )
        }
    }
}
