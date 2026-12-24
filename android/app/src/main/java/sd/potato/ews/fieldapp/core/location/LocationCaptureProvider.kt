package sd.potato.ews.fieldapp.core.location

import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.LocationQualityPolicy

/**
 * Single captured GNSS/Location fix with honest metadata.
 */
data class GeoFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAtEpochMs: Long,
    val providerName: String,
    val suggestedQuality: LocationQuality
) {
    fun toGeoPoint(): GeoPoint = GeoPoint(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        capturedAtEpochMs = capturedAtEpochMs
    )

    companion object {
        fun fromRaw(
            latitude: Double,
            longitude: Double,
            accuracyMeters: Float?,
            capturedAtEpochMs: Long,
            providerName: String
        ): GeoFix = GeoFix(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            capturedAtEpochMs = capturedAtEpochMs,
            providerName = providerName,
            suggestedQuality = LocationQualityPolicy.suggestConservativeQuality(accuracyMeters)
        )
    }
}

sealed class LocationCaptureResult {
    data class Success(val fix: GeoFix) : LocationCaptureResult()
    data object PermissionDenied : LocationCaptureResult()
    data object ProviderDisabled : LocationCaptureResult()
    data class Timeout(val lastKnownFix: GeoFix? = null) : LocationCaptureResult()
    data class Error(val arabicMessage: String) : LocationCaptureResult()
}

/**
 * Pluggable location acquisition contract.
 *
 * Default implementation uses native Android [android.location.LocationManager] offline
 * with zero dependency on Google Play Services or paid SDKs.
 */
interface LocationCaptureProvider {
    fun hasLocationPermission(): Boolean
    fun isLocationEnabled(): Boolean
    suspend fun captureSingleFix(timeoutMs: Long = 15_000L): LocationCaptureResult
}
