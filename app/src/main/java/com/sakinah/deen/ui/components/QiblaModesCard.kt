package com.sakinah.deen.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import com.sakinah.deen.data.prefs.SakinahPreferences
import com.sakinah.deen.domain.astronomy.ResolvedLocation
import com.sakinah.deen.domain.astronomy.UserLocationProvider
import com.sakinah.deen.domain.qibla.CompassSensorState
import com.sakinah.deen.domain.qibla.QIBLA_TILT_THRESHOLD_DEG
import com.sakinah.deen.domain.qibla.QiblaAction
import com.sakinah.deen.domain.qibla.QiblaMath
import com.sakinah.deen.domain.qibla.QiblaPermissionState
import com.sakinah.deen.domain.qibla.QiblaStatus
import com.sakinah.deen.domain.qibla.QiblaUiState
import com.sakinah.deen.domain.qibla.rememberTrueNorthCompassState
import com.sakinah.deen.ui.theme.DaifAmber
import com.sakinah.deen.ui.theme.SahihGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class QiblaMode(val label: String) {
    COMPASS("Compass"),
    MAP("Map"),
    SUN("Sun")
}

/** Remembers that the location permission was actually requested, to tell a permanent denial from a first ask. */
private const val QIBLA_PERMISSION_PREFS = "qibla_permission_state"
private const val KEY_LOCATION_PERMISSION_REQUESTED = "location_permission_requested"

/** OpenStreetMap tile layer: a North-up 3x3 grid centred on the user's exact coordinates. */
private val OSM_TILE_URL = "https://tile.openstreetmap.org/%d/%d/%d.png"
private const val OSM_TILE_ZOOM = 17
private const val OSM_MIN_ZOOM = 15
private const val OSM_MAX_ZOOM = 19
private const val OSM_TILE_SIZE_PX = 256
private const val OSM_TILE_RADIUS = 1
private const val OSM_USER_AGENT = "ImanCore-Android/1.0 (support@insightsltd.com)"
private const val OSM_TILE_CACHE_MAX_BYTES = 12 * 1024 * 1024
private const val OSM_TILE_TIMEOUT_MS = 12_000L

/** Highlight the facing cone and Qibla ray once they agree within this tolerance. */
private const val MAP_ALIGNMENT_TOLERANCE_DEG = 5f
private const val MAP_FACING_CONE_HALF_ANGLE_DEG = 18f

