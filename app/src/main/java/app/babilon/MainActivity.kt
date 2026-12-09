package app.babilon

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import app.babilon.ui.BabilonRoot
import app.babilon.ui.BabilonTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as BabilonApp
    private val sharedLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.appScope.launch { app.repository.ensureDefaults() }
        if (savedInstanceState == null) readShare(intent)
        setContent {
            BabilonTheme {
                BabilonRoot(sharedLink.value, onSharedLinkHandled = { sharedLink.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readShare(intent)
    }

    // Sync when opening and leaving, so phone and tablet stay in step.
    override fun onStart() {
        super.onStart()
        app.appScope.launch { app.driveSync.sync(interactive = false) }
    }

    override fun onStop() {
        super.onStop()
        app.appScope.launch { app.driveSync.sync(interactive = false) }
    }

    private fun readShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedLink.value = it }
        }
    }
}
