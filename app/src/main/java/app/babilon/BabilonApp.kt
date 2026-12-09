package app.babilon

import android.app.Application
import app.babilon.data.BabilonDatabase
import app.babilon.data.Repository
import app.babilon.sync.DriveSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class BabilonApp : Application() {
    val repository by lazy { Repository(BabilonDatabase.create(this)) }
    val driveSync by lazy { DriveSync(this, repository) }

    /** For work that must finish even if the screen that started it goes away. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
}
