package sd.potato.ews.fieldapp.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.FieldAppApplication
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation
import java.util.concurrent.TimeUnit

/**
 * WorkManager background worker executing offline-first sync when network connectivity is available.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FieldAppApplication ?: return Result.failure()
        val report = runCatchingPreservingCancellation {
            withContext(Dispatchers.IO) {
                app.container.syncRepository.runSyncOnce()
            }
        }.getOrElse {
            return if (runAttemptCount < 5) Result.retry() else Result.failure()
        }

        if (!report.wasConfigured) {
            // Do not waste battery retrying when no server URL has been configured yet.
            return Result.success()
        }

        return if (
            SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount) &&
            runAttemptCount < 3
        ) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

object SyncScheduler {

    private const val PERIODIC_SYNC_WORK_NAME = "sudan_potato_periodic_sync"
    private const val IMMEDIATE_SYNC_WORK_NAME = "sudan_potato_immediate_sync"

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodicSync(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(PERIODIC_SYNC_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueImmediateSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
