package app.babilon.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import app.babilon.data.Repository
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Two-way sync with one JSON file in Drive's appDataFolder: download, merge, upload. */
class DriveSync(private val context: Context, private val repository: Repository) {

    data class Status(
        val connected: Boolean,
        val running: Boolean = false,
        val lastSyncAt: Long = 0,
        val error: String? = null,
    )

    sealed interface Outcome {
        data object Done : Outcome
        data class NeedsConsent(val intent: PendingIntent) : Outcome
        data class Failed(val message: String) : Outcome
    }

    private val prefs = context.getSharedPreferences("drive_sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _status = MutableStateFlow(
        Status(connected = prefs.getBoolean(KEY_CONNECTED, false), lastSyncAt = prefs.getLong(KEY_LAST, 0))
    )
    val status: StateFlow<Status> = _status

    private val authRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DriveClient.SCOPE)))
        .build()

    /**
     * Syncs now. With [interactive] false (automatic sync on open/close) nothing happens unless
     * the user connected Drive before, and no consent screen is requested.
     */
    suspend fun sync(interactive: Boolean): Outcome {
        if (!interactive && !_status.value.connected) return Outcome.Done
        if (!mutex.tryLock()) return Outcome.Done
        try {
            _status.value = _status.value.copy(running = true, error = null)
            val auth = Identity.getAuthorizationClient(context).authorize(authRequest).await()
            if (auth.hasResolution()) {
                val intent = auth.pendingIntent
                return if (interactive && intent != null) {
                    Outcome.NeedsConsent(intent)
                } else {
                    fail("Hace falta volver a conectar Google Drive")
                }
            }
            val token = auth.accessToken ?: return fail("Google no devolvió un permiso de acceso")
            return runWithToken(token)
        } catch (e: Exception) {
            return fail(e.message ?: e.javaClass.simpleName)
        } finally {
            _status.value = _status.value.copy(running = false)
            mutex.unlock()
        }
    }

    /** After the consent screen: [data] is the activity result's intent. */
    suspend fun completeConsent(data: Intent?): Outcome = mutex.withLock {
        try {
            _status.value = _status.value.copy(running = true, error = null)
            val auth = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = auth.accessToken ?: return fail("No se concedió el acceso a Google Drive")
            runWithToken(token)
        } catch (e: Exception) {
            fail(e.message ?: e.javaClass.simpleName)
        } finally {
            _status.value = _status.value.copy(running = false)
        }
    }

    fun disconnect() {
        prefs.edit { putBoolean(KEY_CONNECTED, false) }
        _status.value = _status.value.copy(connected = false, error = null)
    }

    private suspend fun runWithToken(token: String): Outcome {
        val client = DriveClient(token)
        val remote = withContext(Dispatchers.IO) { client.download() }
        if (remote != null) repository.merge(SyncCodec.decode(remote.second))
        val merged = repository.exportJson()
        withContext(Dispatchers.IO) { client.upload(remote?.first, merged) }
        val now = System.currentTimeMillis()
        prefs.edit { putBoolean(KEY_CONNECTED, true).putLong(KEY_LAST, now) }
        _status.value = _status.value.copy(connected = true, lastSyncAt = now, error = null)
        return Outcome.Done
    }

    private fun fail(message: String): Outcome {
        _status.value = _status.value.copy(error = message)
        return Outcome.Failed(message)
    }

    private companion object {
        const val KEY_CONNECTED = "connected"
        const val KEY_LAST = "last_sync"
    }
}