@Composable
fun QiblaModesCard(
    latitude: Double,
    longitude: Double,
    cityName: String,
    modifier: Modifier = Modifier,
    /** False while the app has no usable coordinates yet (cold start / no permission). */
    locationAvailable: Boolean = true
) {
    // Open on the True-North compass: it works offline and needs no tile downloads.
    var mode by rememberSaveable { mutableStateOf(QiblaMode.COMPASS) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshedLocation by remember { mutableStateOf<ResolvedLocation?>(null) }
    var isRefreshingLocation by remember { mutableStateOf(false) }
    var locationRefreshError by remember { mutableStateOf<String?>(null) }
    var mapZoom by rememberSaveable { mutableIntStateOf(OSM_TILE_ZOOM) }
    var mapPan by remember { mutableStateOf(Offset.Zero) }
    var lineStretch by rememberSaveable { mutableFloatStateOf(1f) }

    suspend fun refreshGps() {
        if (isRefreshingLocation) return
        isRefreshingLocation = true
        locationRefreshError = null
        val result = runCatching {
            withContext(Dispatchers.IO) { UserLocationProvider(context).getFreshOrCachedLocation() }
        }
        result.onSuccess { loc ->
            if (isValidCoordinates(loc.latitude, loc.longitude)) {
                refreshedLocation = loc
                mapPan = Offset.Zero
                withContext(Dispatchers.IO) {
                    val label = listOf(loc.cityName, loc.countryName)
                        .filter { it.isNotBlank() }.joinToString(", ")
                    val prefs = SakinahPreferences(context)
                    prefs.saveLocation(loc.latitude, loc.longitude, label)
                    if (loc.isFromGps) prefs.locationSource = SakinahPreferences.LOCATION_SOURCE_GPS
                }
            } else {
                locationRefreshError = "Could not get a precise location"
            }
        }.onFailure {
            locationRefreshError = "Could not refresh location"
        }
        isRefreshingLocation = false
    }

    // A fresh high-accuracy fix on first open: saved/manual coordinates are kept untouched
    // when location services are off or permission was denied.
    LaunchedEffect(Unit) {
        if (hasLocationPermission(context) && isLocationEnabled(context)) refreshGps()
    }

    // Fall back to the saved Salah city so the Qibla view never hangs on (0, 0) while GPS is
    // slow or unavailable; the map/compass then use the last known usable coordinates.
    val baseLatitude = if (locationAvailable && isValidCoordinates(latitude, longitude)) {
        latitude
    } else {
        SakinahPreferences(context).locationCoordinates?.first ?: latitude
    }
    val baseLongitude = if (locationAvailable && isValidCoordinates(latitude, longitude)) {
        longitude
    } else {
        SakinahPreferences(context).locationCoordinates?.second ?: longitude
    }
    val effectiveLatitude = refreshedLocation?.latitude ?: baseLatitude
    val effectiveLongitude = refreshedLocation?.longitude ?: baseLongitude
    val effectiveCityName = refreshedLocation?.let { loc ->
        listOf(loc.cityName, loc.countryName).filter { it.isNotBlank() }.joinToString(", ")
    }?.ifBlank { null } ?: cityName

    // Shadow the incoming coordinates with the resolved, usable ones for the rest of the card.
    val latitude = effectiveLatitude
    val longitude = effectiveLongitude

    var permission by remember { mutableStateOf(currentPermissionState(context)) }
    var permissionRequestInFlight by remember { mutableStateOf(false) }
    var locationServicesEnabled by remember { mutableStateOf(isLocationEnabled(context)) }

    val activity = context.findActivity()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionRequestInFlight = false
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            hasLocationPermission(context)
        permission = when {
            granted -> QiblaPermissionState.GRANTED
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) -> QiblaPermissionState.DENIED
            else -> QiblaPermissionState.PERMANENTLY_DENIED
        }
    }

    // Permission and the system location toggle can both change while the user is in Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permission = currentPermissionState(context)
        locationServicesEnabled = isLocationEnabled(context)
    }

    val onAction: (QiblaAction) -> Unit = { action ->
        when (action) {
            QiblaAction.GRANT_PERMISSION -> {
                permissionRequestInFlight = true
                context.applicationContext
                    .getSharedPreferences(QIBLA_PERMISSION_PREFS, Context.MODE_PRIVATE)
                    .edit { putBoolean(KEY_LOCATION_PERMISSION_REQUESTED, true) }
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }

            QiblaAction.OPEN_SETTINGS -> {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                runCatching { context.startActivity(intent) }
            }

            QiblaAction.ENABLE_LOCATION -> {
                runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            }

            // Sensor states recover on their own; the banner disappears with the next reading.
            QiblaAction.RETRY -> Unit
        }
    }

    val qiblaBearing = remember(latitude, longitude) { QiblaMath.qiblaBearingDegrees(latitude, longitude) }
    val distanceKm = remember(latitude, longitude) { QiblaMath.distanceToKaabaKm(latitude, longitude) }
    val cardinal = remember(qiblaBearing) { QiblaMath.cardinalDirection(qiblaBearing) }

    // The Map tab draws a live facing cone, so it needs the same true-north azimuth as Compass.
    // Sun mode and leaving the Qibla tab still release the magnetometer.
    val sensorState = rememberTrueNorthCompassState(
        latitude = latitude,
        longitude = longitude,
        enabled = mode == QiblaMode.COMPASS || mode == QiblaMode.MAP
    )

    // Show facing direction whenever we have a real compass reading. If quality is poor,
    // the cone still helps orientation; the compass panel surfaces calibration/tilt issues.
    val mapFacingAzimuth = sensorState
        .takeIf { it.hasReading && it.hasSensor }
        ?.trueNorthAzimuth

    val status = QiblaStatus(
        permission = permission,
        permissionRequestInFlight = permissionRequestInFlight,
        locationServicesEnabled = locationServicesEnabled,
        hasCoordinates = locationAvailable,
        hasSensor = sensorState.hasSensor,
        accuracy = sensorState.accuracy,
        tiltDeg = sensorState.tiltDeg,
        headingDeg = sensorState.trueNorthAzimuth,
        qiblaBearingDeg = qiblaBearing,
        distanceKm = distanceKm,
        magneticInterference = sensorState.isMagneticInterference
    )
    val uiState = remember(status) { status.toUiState() }

    val haptic = LocalHapticFeedback.current
    LaunchedEffect(uiState is QiblaUiState.NearAligned) {
        if (uiState is QiblaUiState.NearAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    SakinahCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Qibla Compass · $effectiveCityName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${qiblaBearing.roundToInt()}° $cardinal · $distanceKm km to Makkah",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val locationMeta = refreshedLocation?.let { loc ->
                    when {
                        !loc.isFromGps -> "Saved location"
                        loc.accuracyMeters != null -> "GPS accuracy ±${loc.accuracyMeters.roundToInt()} m"
                        else -> "Precise GPS location"
                    }
                } ?: if (locationAvailable && isValidCoordinates(latitude, longitude)) {
                    "Using current location · refresh for GPS accuracy"
                } else "Using saved/fallback location"
                Text(
                    text = locationMeta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                StatusBadge(
                    text = when (mode) {
                        QiblaMode.MAP -> "Magnet-Free"
                        QiblaMode.COMPASS -> "True North"
                        QiblaMode.SUN -> "Solar"
                    },
                    accentColor = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { scope.launch { refreshGps() } },
                    enabled = !isRefreshingLocation
                ) {
                    if (isRefreshingLocation) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(if (isRefreshingLocation) "Refreshing" else "Refresh GPS", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (locationRefreshError != null) {
            Text(
                text = locationRefreshError ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SegmentedPillBar(
            options = QiblaMode.entries,
            selected = mode,
            labelProvider = { it.label },
            onSelect = { mode = it }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // A missing location breaks every mode, so the CTA sits above the mode content.
        if (uiState.isLocationRelated) {
            QiblaStateBanner(uiState = uiState, onAction = onAction)
            Spacer(modifier = Modifier.height(12.dp))
        }

        when (mode) {
            QiblaMode.MAP -> QiblaMapView(
                latitude = latitude,
                longitude = longitude,
                qiblaBearing = qiblaBearing,
                distanceKm = distanceKm,
                facingAzimuthDeg = mapFacingAzimuth,
                zoom = mapZoom,
                onZoomChange = { mapZoom = it.coerceIn(OSM_MIN_ZOOM, OSM_MAX_ZOOM) },
                pan = mapPan,
                onPanChange = { mapPan = it },
                lineStretch = lineStretch,
                onLineStretchChange = { lineStretch = it.coerceIn(0.55f, 1.3f) },
                onRecenter = {
                    mapPan = Offset.Zero
                    mapZoom = OSM_TILE_ZOOM
                    lineStretch = 1f
                    scope.launch { refreshGps() }
                }
            )

            QiblaMode.COMPASS -> QiblaCompassPanel(
                uiState = uiState,
                status = status,
                sensorState = sensorState,
                onAction = onAction
            )

            QiblaMode.SUN -> QiblaSunDial(
                latitude = latitude,
                longitude = longitude,
                qiblaBearing = qiblaBearing
            )
        }
    }
}

/* ---------------------------------------------------------------------------------------- */
/* Compass mode                                                                              */
/* ---------------------------------------------------------------------------------------- */

@Composable
private fun QiblaCompassPanel(
    uiState: QiblaUiState,
    status: QiblaStatus,
    sensorState: CompassSensorState,
    onAction: (QiblaAction) -> Unit
) {
    val reading = status.reading
    val hasBearing = status.hasCoordinates
    val heading = sensorState.trueNorthAzimuth
    val targetQibla = (status.qiblaBearingDeg - heading + 360f) % 360f

    // Unwrap the heading so 359° -> 1° animates one degree clockwise instead of a full turn.
    var unwrappedHeading by remember { mutableFloatStateOf(heading) }
    LaunchedEffect(heading) {
        unwrappedHeading += shortestAngleDelta(unwrappedHeading, heading)
    }
    val animatedHeading by animateFloatAsState(unwrappedHeading, tween(180), label = "qibla_heading")
    val animatedQibla by animateFloatAsState(
        targetValue = if (hasBearing) targetQibla else 0f,
        animationSpec = tween(180),
        label = "qibla_needle"
    )

    val aligned = uiState is QiblaUiState.NearAligned
    val primaryColor = if (aligned) SahihGreen else MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outline
    val spokenSummary = buildSpokenSummary(uiState, status)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = spokenSummary },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (uiState !is QiblaUiState.Ready && uiState !is QiblaUiState.NearAligned &&
            !uiState.isLocationRelated
        ) {
            QiblaStateBanner(uiState = uiState, onAction = onAction)
        }

        Canvas(modifier = Modifier.size(200.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 12f
            drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(width = 3f))

            // Fixed north marker on the rose; the arrow rotates against the true-north heading.
            rotate(degrees = -animatedHeading, pivot = center) {
                drawLine(
                    color = Color.Red.copy(alpha = 0.7f),
                    start = Offset(center.x, center.y - radius + 12f),
                    end = Offset(center.x, center.y - radius + 28f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            if (hasBearing && sensorState.hasSensor) {
                rotate(degrees = animatedQibla, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - radius + 22f)
                        lineTo(center.x - 14f, center.y + 18f)
                        lineTo(center.x, center.y + 6f)
                        lineTo(center.x + 14f, center.y + 18f)
                        close()
                    }
                    drawPath(path = path, color = primaryColor)
                }
            }
        }

        Text(
            text = when {
                !sensorState.hasSensor -> "No compass sensor — use Map or Sun mode"
                !hasBearing -> "Set a location to see the Qibla needle"
                aligned -> "Aligned with the Qibla (${status.qiblaBearingDeg.roundToInt()}°)"
                else -> reading.turnInstruction
            },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (aligned) FontWeight.SemiBold else FontWeight.Normal,
            color = if (aligned) SahihGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        // Exact numbers are always on screen (audit #49), never just a needle.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            QiblaMetric("HEADING", if (sensorState.hasSensor) "${heading.roundToInt()}°" else "—")
            QiblaMetric("QIBLA", if (hasBearing) "${status.qiblaBearingDeg.roundToInt()}°" else "—")
            QiblaMetric("ACCURACY", sensorState.accuracy.label)
        }

        Text(
            text = "${status.distanceKm} km to Makkah · tilt ${sensorState.tiltDeg.roundToInt()}°",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (reading.isHeadingUnreliable || sensorState.isMagneticInterference) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = DaifAmber.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Magnetic interference: the needle can flip 180°. Move away from metal, " +
                        "speakers or a magnetic case, recalibrate with a figure-8, or switch to Map / Sun mode.",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = DaifAmber
                )
            }
        }
    }
}

/** TalkBack/VoiceOver summary: bearing, heading, accuracy and the turn to make (audit #50). */
private fun buildSpokenSummary(uiState: QiblaUiState, status: QiblaStatus): String {
    val reading = status.reading
    return buildString {
        append("Qibla compass. ")
        if (status.hasCoordinates) {
            append("Qibla bearing ${status.qiblaBearingDeg.roundToInt()} degrees. ")
            append("${status.distanceKm} kilometres to Makkah. ")
        }
        if (status.hasSensor) {
            append("Current heading ${status.headingDeg.roundToInt()} degrees. ")
            append("Sensor accuracy ${status.accuracy.label}. ")
        }
        append(uiState.message)
    }
}

@Composable
private fun QiblaMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Banner + CTA for the current state, so no state fails silently (audit #45). */
@Composable
private fun QiblaStateBanner(uiState: QiblaUiState, onAction: (QiblaAction) -> Unit) {
    val isError = uiState is QiblaUiState.Error
    val accent = when {
        isError -> MaterialTheme.colorScheme.error
        uiState is QiblaUiState.Ready || uiState is QiblaUiState.Idle -> MaterialTheme.colorScheme.primary
        else -> DaifAmber
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = uiState.message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            uiState.action?.let { action ->
                TextButton(onClick = { onAction(action) }) {
                    Text(text = actionLabel(action), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun actionLabel(action: QiblaAction): String = when (action) {
    QiblaAction.GRANT_PERMISSION -> "Grant location"
    QiblaAction.OPEN_SETTINGS -> "Open settings"
    QiblaAction.ENABLE_LOCATION -> "Turn on"
    QiblaAction.RETRY -> "Retry"
}

/* ---------------------------------------------------------------------------------------- */
/* Map mode                                                                                  */
/* ---------------------------------------------------------------------------------------- */

private data class TileKey(val x: Int, val y: Int, val zoom: Int, val token: Int)

private sealed interface TileLoadResult {
    data object Loading : TileLoadResult
    data object Failed : TileLoadResult
    data class Ready(val tiles: List<LoadedOsmTile>) : TileLoadResult
}

internal data class OsmTileAnchor(
    val centerTileX: Int,
    val centerTileY: Int,
    /** Exact position of the user inside the centre tile, in tile pixels. */
    val fractionXPx: Float,
    val fractionYPx: Float
)

internal data class OsmTileSpec(val x: Int, val y: Int, val zoom: Int = OSM_TILE_ZOOM) {
    // Locale.US keeps the URL digits ASCII under any device language.
    val url: String get() = String.format(Locale.US, OSM_TILE_URL, zoom, x, y)
}

internal data class LoadedOsmTile(val spec: OsmTileSpec, val image: ImageBitmap)

/** Web Mercator tile indices plus the exact sub-tile pixel position of the given coordinates. */
internal fun osmTileAnchor(
    latitude: Double,
    longitude: Double,
    zoom: Int = OSM_TILE_ZOOM
): OsmTileAnchor {
    if (!latitude.isFinite() || !longitude.isFinite()) {
        val middle = 1 shl (zoom - 1)
        return OsmTileAnchor(middle, middle, OSM_TILE_SIZE_PX / 2f, OSM_TILE_SIZE_PX / 2f)
    }
    val tileCount = 1 shl zoom
    val safeLat = latitude.coerceIn(-85.05112878, 85.05112878)
    val safeLon = ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    val latRad = Math.toRadians(safeLat)
    val x = (safeLon + 180.0) / 360.0 * tileCount
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * tileCount
    val centerX = floor(x).toInt().coerceIn(0, tileCount - 1)
    val centerY = floor(y).toInt().coerceIn(0, tileCount - 1)
    return OsmTileAnchor(
        centerTileX = centerX,
        centerTileY = centerY,
        fractionXPx = ((x - centerX) * OSM_TILE_SIZE_PX).toFloat()
            .coerceIn(0f, OSM_TILE_SIZE_PX.toFloat()),
        fractionYPx = ((y - centerY) * OSM_TILE_SIZE_PX).toFloat()
            .coerceIn(0f, OSM_TILE_SIZE_PX.toFloat())
    )
}

/** The 3x3 tile grid around [anchor], wrapping longitudes and clamping polar latitudes. */
internal fun osmTileSpecs(
    anchor: OsmTileAnchor,
    radius: Int = OSM_TILE_RADIUS,
    zoom: Int = OSM_TILE_ZOOM
): List<OsmTileSpec> {
    val tileCount = 1 shl zoom
    return buildList {
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                val x = Math.floorMod(anchor.centerTileX + dx, tileCount)
                val y = (anchor.centerTileY + dy).coerceIn(0, tileCount - 1)
                add(OsmTileSpec(x, y, zoom))
            }
        }
    }
}

/** Signed tile distance from the centre, including across the antimeridian. */
internal fun wrappedTileDelta(x: Int, centerX: Int, zoom: Int = OSM_TILE_ZOOM): Int {
    val tileCount = 1 shl zoom
    var delta = x - centerX
    if (delta > tileCount / 2) delta -= tileCount
    if (delta < -tileCount / 2) delta += tileCount
    return delta
}

/** Smallest angle between two bearings (0..180), used for the ±5° alignment highlight. */
internal fun angularDistanceDeg(first: Float, second: Float): Float =
    abs(shortestAngleDelta(first, second))

/** True when a drag starts on the Qibla line's draggable end handle. */
private fun isNearLineHandle(
    start: Offset,
    size: androidx.compose.ui.unit.IntSize,
    bearing: Float,
    stretch: Float
): Boolean {
    val centre = Offset(size.width / 2f, size.height / 2f)
    val radius = minOf(size.width, size.height) * 0.34f * stretch
    val rad = Math.toRadians(bearing.toDouble())
    val handle = Offset(
        centre.x + sin(rad).toFloat() * radius,
        centre.y - cos(rad).toFloat() * radius
    )
    return (start - handle).getDistance() <= 44f
}

/** Small bitmap cache so panning back over the same tiles does not hit the network again. */
private object OsmTileCache {
    private val cache = object : LruCache<String, Bitmap>(OSM_TILE_CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    @Synchronized
    fun get(url: String): Bitmap? = cache.get(url)

    @Synchronized
    fun put(url: String, bitmap: Bitmap) {
        if (cache.get(url) == null) cache.put(url, bitmap)
    }
}

/** Blocking tile fetch; always called from Dispatchers.IO. */
private fun loadOsmTile(spec: OsmTileSpec): LoadedOsmTile? {
    OsmTileCache.get(spec.url)?.let { return LoadedOsmTile(spec, it.asImageBitmap()) }

    val bitmap = runCatching {
        val connection = (URL(spec.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", OSM_USER_AGENT)
            setRequestProperty("Accept", "image/png,image/*,*/*;q=0.8")
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            doInput = true
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                android.util.Log.w("QiblaMap", "Tile ${spec.url} returned HTTP $code")
                return@runCatching null
            }
            connection.inputStream.buffered().use { BitmapFactory.decodeStream(it) }
        } finally {
            connection.disconnect()
        }
    }.onFailure { err ->
        android.util.Log.w("QiblaMap", "Tile ${spec.url} failed", err)
    }.getOrNull() ?: return null

    OsmTileCache.put(spec.url, bitmap)
    return LoadedOsmTile(spec, bitmap.asImageBitmap())
}

@Composable
private fun rememberOsmTiles(
    anchor: OsmTileAnchor,
    zoom: Int,
    reloadToken: Int
): TileLoadResult {
    val key = TileKey(anchor.centerTileX, anchor.centerTileY, zoom, reloadToken)
    var result by remember(key) { mutableStateOf<TileLoadResult>(TileLoadResult.Loading) }
    LaunchedEffect(key) {
        val loaded = withTimeoutOrNull(OSM_TILE_TIMEOUT_MS) {
            osmTileSpecs(anchor, zoom = zoom).map { spec ->
                async(Dispatchers.IO) { loadOsmTile(spec) }
            }.awaitAll().filterNotNull()
        }
        result = if (loaded.isNullOrEmpty()) TileLoadResult.Failed else TileLoadResult.Ready(loaded)
    }
    return result
}

@Composable
private fun QiblaMapView(
    latitude: Double,
    longitude: Double,
    qiblaBearing: Float,
    distanceKm: Int,
    facingAzimuthDeg: Float?,
    zoom: Int,
    onZoomChange: (Int) -> Unit,
    pan: Offset,
    onPanChange: (Offset) -> Unit,
    lineStretch: Float,
    onLineStretchChange: (Float) -> Unit,
    onRecenter: () -> Unit
) {
    var reloadToken by remember(latitude, longitude, zoom) { mutableIntStateOf(0) }
    val anchor = remember(latitude, longitude, zoom) { osmTileAnchor(latitude, longitude, zoom) }
    val tileResult = rememberOsmTiles(anchor, zoom, reloadToken)
    val aligned = facingAzimuthDeg?.let {
        angularDistanceDeg(it, qiblaBearing) <= MAP_ALIGNMENT_TOLERANCE_DEG
    } ?: false

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    // Pinch zooms between street and building detail (z15–z19). Panning is
                    // handled by the canvas drag detector below so a handle drag never
                    // double-pans the map.
                    detectTransformGestures { _, _, zoomChange, _ ->
                        if (zoomChange > 1.06f || zoomChange < 0.94f) {
                            onZoomChange(zoom + if (zoomChange > 1f) 1 else -1)
                        }
                    }
                }
                .pointerInput(Unit) {
                    // Double tap snaps the stretchable Qibla line back to its default length.
                    detectTapGestures(onDoubleTap = { onLineStretchChange(1f) })
                }
        ) {
            // The drawn grid is painted first: it is the immediate placeholder while tiles
            // load and the offline fallback if no tile can be fetched at all.
            QiblaMapBaseLayer(
                anchor = anchor,
                tiles = (tileResult as? TileLoadResult.Ready)?.tiles.orEmpty(),
                qiblaBearing = qiblaBearing,
                distanceKm = distanceKm,
                facingAzimuthDeg = facingAzimuthDeg,
                aligned = aligned,
                failed = tileResult is TileLoadResult.Failed,
                zoom = zoom,
                pan = pan,
                lineStretch = lineStretch,
                onLineStretchChange = onLineStretchChange,
                onPanChange = onPanChange,
                onResetLine = { onLineStretchChange(1f) },
                onRetry = { reloadToken++ },
                modifier = Modifier.matchParentSize()
            )

            if (tileResult is TileLoadResult.Loading) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Loading street tiles…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Zoom / pan controls, kept clear of the bearing pill and attribution.
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MapControlButton("+") { onZoomChange((zoom + 1).coerceIn(OSM_MIN_ZOOM, OSM_MAX_ZOOM)) }
                MapControlButton("−") { onZoomChange((zoom - 1).coerceIn(OSM_MIN_ZOOM, OSM_MAX_ZOOM)) }
                MapControlButton("⌖") { onRecenter() }
            }
        }

        Text(
            text = "Align yourself with the dashed line relative to your building or street.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MapControlButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 2.dp
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Real North-up OSM tiles (once loaded) under the Qibla bearing canvas. The drawn grid is
 * painted first as the immediate placeholder and the offline fallback. The facing cone tracks
 * the live compass azimuth; cone, ray and bottom pill are highlighted within ±5° of alignment.
 */
@Composable
private fun QiblaMapBaseLayer(
    anchor: OsmTileAnchor,
    tiles: List<LoadedOsmTile>,
    qiblaBearing: Float,
    distanceKm: Int,
    facingAzimuthDeg: Float?,
    aligned: Boolean,
    failed: Boolean,
    zoom: Int,
    pan: Offset,
    lineStretch: Float,
    onLineStretchChange: (Float) -> Unit,
    onPanChange: (Offset) -> Unit,
    onResetLine: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
    val rayColor = if (aligned) SahihGreen else MaterialTheme.colorScheme.primary
    val pinColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    var draggingHandle by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(qiblaBearing, lineStretch) {
                        detectDragGestures(
                            onDragStart = { start ->
                                draggingHandle = isNearLineHandle(
                                    start, size, qiblaBearing, lineStretch
                                )
                            },
                            onDrag = { change, dragAmount ->
                                if (draggingHandle) {
                                    val centre = Offset(size.width / 2f, size.height / 2f)
                                    val base = minOf(size.width, size.height) * 0.34f
                                    val distance = (change.position - centre).getDistance()
                                    onLineStretchChange((distance / base).coerceIn(0.55f, 1.3f))
                                } else {
                                    onPanChange(pan + dragAmount)
                                }
                                change.consume()
                            },
                            onDragEnd = { draggingHandle = false },
                            onDragCancel = { draggingHandle = false }
                        )
                    }
                    .semantics {
                        contentDescription =
                            if (facingAzimuthDeg != null) {
                                "Heading-up street map showing Qibla bearing ${qiblaBearing.roundToInt()} degrees and your facing direction"
                            } else {
                                "North-up street map showing Qibla bearing ${qiblaBearing.roundToInt()} degrees from true north"
                            }
                    }
            ) {
                val width = size.width
                val height = size.height
                val centre = Offset(width / 2f + pan.x, height / 2f + pan.y)
                rotate(degrees = -(facingAzimuthDeg ?: 0f), pivot = centre) {

                // Immediate placeholder / offline fallback: the original drawn grid.
                for (index in 1..5) {
                    val x = width * index / 6f
                    val y = height * index / 6f
                    drawLine(gridColor, Offset(x, 0f), Offset(x, height), strokeWidth = 1.5f)
                    drawLine(gridColor, Offset(0f, y), Offset(width, y), strokeWidth = 1.5f)
                }

                // North-up 3x3 tile grid: the user's exact lat/lon lands on the canvas centre.
                if (tiles.isNotEmpty()) {
                    val gridPx = OSM_TILE_SIZE_PX * (OSM_TILE_RADIUS * 2 + 1).toFloat()
                    val tileScale = max(width, height) / gridPx
                    translate(centre.x, centre.y) {
                        scale(tileScale, tileScale) {
                            tiles.forEach { tile ->
                                val dx = wrappedTileDelta(tile.spec.x, anchor.centerTileX, zoom)
                                val dy = tile.spec.y - anchor.centerTileY
                                drawImage(
                                    image = tile.image,
                                    dstOffset = IntOffset(
                                        (dx * OSM_TILE_SIZE_PX - anchor.fractionXPx).roundToInt(),
                                        (dy * OSM_TILE_SIZE_PX - anchor.fractionYPx).roundToInt()
                                    )
                                )
                            }
                        }
                    }
                }

                val radius = minOf(width, height) * 0.34f * lineStretch
                val bearingRad = Math.toRadians(qiblaBearing.toDouble())
                val kaaba = Offset(
                    centre.x + sin(bearingRad).toFloat() * radius,
                    centre.y - cos(bearingRad).toFloat() * radius
                )

                // Live facing cone, anchored at the centre dot and rotated by true azimuth.
                // It is omitted entirely until a valid compass reading exists.
                if (facingAzimuthDeg != null) {
                    val coneRadius = radius * 0.82f
                    val conePath = Path().apply {
                        moveTo(centre.x, centre.y)
                        var angle = -MAP_FACING_CONE_HALF_ANGLE_DEG
                        while (angle <= MAP_FACING_CONE_HALF_ANGLE_DEG) {
                            val rad = Math.toRadians((facingAzimuthDeg + angle).toDouble())
                            lineTo(
                                centre.x + sin(rad).toFloat() * coneRadius,
                                centre.y - cos(rad).toFloat() * coneRadius
                            )
                            angle += 4f
                        }
                        close()
                    }
                    drawPath(
                        path = conePath,
                        color = rayColor.copy(alpha = if (aligned) 0.30f else 0.18f)
                    )

                    val facingRad = Math.toRadians(facingAzimuthDeg.toDouble())
                    val tip = Offset(
                        centre.x + sin(facingRad).toFloat() * coneRadius,
                        centre.y - cos(facingRad).toFloat() * coneRadius
                    )
                    drawLine(outlineColor, centre, tip, strokeWidth = 5f, cap = StrokeCap.Round)
                    drawLine(rayColor, centre, tip, strokeWidth = 2.5f, cap = StrokeCap.Round)
                    val tipBase = Offset(
                        tip.x - sin(facingRad).toFloat() * 12f,
                        tip.y + cos(facingRad).toFloat() * 12f
                    )
                    val perpendicular = Offset(
                        cos(facingRad).toFloat() * 7f,
                        sin(facingRad).toFloat() * 7f
                    )
                    drawPath(
                        path = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(tipBase.x + perpendicular.x, tipBase.y + perpendicular.y)
                            lineTo(tipBase.x - perpendicular.x, tipBase.y - perpendicular.y)
                            close()
                        },
                        color = rayColor
                    )
                }

                // Dashed Qibla ray with a contrasting halo so it stays crisp over any tile.
                var travelled = 0f
                while (travelled < 0.92f) {
                    val next = minOf(travelled + 0.07f, 1f)
                    val start = Offset(
                        centre.x + (kaaba.x - centre.x) * travelled,
                        centre.y + (kaaba.y - centre.y) * travelled
                    )
                    val end = Offset(
                        centre.x + (kaaba.x - centre.x) * next,
                        centre.y + (kaaba.y - centre.y) * next
                    )
                    drawLine(outlineColor, start, end, strokeWidth = 8f, cap = StrokeCap.Round)
                    drawLine(
                        color = rayColor,
                        start = start,
                        end = end,
                        strokeWidth = if (aligned) 4.5f else 3.5f,
                        cap = StrokeCap.Round
                    )
                    travelled += 0.12f
                }

                drawCircle(color = outlineColor, radius = 12f, center = centre)
                drawCircle(color = if (aligned) SahihGreen else pinColor, radius = 9f, center = centre)
                drawCircle(color = rayColor, radius = 4f, center = centre)
                drawCircle(
                    color = outlineColor,
                    radius = 13f,
                    center = kaaba,
                    style = Stroke(width = 5f)
                )
                drawCircle(color = rayColor, radius = 10f, center = kaaba, style = Stroke(width = 3f))
                drawCircle(color = rayColor, radius = 4f, center = kaaba)
                // Draggable end handle; drag to stretch the line, double-tap to reset.
                drawCircle(
                    color = outlineColor,
                    radius = 18f,
                    center = kaaba,
                    style = Stroke(width = 3f)
                )

                // Fixed true-north tick above the Qibla ray.
                drawLine(
                    color = outlineColor,
                    start = Offset(centre.x, centre.y - radius - 24f),
                    end = Offset(centre.x, centre.y - radius - 6f),
                    strokeWidth = 5f
                )
                drawLine(
                    color = gridColor,
                    start = Offset(centre.x, centre.y - radius - 22f),
                    end = Offset(centre.x, centre.y - radius - 8f),
                    strokeWidth = 2f
                )
                }
            }

            // Bearing pill with a translucent Material surface, readable on light or dark tiles.
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Qibla ${qiblaBearing.roundToInt()}° · $distanceKm km to Makkah",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (aligned) SahihGreen else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${if (facingAzimuthDeg != null) "Heading-up · shows where you're facing" else "North-up · compass facing unavailable"} · zoom $zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (failed) {
                        Text(
                            text = "Street tiles unavailable — bearing shown offline.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onResetLine) {
                                Text("Reset line", fontSize = 12.sp)
                            }
                            TextButton(onClick = onRetry) {
                                Text("Retry map", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Attribution is shown whenever OSM tile data is actually on screen.
            if (tiles.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = "© OpenStreetMap",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/* ---------------------------------------------------------------------------------------- */
/* Sun mode                                                                                  */
/* ---------------------------------------------------------------------------------------- */

@Composable
private fun QiblaSunDial(
    latitude: Double,
    longitude: Double,
    qiblaBearing: Float
) {
    val sunPosition by produceState(
        initialValue = QiblaMath.solarPosition(latitude, longitude),
        latitude,
        longitude
    ) {
        while (true) {
            value = QiblaMath.solarPosition(latitude, longitude)
            delay(60_000)
        }
    }
    val (sunAzimuth, sunElevation) = sunPosition
    val relativeQiblaFromSun = (qiblaBearing - sunAzimuth + 360f) % 360f
    val primaryColor = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = if (sunElevation <= 0f) {
                    "Sun is below the horizon. Qibla bearing ${qiblaBearing.roundToInt()} degrees. Use Map or Compass mode."
                } else {
                    "Qibla is ${relativeQiblaFromSun.roundToInt()} degrees clockwise from the Sun. " +
                        "Qibla bearing ${qiblaBearing.roundToInt()} degrees, Sun azimuth ${sunAzimuth.roundToInt()} degrees."
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (sunElevation <= 0f) {
            Text(
                text = "The Sun is currently below the horizon (${sunElevation.roundToInt()}°). Use Map or Compass mode at night.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else {
            Canvas(modifier = Modifier.size(200.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 14f
                drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(width = 3f))

                drawCircle(
                    color = DaifAmber,
                    radius = 12f,
                    center = Offset(center.x, center.y - radius)
                )

                val rad = Math.toRadians(relativeQiblaFromSun.toDouble() - 90.0)
                val endX = center.x + (radius - 22f) * cos(rad).toFloat()
                val endY = center.y + (radius - 22f) * sin(rad).toFloat()
                drawLine(
                    color = primaryColor,
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = 7f,
                    cap = StrokeCap.Round
                )
            }
            Text(
                text = "Point the amber Sun dot toward the Sun in the sky — the green line points to Qibla " +
                    "(${relativeQiblaFromSun.roundToInt()}° from Sun).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/* ---------------------------------------------------------------------------------------- */
/* Helpers                                                                                   */
/* ---------------------------------------------------------------------------------------- */

private fun shortestAngleDelta(from: Float, to: Float): Float {
    var delta = (to - from) % 360f
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    return delta
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isValidCoordinates(latitude: Double, longitude: Double): Boolean =
    latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
        !(latitude == 0.0 && longitude == 0.0)

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun currentPermissionState(context: Context): QiblaPermissionState {
    if (hasLocationPermission(context)) return QiblaPermissionState.GRANTED
    val activity = context.findActivity()
    val canShowRationale = activity != null &&
        (ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) || ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))
    if (canShowRationale) return QiblaPermissionState.DENIED
    // shouldShowRequestPermissionRationale is also false before the first request, so the
    // persisted "asked" flag distinguishes a permanent denial from a never-asked state.
    val askedBefore = context.applicationContext
        .getSharedPreferences(QIBLA_PERMISSION_PREFS, Context.MODE_PRIVATE)
        .getBoolean(KEY_LOCATION_PERMISSION_REQUESTED, false)
    return if (askedBefore) QiblaPermissionState.PERMANENTLY_DENIED else QiblaPermissionState.NOT_REQUESTED
}

private fun isLocationEnabled(context: Context): Boolean {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
        ?: return false
    return LocationManagerCompat.isLocationEnabled(manager)
}
