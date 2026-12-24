package sd.potato.ews.fieldapp

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import sd.potato.ews.fieldapp.core.di.AppContainer
import sd.potato.ews.fieldapp.data.sync.SyncScheduler

class FieldAppApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.preferencesDataStore.ensureInstallationId()
            val prefs = container.preferencesDataStore.preferencesFlow.first()
            SyncScheduler.schedulePeriodicSync(this@FieldAppApplication, prefs.autoSyncEnabled)
        }
    }
}
