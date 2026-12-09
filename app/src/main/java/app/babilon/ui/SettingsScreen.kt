package app.babilon.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.babilon.BabilonApp
import app.babilon.BuildConfig
import app.babilon.data.Language
import app.babilon.sync.DriveSync
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as BabilonApp
    val repo = app.repository
    val scope = rememberCoroutineScope()
    val settings by repo.languageSettings.collectAsState(initial = emptyList())
    val sync by app.driveSync.status.collectAsState()

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        scope.launch {
            if (app.driveSync.completeConsent(result.data) is DriveSync.Outcome.Done) toast("Sincronizado con Google Drive")
        }
    }

    fun syncNow() = scope.launch {
        when (val outcome = app.driveSync.sync(interactive = true)) {
            is DriveSync.Outcome.NeedsConsent -> consent.launch(IntentSenderRequest.Builder(outcome.intent).build())
            DriveSync.Outcome.Done -> toast("Sincronizado con Google Drive")
            is DriveSync.Outcome.Failed -> Unit
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = repo.exportJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                toast("Respaldo guardado")
            } catch (e: Exception) {
                toast("No se pudo guardar: ${e.message}")
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                repo.importJson(json)
                toast("Respaldo importado y combinado con tus datos")
            } catch (e: Exception) {
                toast("No se pudo importar: ${e.message}")
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium)

            Section("Idiomas") {
                Text(
                    "Activa solo los que estés estudiando ahora. \"Decirlo\" añade tarjetas inversas: ves el español y lo dices en el idioma.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    Text("Activo", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
                    Text("Decirlo", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
                }
                Language.entries.forEach { language ->
                    val s = settings.firstOrNull { it.code == language.code } ?: return@forEach
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(language.displayName, modifier = Modifier.weight(1f))
                        Switch(
                            checked = s.enabled,
                            onCheckedChange = { scope.launch { repo.updateLanguage(s.copy(enabled = it)) } },
                            modifier = Modifier.width(64.dp),
                        )
                        Switch(
                            checked = s.reverseCards,
                            enabled = s.enabled,
                            onCheckedChange = { scope.launch { repo.updateLanguage(s.copy(reverseCards = it)) } },
                            modifier = Modifier.width(64.dp),
                        )
                    }
                }
            }

            Section("Sincronizar con Google Drive") {
                Text(
                    "Tus frases y repasos se guardan en una carpeta privada de tu Drive, así el teléfono y la tablet comparten los mismos datos. " +
                        "Se sincroniza al abrir y al salir de la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when {
                        sync.lastSyncAt > 0 -> "Última sincronización: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(sync.lastSyncAt))}"
                        sync.connected -> "Conectado"
                        else -> "No conectado"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                sync.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { syncNow() }, enabled = !sync.running) {
                        Text(if (sync.connected) "Sincronizar ahora" else "Conectar Google Drive")
                    }
                    if (sync.connected) TextButton(onClick = { app.driveSync.disconnect() }) { Text("Desconectar") }
                    if (sync.running) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            Section("Respaldo manual") {
                Text(
                    "Guarda un archivo con todos tus datos, o importa uno. Importar combina el archivo con lo que ya tienes, no lo borra.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exporter.launch("babilon-respaldo-${LocalDate.now()}.json") }) { Text("Exportar") }
                    OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "*/*")) }) { Text("Importar") }
                }
            }

            HorizontalDivider()
            Text(
                "Babilon ${BuildConfig.VERSION_NAME}. Traducción con Google ML Kit en el dispositivo. " +
                    "Los subtítulos se obtienen de YouTube por una vía no oficial y pueden fallar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
