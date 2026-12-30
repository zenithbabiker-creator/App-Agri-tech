package sd.potato.ews.fieldapp.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import sd.potato.ews.fieldapp.core.di.AppContainer
import sd.potato.ews.fieldapp.ui.screens.DueFollowUpsScreen
import sd.potato.ews.fieldapp.ui.screens.ExpertRequestsScreen
import sd.potato.ews.fieldapp.ui.screens.FarmDetailScreen
import sd.potato.ews.fieldapp.ui.screens.FarmListScreen
import sd.potato.ews.fieldapp.ui.screens.FarmMapScreen
import sd.potato.ews.fieldapp.ui.screens.FieldGuideScreen
import sd.potato.ews.fieldapp.ui.screens.HomeScreen
import sd.potato.ews.fieldapp.ui.screens.RegisterFarmScreen
import sd.potato.ews.fieldapp.ui.screens.ReviewRequestResponseScreen
import sd.potato.ews.fieldapp.ui.screens.SettingsScreen
import sd.potato.ews.fieldapp.ui.screens.SyncCenterScreen
import sd.potato.ews.fieldapp.ui.screens.TreatmentDetailScreen
import sd.potato.ews.fieldapp.ui.screens.TreatmentListScreen
import sd.potato.ews.fieldapp.ui.screens.VisitDetailScreen
import sd.potato.ews.fieldapp.ui.screens.VisitListScreen
import sd.potato.ews.fieldapp.ui.viewmodel.DueFollowUpsViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.ExpertRequestsViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.FarmDetailViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.FarmListViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.FarmMapViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.FieldAppViewModelFactory
import sd.potato.ews.fieldapp.ui.viewmodel.HomeViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.RegisterFarmViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.ReviewRequestResponseViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.SettingsViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.SyncCenterViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.TreatmentDetailViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.TreatmentListViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.VisitDetailViewModel
import sd.potato.ews.fieldapp.ui.viewmodel.VisitListViewModel

sealed class AppRoute(val route: String) {
    data object Home : AppRoute("home")
    data object FarmList : AppRoute("farms")
    data object RegisterFarm : AppRoute("farms/register")
    data object EditFarm : AppRoute("farms/edit/{farmId}") {
        fun createRoute(farmId: String) = "farms/edit/$farmId"
    }
    data object FarmDetail : AppRoute("farms/detail/{farmId}") {
        fun createRoute(farmId: String) = "farms/detail/$farmId"
    }
    data object FarmMap : AppRoute("farms/map/{farmId}?visitId={visitId}") {
        fun createRoute(farmId: String, visitId: String? = null): String {
            return if (visitId.isNullOrBlank()) "farms/map/$farmId" else "farms/map/$farmId?visitId=$visitId"
        }
    }
    data object VisitList : AppRoute("farms/{farmId}/visits") {
        fun createRoute(farmId: String) = "farms/$farmId/visits"
    }
    data object NewVisit : AppRoute("farms/{farmId}/visits/new") {
        fun createRoute(farmId: String) = "farms/$farmId/visits/new"
    }
    data object VisitDetail : AppRoute("farms/{farmId}/visits/detail/{visitId}") {
        fun createRoute(farmId: String, visitId: String) = "farms/$farmId/visits/detail/$visitId"
    }
    data object ExpertRequests : AppRoute("expert-requests")
    data object ReviewRequestResponse : AppRoute("expert-requests/{requestId}") {
        fun createRoute(requestId: String) = "expert-requests/$requestId"
    }
    data object TreatmentList : AppRoute("farms/{farmId}/treatments") {
        fun createRoute(farmId: String) = "farms/$farmId/treatments"
    }
    data object NewTreatment : AppRoute("farms/{farmId}/treatments/new?visitId={visitId}") {
        fun createRoute(farmId: String, visitId: String? = null): String {
            return if (visitId.isNullOrBlank()) "farms/$farmId/treatments/new"
            else "farms/$farmId/treatments/new?visitId=$visitId"
        }
    }
    data object TreatmentDetail : AppRoute("farms/{farmId}/treatments/detail/{treatmentId}") {
        fun createRoute(farmId: String, treatmentId: String) =
            "farms/$farmId/treatments/detail/$treatmentId"
    }
    data object DueFollowUps : AppRoute("due-followups")
    data object SyncCenter : AppRoute("sync-center")
    data object FieldGuide : AppRoute("field-guide")
    data object Settings : AppRoute("settings")
}

