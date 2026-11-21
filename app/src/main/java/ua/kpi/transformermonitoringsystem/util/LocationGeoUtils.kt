package ua.kpi.transformermonitoringsystem.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import org.osmdroid.util.GeoPoint
import ua.kpi.transformermonitoringsystem.shared.core.ITransformer
import java.util.Locale

object LocationGeoUtils {
    // Координати за замовчуванням (Київ, район КПІ) на випадок відсутності GPS
    val DEFAULT_KYIV_CENTER = GeoPoint(50.449820, 30.459630)

    val LOCATION_PERMISSIONS = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private val COORDS_REGEX = Regex(
        """^\s*\(?\s*(-?\d{1,2}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)\s*\)?\s*$"""
    )

    fun parseCoordinates(rawLocation: String): GeoPoint? {
        val match = COORDS_REGEX.matchEntire(rawLocation) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lng = match.groupValues[2].toDoubleOrNull() ?: return null
        return if (lat in -90.0..90.0 && lng in -180.0..180.0) {
            GeoPoint(lat, lng)
        } else {
            null
        }
    }

    fun formatCoordinates(geoPoint: GeoPoint): String =
        String.format(Locale.US, "%.6f, %.6f", geoPoint.latitude, geoPoint.longitude)

    fun hasLocationPermission(context: Context): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fineGranted || coarseGranted
    }

    /**
     * Асинхронне отримання поточних GPS-координат пристрою через FusedLocationProviderClient.
     */
    @SuppressLint("MissingPermission")
    fun fetchCurrentDeviceLocation(
        context: Context,
        onSuccess: (GeoPoint) -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (!hasLocationPermission(context)) {
            onFailure("Немає дозволу на доступ до геолокації")
            return
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val cancellationTokenSource = CancellationTokenSource()

        fusedClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        ).addOnSuccessListener { location ->
            if (location != null) {
                onSuccess(GeoPoint(location.latitude, location.longitude))
            } else {
                // Резервна спроба отримати останню відому позицію
                fusedClient.lastLocation
                    .addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            onSuccess(GeoPoint(lastLoc.latitude, lastLoc.longitude))
                        } else {
                            onFailure("Не вдалося визначити GPS-координати. Увімкніть геолокацію на пристрої.")
                        }
                    }
                    .addOnFailureListener { e ->
                        onFailure(e.localizedMessage ?: "Помилка отримання GPS-координат")
                    }
            }
        }.addOnFailureListener { e ->
            onFailure(e.localizedMessage ?: "Помилка служби геолокації")
        }
    }
}

fun String.toGeoPointOrNull(): GeoPoint? = LocationGeoUtils.parseCoordinates(this)

fun String.toLatLngOrNull(): GeoPoint? = toGeoPointOrNull()

fun GeoPoint.toLocationString(): String = LocationGeoUtils.formatCoordinates(this)

val ITransformer.coordinates: GeoPoint?
    get() = location.toGeoPointOrNull()

val ITransformer.hasCoordinates: Boolean
    get() = coordinates != null
