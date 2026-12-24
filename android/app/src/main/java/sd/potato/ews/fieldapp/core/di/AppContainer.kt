package sd.potato.ews.fieldapp.core.di

import android.content.Context
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.export.LocalBackupExporter
import sd.potato.ews.fieldapp.core.export.LocalCsvReportExporter
import sd.potato.ews.fieldapp.core.location.AndroidLocationCaptureProvider
import sd.potato.ews.fieldapp.core.location.LocationCaptureProvider
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.remote.HttpSyncApiClient
import sd.potato.ews.fieldapp.data.remote.SyncApiClient
import sd.potato.ews.fieldapp.data.repository.OfflineFirstFarmRepository
import sd.potato.ews.fieldapp.data.repository.OfflineFirstReviewRepository
import sd.potato.ews.fieldapp.data.repository.OfflineFirstSpatialRepository
import sd.potato.ews.fieldapp.data.repository.OfflineFirstTreatmentRepository
import sd.potato.ews.fieldapp.data.repository.OfflineFirstVisitRepository
import sd.potato.ews.fieldapp.data.sync.OfflineFirstSyncRepository
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository
import sd.potato.ews.fieldapp.domain.repository.SpatialRepository
import sd.potato.ews.fieldapp.domain.repository.SyncRepository
import sd.potato.ews.fieldapp.domain.repository.TreatmentRepository
import sd.potato.ews.fieldapp.domain.repository.VisitRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    val preferencesDataStore: AppPreferencesDataStore by lazy {
        AppPreferencesDataStore(appContext)
    }

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(appContext)
    }

    val locationCaptureProvider: LocationCaptureProvider by lazy {
        AndroidLocationCaptureProvider(appContext)
    }

    val photoStorageManager: PhotoStorageManager by lazy {
        PhotoStorageManager(appContext)
    }

    val farmRepository: FarmRepository by lazy {
        OfflineFirstFarmRepository(
            database = database,
            json = json
        )
    }

    val spatialRepository: SpatialRepository by lazy {
        OfflineFirstSpatialRepository(
            database = database,
            json = json
        )
    }

    val visitRepository: VisitRepository by lazy {
        OfflineFirstVisitRepository(
            database = database,
            photoStorageManager = photoStorageManager,
            json = json
        )
    }

    val reviewRepository: ReviewRepository by lazy {
        OfflineFirstReviewRepository(
            database = database,
            json = json
        )
    }

    val treatmentRepository: TreatmentRepository by lazy {
        OfflineFirstTreatmentRepository(
            database = database,
            json = json
        )
    }

    val syncApiClient: SyncApiClient by lazy {
        HttpSyncApiClient(json = json)
    }

    val syncRepository: SyncRepository by lazy {
        OfflineFirstSyncRepository(
            database = database,
            preferencesDataStore = preferencesDataStore,
            apiClient = syncApiClient,
            json = json
        )
    }

    val localBackupExporter: LocalBackupExporter by lazy {
        LocalBackupExporter(
            context = appContext,
            database = database,
            json = json
        )
    }

    val localCsvReportExporter: LocalCsvReportExporter by lazy {
        LocalCsvReportExporter(
            context = appContext,
            database = database
        )
    }
}