@Composable
fun FieldAppNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = AppRoute.Home.route
    ) {
        composable(AppRoute.Home.route) {
            val viewModel: HomeViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            HomeScreen(
                uiState = uiState,
                onSaveInitialOperator = viewModel::saveInitialOperatorProfile,
                onNavigateToRegisterFarm = { navController.navigate(AppRoute.RegisterFarm.route) },
                onNavigateToFarmList = { navController.navigate(AppRoute.FarmList.route) },
                onNavigateToExpertRequests = { navController.navigate(AppRoute.ExpertRequests.route) },
                onNavigateToDueFollowUps = { navController.navigate(AppRoute.DueFollowUps.route) },
                onNavigateToSyncCenter = { navController.navigate(AppRoute.SyncCenter.route) },
                onNavigateToFarmDetail = { farmId ->
                    navController.navigate(AppRoute.FarmDetail.createRoute(farmId))
                },
                onNavigateToFieldGuide = { navController.navigate(AppRoute.FieldGuide.route) },
                onNavigateToSettings = { navController.navigate(AppRoute.Settings.route) }
            )
        }

        composable(AppRoute.FarmList.route) {
            val viewModel: FarmListViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            FarmListScreen(
                uiState = uiState,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onStateFilterSelected = viewModel::onStateFilterSelected,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToRegisterFarm = { navController.navigate(AppRoute.RegisterFarm.route) },
                onNavigateToFarmDetail = { farmId ->
                    navController.navigate(AppRoute.FarmDetail.createRoute(farmId))
                }
            )
        }

        composable(AppRoute.RegisterFarm.route) {
            val viewModel: RegisterFarmViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            RegisterFarmScreen(
                uiState = uiState,
                onUpdateField = viewModel::updateField,
                onCaptureGpsClick = viewModel::captureCurrentGps,
                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                onSaveClick = viewModel::saveFarm,
                onNavigateBack = { navController.popBackStack() },
                onSavedNavigateToDetail = { savedId ->
                    navController.navigate(AppRoute.FarmDetail.createRoute(savedId)) {
                        popUpTo(AppRoute.RegisterFarm.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppRoute.EditFarm.route,
            arguments = listOf(navArgument("farmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId")
            val viewModel: RegisterFarmViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            RegisterFarmScreen(
                uiState = uiState,
                onUpdateField = viewModel::updateField,
                onCaptureGpsClick = viewModel::captureCurrentGps,
                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                onSaveClick = viewModel::saveFarm,
                onNavigateBack = { navController.popBackStack() },
                onSavedNavigateToDetail = {
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = AppRoute.FarmDetail.route,
            arguments = listOf(navArgument("farmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val context = LocalContext.current
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val viewModel: FarmDetailViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            FarmDetailScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEditFarm = { id ->
                    navController.navigate(AppRoute.EditFarm.createRoute(id))
                },
                onNavigateToFarmMap = { id ->
                    navController.navigate(AppRoute.FarmMap.createRoute(id))
                },
                onNavigateToVisits = { id ->
                    navController.navigate(AppRoute.VisitList.createRoute(id))
                },
                onNavigateToNewVisit = { id ->
                    navController.navigate(AppRoute.NewVisit.createRoute(id))
                },
                onNavigateToTreatments = { id ->
                    navController.navigate(AppRoute.TreatmentList.createRoute(id))
                },
                onNavigateToNewTreatment = { id ->
                    navController.navigate(AppRoute.NewTreatment.createRoute(id))
                },
                onNavigateToRequestResponse = { reqId ->
                    navController.navigate(AppRoute.ReviewRequestResponse.createRoute(reqId))
                },
                onExportGeoJson = { viewModel.exportAndShareGeoJson(context) },
                onNavigateToSyncCenter = { navController.navigate(AppRoute.SyncCenter.route) }
            )
        }

        composable(
            route = AppRoute.FarmMap.route,
            arguments = listOf(
                navArgument("farmId") { type = NavType.StringType },
                navArgument("visitId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val visitId = backStackEntry.arguments?.getString("visitId")
            val viewModel: FarmMapViewModel = viewModel(
                factory = FieldAppViewModelFactory(
                    container = container,
                    farmIdArg = farmId,
                    visitIdArg = visitId
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            FarmMapScreen(
                uiState = uiState,
                onUpdateEditor = viewModel::updateEditor,
                onCaptureGpsClick = viewModel::captureCurrentGpsAndOptionallyAddVertex,
                onPermissionDenied = viewModel::onPermissionDenied,
                onCanvasTapAddPoint = viewModel::addSketchPoint,
                onUndoVertex = viewModel::undoLastVertex,
                onClearDraft = viewModel::clearDraftVertices,
                onSaveDraft = viewModel::saveCurrentDraft,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AppRoute.VisitList.route,
            arguments = listOf(navArgument("farmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val viewModel: VisitListViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            VisitListScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToNewVisit = { navController.navigate(AppRoute.NewVisit.createRoute(farmId)) },
                onNavigateToVisitDetail = { vId ->
                    navController.navigate(AppRoute.VisitDetail.createRoute(farmId, vId))
                }
            )
        }

        composable(
            route = AppRoute.NewVisit.route,
            arguments = listOf(navArgument("farmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val viewModel: VisitDetailViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId, visitIdArg = null)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            VisitDetailScreen(
                uiState = uiState,
                photoStorageManager = viewModel.photoStorageManager,
                onUpdateEditor = viewModel::updateEditor,
                onCaptureGps = viewModel::captureVisitGps,
                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                onCameraPermissionDenied = viewModel::onCameraPermissionDenied,
                onSaveVisit = viewModel::saveVisit,
                onAddSymptom = viewModel::addSymptom,
                onSaveCapturedPhoto = viewModel::saveCapturedPhoto,
                onDeletePhotoBeforeUpload = viewModel::deletePhotoBeforeUpload,
                onNavigateToFarmMapForVisit = { fId, vId ->
                    navController.navigate(AppRoute.FarmMap.createRoute(fId, vId))
                },
                onNavigateToRequestResponse = { reqId ->
                    navController.navigate(AppRoute.ReviewRequestResponse.createRoute(reqId))
                },
                onNavigateToNewTreatmentForVisit = { fId, vId ->
                    navController.navigate(AppRoute.NewTreatment.createRoute(fId, vId))
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AppRoute.VisitDetail.route,
            arguments = listOf(
                navArgument("farmId") { type = NavType.StringType },
                navArgument("visitId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val visitId = backStackEntry.arguments?.getString("visitId")
            val viewModel: VisitDetailViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId, visitIdArg = visitId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            VisitDetailScreen(
                uiState = uiState,
                photoStorageManager = viewModel.photoStorageManager,
                onUpdateEditor = viewModel::updateEditor,
                onCaptureGps = viewModel::captureVisitGps,
                onLocationPermissionDenied = viewModel::onLocationPermissionDenied,
                onCameraPermissionDenied = viewModel::onCameraPermissionDenied,
                onSaveVisit = viewModel::saveVisit,
                onAddSymptom = viewModel::addSymptom,
                onSaveCapturedPhoto = viewModel::saveCapturedPhoto,
                onDeletePhotoBeforeUpload = viewModel::deletePhotoBeforeUpload,
                onNavigateToFarmMapForVisit = { fId, vId ->
                    navController.navigate(AppRoute.FarmMap.createRoute(fId, vId))
                },
                onNavigateToRequestResponse = { reqId ->
                    navController.navigate(AppRoute.ReviewRequestResponse.createRoute(reqId))
                },
                onNavigateToNewTreatmentForVisit = { fId, vId ->
                    navController.navigate(AppRoute.NewTreatment.createRoute(fId, vId))
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppRoute.ExpertRequests.route) {
            val viewModel: ExpertRequestsViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            ExpertRequestsScreen(
                uiState = uiState,
                onSelectFilter = viewModel::selectFilter,
                onNavigateToRequestResponse = { reqId ->
                    navController.navigate(AppRoute.ReviewRequestResponse.createRoute(reqId))
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AppRoute.ReviewRequestResponse.route,
            arguments = listOf(navArgument("requestId") { type = NavType.StringType })
        ) { backStackEntry ->
            val requestId = backStackEntry.arguments?.getString("requestId").orEmpty()
            val viewModel: ReviewRequestResponseViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, requestIdArg = requestId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            ReviewRequestResponseScreen(
                uiState = uiState,
                photoStorageManager = viewModel.photoStorageManager,
                onResponseTextChange = viewModel::updateResponseText,
                onSaveSupplementalAttachment = viewModel::saveSupplementalPhotoAttachment,
                onCameraPermissionDenied = viewModel::onCameraPermissionDenied,
                onSubmitResponse = viewModel::submitResponse,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AppRoute.TreatmentList.route,
            arguments = listOf(navArgument("farmId") { type = NavType.StringType })
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val viewModel: TreatmentListViewModel = viewModel(
                factory = FieldAppViewModelFactory(container, farmIdArg = farmId)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TreatmentListScreen(
                uiState = uiState,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToNewTreatment = {
                    navController.navigate(AppRoute.NewTreatment.createRoute(farmId))
                },
                onNavigateToTreatmentDetail = { tId ->
                    navController.navigate(AppRoute.TreatmentDetail.createRoute(farmId, tId))
                }
            )
        }

        composable(
            route = AppRoute.NewTreatment.route,
            arguments = listOf(
                navArgument("farmId") { type = NavType.StringType },
                navArgument("visitId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val visitId = backStackEntry.arguments?.getString("visitId")
            val viewModel: TreatmentDetailViewModel = viewModel(
                factory = FieldAppViewModelFactory(
                    container = container,
                    farmIdArg = farmId,
                    visitIdArg = visitId,
                    treatmentIdArg = null
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TreatmentDetailScreen(
                uiState = uiState,
                photoStorageManager = viewModel.photoStorageManager,
                onUpdateEditor = viewModel::updateEditor,
                onSaveTreatment = viewModel::saveTreatment,
                onAddFollowUp = viewModel::addFollowUp,
                onSaveFollowUpPhoto = viewModel::saveFollowUpPhoto,
                onCameraPermissionDenied = viewModel::onCameraPermissionDenied,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = AppRoute.TreatmentDetail.route,
            arguments = listOf(
                navArgument("farmId") { type = NavType.StringType },
                navArgument("treatmentId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val farmId = backStackEntry.arguments?.getString("farmId").orEmpty()
            val treatmentId = backStackEntry.arguments?.getString("treatmentId")
            val viewModel: TreatmentDetailViewModel = viewModel(
                factory = FieldAppViewModelFactory(
                    container = container,
                    farmIdArg = farmId,
                    treatmentIdArg = treatmentId
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TreatmentDetailScreen(
                uiState = uiState,
                photoStorageManager = viewModel.photoStorageManager,
                onUpdateEditor = viewModel::updateEditor,
                onSaveTreatment = viewModel::saveTreatment,
                onAddFollowUp = viewModel::addFollowUp,
                onSaveFollowUpPhoto = viewModel::saveFollowUpPhoto,
                onCameraPermissionDenied = viewModel::onCameraPermissionDenied,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppRoute.DueFollowUps.route) {
            val viewModel: DueFollowUpsViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            DueFollowUpsScreen(
                uiState = uiState,
                onNavigateToTreatmentDetail = { farmId, treatmentId ->
                    navController.navigate(AppRoute.TreatmentDetail.createRoute(farmId, treatmentId))
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppRoute.SyncCenter.route) {
            val context = LocalContext.current
            val viewModel: SyncCenterViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            SyncCenterScreen(
                uiState = uiState,
                onSaveSyncSettings = { url, autoSync ->
                    viewModel.saveSyncSettings(context, url, autoSync)
                },
                onRunSyncNow = { viewModel.runSyncNow(context) },
                onScheduleBackgroundSync = { viewModel.scheduleBackgroundSync(context) },
                onRetryItem = { queueId, confirmPermanentOrConflict ->
                    viewModel.retryItem(queueId, confirmPermanentOrConflict)
                },
                onRetryAllFailed = viewModel::retryAllFailed,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppRoute.FieldGuide.route) {
            FieldGuideScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppRoute.Settings.route) {
            val viewModel: SettingsViewModel = viewModel(
                factory = FieldAppViewModelFactory(container)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            SettingsScreen(
                uiState = uiState,
                onSaveProfile = viewModel::saveProfile,
                onExportLocalBackup = viewModel::exportLocalBackup,
                onExportCsvReport = viewModel::exportCsvReport,
                onClearTempCache = viewModel::clearTempPreviewCache,
                onNavigateToFieldGuide = { navController.navigate(AppRoute.FieldGuide.route) },
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
