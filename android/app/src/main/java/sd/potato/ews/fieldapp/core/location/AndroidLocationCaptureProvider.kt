package sd.potato.ews.fieldapp.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Offline-capable native Android [LocationManager] implementation.
 *
 * Prefers [LocationManager.GPS_PROVIDER] for true GNSS accuracy in rural Sudan fields
 * and records the exact provider name and reported accuracy in meters without inflating precision.
 */
class AndroidLocationCaptureProvider(
    context: Context
) : LocationCaptureProvider {

    private val appContext = context.applicationContext
    private val locationManager: LocationManager? =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    override fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    override fun isLocationEnabled(): Boolean {
        val manager = locationManager ?: return false
        val gpsEnabled = runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        val networkEnabled = runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }
            .getOrDefault(false)
        return gpsEnabled || networkEnabled
    }

    @SuppressLint("MissingPermission")
    override suspend fun captureSingleFix(timeoutMs: Long): LocationCaptureResult {
        if (!hasLocationPermission()) {
            return LocationCaptureResult.PermissionDenied
        }
        val manager = locationManager
            ?: return LocationCaptureResult.Error("خدمة الموقع غير متوفرة على هذا الجهاز")
        if (!isLocationEnabled()) {
            return LocationCaptureResult.ProviderDisabled
        }

        val lastKnown = readBestLastKnownFix(manager)
        val gpsAvailable = runCatching {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        }.getOrDefault(false)
        val networkAvailable = runCatching {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)

        val liveFix = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<GeoFix?> { continuation ->
                var resumed = false

                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (!resumed && continuation.isActive) {
                            resumed = true
                            runCatching { manager.removeUpdates(this) }
                            continuation.resume(location.toGeoFix())
                        }
                    }

                    @Deprecated("Required for API < 29 compatibility")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }

                val requestedAny = runCatching {
                    var registered = false
                    if (gpsAvailable) {
                        manager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        registered = true
                    }
                    if (networkAvailable) {
                        manager.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        registered = true
                    }
                    registered
                }.getOrDefault(false)

                if (!requestedAny && !resumed && continuation.isActive) {
                    resumed = true
                    continuation.resume(null)
                }

                continuation.invokeOnCancellation {
                    runCatching { manager.removeUpdates(listener) }
                }
            }
        }

        return when {
            liveFix != null -> LocationCaptureResult.Success(liveFix)
            else -> LocationCaptureResult.Timeout(lastKnownFix = lastKnown)
        }
    }

    @SuppressLint("MissingPermission")
    private fun readBestLastKnownFix(manager: LocationManager): GeoFix? {
        val candidates = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
        return candidates
            .minByOrNull { loc -> if (loc.hasAccuracy()) loc.accuracy else Float.MAX_VALUE }
            ?.toGeoFix()
    }

    private fun Location.toGeoFix(): GeoFix = GeoFix.fromRaw(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        capturedAtEpochMs = if (time > 0L) time else System.currentTimeMillis(),
        providerName = provider ?: "unknown"
    )
}
