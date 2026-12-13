package com.sakinah.deen.domain.astronomy

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val countryName: String,
    val isFromGps: Boolean,
    /** ISO 3166-1 alpha-2 code, used to pick the country's Sunni calculation authority. */
    val countryCode: String = "",
    /** When this fix was obtained/saved; 0 for a legacy record without a timestamp. */
    val timestampMillis: Long = 0L,
    /** "gps" or "manual" — how the coordinates were produced. */
    val source: String = "gps",
    /** Horizontal accuracy of the fix in metres, when the provider reported one. */
    val accuracyMeters: Float? = null
) {
    /** Age in millis, or null when no timestamp was recorded. */
    fun ageMillis(nowMillis: Long = System.currentTimeMillis()): Long? =
        if (timestampMillis <= 0L) null else (nowMillis - timestampMillis).coerceAtLeast(0L)

    /**
     * True when this fix is older than [maxAgeMillis]. Stale coordinates must not be shown as
     * a current GPS position without saying so.
     */
    fun isStale(
        maxAgeMillis: Long = UserLocationProvider.CACHED_LOCATION_MAX_AGE_MS,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val age = ageMillis(nowMillis) ?: return false
        return age > maxAgeMillis
    }
}

class UserLocationProvider(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "sakinah_location_prefs"
        private const val KEY_LAT = "saved_latitude"
        private const val KEY_LON = "saved_longitude"
        private const val KEY_LAT_BITS = "saved_latitude_bits"
        private const val KEY_LON_BITS = "saved_longitude_bits"
        private const val KEY_CITY = "saved_city"
        private const val KEY_COUNTRY = "saved_country"
        private const val KEY_COUNTRY_CODE = "saved_country_code"
        private const val KEY_TIMESTAMP = "saved_timestamp_millis"
        private const val KEY_SOURCE = "saved_source"

        /** A cached fix older than this is not considered a usable "current" location. */
        private const val LAST_LOCATION_MAX_AGE_MS = 5 * 60 * 1000L

        /** How long a cached location may be presented as current in the UI. */
        const val CACHED_LOCATION_MAX_AGE_MS = 6L * 60 * 60 * 1000

        // Defaults to Makkah al-Mukarramah if permissions are denied and no cache exists
        val DEFAULT_MAKKAH = ResolvedLocation(
            latitude = 21.4225,
            longitude = 39.8262,
            cityName = "Makkah",
            countryName = "Saudi Arabia",
            isFromGps = false,
            countryCode = "SA"
        )
    }

    private val fusedClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getFreshOrCachedLocation(forceFresh: Boolean = false): ResolvedLocation {
        if (!hasLocationPermission()) {
            return getCachedLocation() ?: DEFAULT_MAKKAH
        }

        val freshCoords: Triple<Double, Double, Float?>? = requestFreshCoordinates(forceFresh)
        return if (freshCoords != null) {
            val (lat, lon, accuracy) = freshCoords
            val area = areaForFix(lat, lon, getCachedLocation(), forceFresh = forceFresh)
            val resolved = ResolvedLocation(
                latitude = lat,
                longitude = lon,
                cityName = area.city,
                countryName = area.countryName,
                isFromGps = true,
                countryCode = area.countryCode,
                timestampMillis = System.currentTimeMillis(),
                source = "gps",
                accuracyMeters = accuracy
            )
            saveCachedLocation(resolved)
            resolved
        } else {
            getCachedLocation() ?: DEFAULT_MAKKAH
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshCoordinates(
        forceFresh: Boolean = false
    ): Triple<Double, Double, Float?>? {
        if (!forceFresh) {
            val last = awaitLastLocationIfRecent()
            if (last != null) return last
        }
        return awaitCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, forceFresh)
            ?: awaitCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, forceFresh)
            ?: if (forceFresh) awaitLastLocationIfRecent() else null
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLastLocationIfRecent(): Triple<Double, Double, Float?>? =
        suspendCancellableCoroutine { cont ->
            try {
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val age = if (loc != null) System.currentTimeMillis() - loc.time else Long.MAX_VALUE
                    if (loc != null && age in 0..LAST_LOCATION_MAX_AGE_MS) {
                        cont.resume(Triple(loc.latitude, loc.longitude, loc.accuracy))
                    } else {
                        cont.resume(null)
                    }
                }.addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private suspend fun awaitCurrentLocation(
        priority: Int,
        forceFresh: Boolean = false
    ): Triple<Double, Double, Float?>? = withTimeoutOrNull(9_000L) {
        suspendCancellableCoroutine { cont ->
            val tokenSource = CancellationTokenSource()
            cont.invokeOnCancellation { tokenSource.cancel() }
            try {
                val request = CurrentLocationRequest.Builder()
                    .setPriority(priority)
                    .setDurationMillis(8_000L)
                    .apply { if (forceFresh) setMaxUpdateAgeMillis(0L) }
                    .build()
                fusedClient.getCurrentLocation(request, tokenSource.token)
                    .addOnSuccessListener { fresh ->
                        if (cont.isActive) {
                            cont.resume(fresh?.let { Triple(it.latitude, it.longitude, it.accuracy) })
                        }
                    }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                    .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    /**
     * Names for a fresh fix. A small drift inside the same place reuses the saved city and
     * country; a real move is re-geocoded so the header and the country's authority follow
     * the reader instead of staying on the old country.
     */
    private suspend fun areaForFix(
        latitude: Double,
        longitude: Double,
        cached: ResolvedLocation?,
        forceFresh: Boolean = false
    ): AreaNames {
        val canReuseCached = cached != null &&
            cached.cityName.isNotBlank() &&
            cached.countryCode.isNotBlank() &&
            !LocationDistance.isSignificantMove(
                cached.latitude, cached.longitude, latitude, longitude
            )
        if (!forceFresh && canReuseCached) {
            return AreaNames(cached!!.cityName, cached.countryName, cached.countryCode)
        }
        val freshArea = resolveArea(latitude, longitude)
        return if (freshArea.countryCode.isBlank() && canReuseCached) {
            AreaNames(cached!!.cityName, cached.countryName, cached.countryCode)
        } else {
            freshArea
        }
    }

    suspend fun resolveCityName(latitude: Double, longitude: Double): Pair<String, String> {
        val area = resolveArea(latitude, longitude)
        return Pair(area.city, area.countryName)
    }

    /** City, country name and ISO country code for a coordinate pair. */
    suspend fun resolveArea(latitude: Double, longitude: Double): AreaNames =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocodeAsync(geocoder, latitude, longitude)
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
                val city = address?.locality ?: address?.subAdminArea ?: address?.adminArea ?: "Local Area"
                AreaNames(
                    city = city,
                    countryName = address?.countryName ?: "",
                    countryCode = address?.countryCode.orEmpty().uppercase(Locale.US)
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AreaNames(city = "Detected Location", countryName = "", countryCode = "")
            }
        }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun geocodeAsync(
        geocoder: Geocoder,
        latitude: Double,
        longitude: Double
    ): android.location.Address? = suspendCancellableCoroutine { cont ->
        val listener = Geocoder.GeocodeListener { addresses ->
            if (cont.isActive) cont.resume(addresses.firstOrNull())
        }
        try {
            geocoder.getFromLocation(latitude, longitude, 1, listener)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (cont.isActive) cont.resume(null)
        }
    }

    fun getCachedLocation(): ResolvedLocation? {
        if (!prefs.contains(KEY_LAT_BITS) && !prefs.contains(KEY_LAT)) return null
        val lat = readDouble(KEY_LAT_BITS, KEY_LAT) ?: return null
        val lon = readDouble(KEY_LON_BITS, KEY_LON) ?: return null
        // A junk pair persisted by an older build must not become a timetable input.
        val sane = LocationValidator.sanitize(lat, lon) ?: return null
        val city = prefs.getString(KEY_CITY, "Saved Location") ?: "Saved Location"
        val country = prefs.getString(KEY_COUNTRY, "") ?: ""
        val countryCode = prefs.getString(KEY_COUNTRY_CODE, "") ?: ""
        val source = prefs.getString(KEY_SOURCE, "") ?: ""
        return ResolvedLocation(
            latitude = sane.first,
            longitude = sane.second,
            cityName = city,
            countryName = country,
            isFromGps = source == "gps",
            countryCode = countryCode,
            timestampMillis = prefs.getLong(KEY_TIMESTAMP, 0L),
            source = source.ifBlank { "cached" }
        )
    }

    /** The cached fix only when it is still fresh enough to count as "current". */
    fun getCachedLocationIfFresh(
        maxAgeMillis: Long = CACHED_LOCATION_MAX_AGE_MS,
        nowMillis: Long = System.currentTimeMillis()
    ): ResolvedLocation? = getCachedLocation()?.takeIf { !it.isStale(maxAgeMillis, nowMillis) }

    /** Age of the cached fix for the UI, or null when there is no timestamped cache. */
    fun cachedLocationAgeMillis(nowMillis: Long = System.currentTimeMillis()): Long? =
        getCachedLocation()?.ageMillis(nowMillis)

    private fun readDouble(bitsKey: String, legacyFloatKey: String): Double? {
        return if (prefs.contains(bitsKey)) {
            Double.fromBits(prefs.getLong(bitsKey, 0L))
        } else {
            @Suppress("DEPRECATION")
            prefs.getFloat(legacyFloatKey, 0f).toDouble()
        }
    }

    /**
     * The single write boundary for cached fixes. Invalid coordinates are rejected here, so a
     * fresh GPS fix, a cached fix and a manual entry can never persist `(0,0)`, NaN or an
     * out-of-range pair.
     */
    fun saveCachedLocation(location: ResolvedLocation): Boolean {
        val sane = LocationValidator.sanitize(location.latitude, location.longitude) ?: return false
        val stamp = location.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        prefs.edit {
            putLong(KEY_LAT_BITS, sane.first.toRawBits())
            putLong(KEY_LON_BITS, sane.second.toRawBits())
            putString(KEY_CITY, location.cityName)
            putString(KEY_COUNTRY, location.countryName)
            putString(KEY_COUNTRY_CODE, location.countryCode)
            putLong(KEY_TIMESTAMP, stamp)
            putString(KEY_SOURCE, location.source.ifBlank { if (location.isFromGps) "gps" else "cached" })
        }
        return true
    }
}

/**
 * Great-circle distance between fixes, used to decide whether a new fix is a new place.
 * Pure Kotlin so the threshold can be unit tested without Android.
 */
object LocationDistance {

    /** A move of this many metres or more is a new place: re-geocode and re-map the method. */
    const val SIGNIFICANT_MOVE_METERS: Double = 5_000.0

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun metersBetween(
        latitude: Double,
        longitude: Double,
        otherLatitude: Double,
        otherLongitude: Double
    ): Double {
        if (!latitude.isFinite() || !longitude.isFinite() ||
            !otherLatitude.isFinite() || !otherLongitude.isFinite()
        ) {
            return Double.POSITIVE_INFINITY
        }
        val deltaLat = Math.toRadians(otherLatitude - latitude)
        val deltaLon = Math.toRadians(otherLongitude - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(otherLatitude)
        val sinDLat = Math.sin(deltaLat / 2.0)
        val sinDLon = Math.sin(deltaLon / 2.0)
        val a = sinDLat * sinDLat +
            Math.cos(lat1) * Math.cos(lat2) * sinDLon * sinDLon
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun isSignificantMove(
        latitude: Double,
        longitude: Double,
        otherLatitude: Double,
        otherLongitude: Double
    ): Boolean = metersBetween(latitude, longitude, otherLatitude, otherLongitude) >=
        SIGNIFICANT_MOVE_METERS
}

/** Reverse-geocoded place names for a coordinate pair. */
data class AreaNames(
    val city: String,
    val countryName: String,
    val countryCode: String
)
