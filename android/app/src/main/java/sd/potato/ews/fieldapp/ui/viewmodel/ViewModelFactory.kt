package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import sd.potato.ews.fieldapp.core.di.AppContainer

class FieldAppViewModelFactory(
    private val container: AppContainer,
    private val farmIdArg: String? = null,
    private val visitIdArg: String? = null,
    private val requestIdArg: String? = null,
    private val treatmentIdArg: String? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                HomeViewModel(
                    preferencesDataStore = container.preferencesDataStore,
                    farmRepository = container.farmRepository,
                    reviewRepository = container.reviewRepository,
                    treatmentDao = container.database.treatmentDao(),
                    treatmentFollowUpDao = container.database.treatmentFollowUpDao()
                ) as T
            }
            modelClass.isAssignableFrom(FarmListViewModel::class.java) -> {
                FarmListViewModel(farmRepository = container.farmRepository) as T
            }
            modelClass.isAssignableFrom(RegisterFarmViewModel::class.java) -> {
                RegisterFarmViewModel(
                    farmRepository = container.farmRepository,
                    preferencesDataStore = container.preferencesDataStore,
                    locationCaptureProvider = container.locationCaptureProvider,
                    editingFarmId = farmIdArg
                ) as T
            }
            modelClass.isAssignableFrom(FarmDetailViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for FarmDetailViewModel" }
                FarmDetailViewModel(
                    farmId = targetId,
                    farmRepository = container.farmRepository,
                    spatialRepository = container.spatialRepository,
                    visitRepository = container.visitRepository,
                    reviewRepository = container.reviewRepository,
                    treatmentRepository = container.treatmentRepository
                ) as T
            }
            modelClass.isAssignableFrom(FarmMapViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for FarmMapViewModel" }
                FarmMapViewModel(
                    farmId = targetId,
                    visitId = visitIdArg,
                    farmRepository = container.farmRepository,
                    spatialRepository = container.spatialRepository,
                    locationCaptureProvider = container.locationCaptureProvider,
                    preferencesDataStore = container.preferencesDataStore
                ) as T
            }
            modelClass.isAssignableFrom(VisitListViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for VisitListViewModel" }
                VisitListViewModel(
                    farmId = targetId,
                    farmRepository = container.farmRepository,
                    visitRepository = container.visitRepository,
                    visitPhotoDao = container.database.visitPhotoDao()
                ) as T
            }
            modelClass.isAssignableFrom(VisitDetailViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for VisitDetailViewModel" }
                VisitDetailViewModel(
                    farmId = targetId,
                    initialVisitId = visitIdArg,
                    farmRepository = container.farmRepository,
                    visitRepository = container.visitRepository,
                    reviewRepository = container.reviewRepository,
                    locationCaptureProvider = container.locationCaptureProvider,
                    photoStorageManager = container.photoStorageManager,
                    preferencesDataStore = container.preferencesDataStore
                ) as T
            }
            modelClass.isAssignableFrom(ExpertRequestsViewModel::class.java) -> {
                ExpertRequestsViewModel(
                    reviewRepository = container.reviewRepository,
                    farmRepository = container.farmRepository
                ) as T
            }
            modelClass.isAssignableFrom(ReviewRequestResponseViewModel::class.java) -> {
                val targetRequestId = requireNotNull(requestIdArg) {
                    "requestId is required for ReviewRequestResponseViewModel"
                }
                ReviewRequestResponseViewModel(
                    requestId = targetRequestId,
                    reviewRepository = container.reviewRepository,
                    farmRepository = container.farmRepository,
                    visitRepository = container.visitRepository,
                    photoStorageManager = container.photoStorageManager,
                    preferencesDataStore = container.preferencesDataStore
                ) as T
            }
            modelClass.isAssignableFrom(TreatmentListViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for TreatmentListViewModel" }
                TreatmentListViewModel(
                    farmId = targetId,
                    farmRepository = container.farmRepository,
                    treatmentRepository = container.treatmentRepository
                ) as T
            }
            modelClass.isAssignableFrom(TreatmentDetailViewModel::class.java) -> {
                val targetId = requireNotNull(farmIdArg) { "farmId is required for TreatmentDetailViewModel" }
                TreatmentDetailViewModel(
                    farmId = targetId,
                    initialTreatmentId = treatmentIdArg,
                    initialVisitId = visitIdArg,
                    farmRepository = container.farmRepository,
                    visitRepository = container.visitRepository,
                    reviewRepository = container.reviewRepository,
                    treatmentRepository = container.treatmentRepository,
                    photoStorageManager = container.photoStorageManager,
                    preferencesDataStore = container.preferencesDataStore
                ) as T
            }
            modelClass.isAssignableFrom(DueFollowUpsViewModel::class.java) -> {
                DueFollowUpsViewModel(
                    farmRepository = container.farmRepository,
                    treatmentDao = container.database.treatmentDao(),
                    treatmentFollowUpDao = container.database.treatmentFollowUpDao()
                ) as T
            }
            modelClass.isAssignableFrom(SyncCenterViewModel::class.java) -> {
                SyncCenterViewModel(
                    preferencesDataStore = container.preferencesDataStore,
                    syncRepository = container.syncRepository
                ) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    preferencesDataStore = container.preferencesDataStore,
                    farmRepository = container.farmRepository,
                    auditLogDao = container.database.auditLogDao(),
                    localBackupExporter = container.localBackupExporter,
                    localCsvReportExporter = container.localCsvReportExporter,
                    photoStorageManager = container.photoStorageManager
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
