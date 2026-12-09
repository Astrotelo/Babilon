package app.babilon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.data.Language
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WEEKLY_GOAL_DAYS = 5

@Composable
fun HomeScreen(onReview: () -> Unit, onOpenVideo: (String) -> Unit, onOpenVideos: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as BabilonApp).repository
    val days by remember { repo.activeDaysThisWeek() }.collectAsState(initial = 0)
    val phrases by remember { repo.phraseCount() }.collectAsState(initial = 0)
    val reviews by remember { repo.reviewsThisWeek() }.collectAsState(initial = 0)
    val due by remember { repo.dueCount() }.collectAsState(initial = 0)
    val videos by repo.videos.collectAsState(initial = emptyList())
    val settings by repo.languageSettings.collectAsState(initial = emptyList())
    val enabled = settings.filter { it.enabled }.mapNotNull { Language.fromCode(it.code) }.sortedBy { it.ordinal }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es")))
            Text(today.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Babilon", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Esta semana: $days de $WEEKLY_GOAL_DAYS días", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { (days.toFloat() / WEEKLY_GOAL_DAYS).coerceAtMost(1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat("Frases guardadas", phrases.toString(), Modifier.weight(1f))
                        Stat("Repasos esta semana", reviews.toString(), Modifier.weight(1f))
                    }
                }
            }

            Button(onClick = onReview, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Icon(Icons.Filled.Style, null)
                Text(if (due > 0) "  Repasar ($due pendientes)" else "  Repasar")
            }

            Text("Seguir viendo", style = MaterialTheme.typography.titleMedium)
            if (enabled.isEmpty()) {
                Text("Activa un idioma en Ajustes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            enabled.forEach { language ->
                val next = videos.firstOrNull { it.language == language.code && !it.watched }
                Card(
                    onClick = { if (next != null) onOpenVideo(next.id) else onOpenVideos() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    ListItem(
                        overlineContent = { Text(language.displayName) },
                        headlineContent = {
                            Text(next?.title ?: "No hay videos pendientes. Añade uno.", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = { if (next != null) Icon(Icons.Filled.PlayArrow, "Ver") },
                    )
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
