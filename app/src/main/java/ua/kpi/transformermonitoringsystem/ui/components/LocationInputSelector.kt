package ua.kpi.transformermonitoringsystem.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import ua.kpi.transformermonitoringsystem.util.LocationGeoUtils
import ua.kpi.transformermonitoringsystem.util.toGeoPointOrNull
import ua.kpi.transformermonitoringsystem.util.toLocationString

enum class LocationInputMode(val label: String) {
    MANUAL_TEXT("Адреса текстом"),
    PICK_ON_MAP("Вибрати на мапі")
}

/**
 * Компонент вводу локації трансформатора з перемиканням між текстовою адресою
 * та інтерактивним вибором точки на OpenStreetMap / GPS-координатами пристрою.
 */
@Composable
fun LocationInputSelector(
    locationValue: String,
    isError: Boolean,
    onLocationChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    mapHeightDp: Int = 240
) {
    val context = LocalContext.current

    val initialCoords = remember(locationValue) { locationValue.toGeoPointOrNull() }
    var inputMode by remember {
        mutableStateOf(
            if (initialCoords != null) LocationInputMode.PICK_ON_MAP else LocationInputMode.MANUAL_TEXT
        )
    }

    var selectedGeoPoint by remember {
        mutableStateOf(initialCoords ?: LocationGeoUtils.DEFAULT_KYIV_CENTER)
    }
    var hasLocationPermission by remember {
        mutableStateOf(LocationGeoUtils.hasLocationPermission(context))
    }
    var isLocatingUser by remember { mutableStateOf(false) }
    var gpsStatusMessage by remember { mutableStateOf<String?>(null) }

    fun requestCurrentGpsLocation() {
        isLocatingUser = true
        gpsStatusMessage = null
        LocationGeoUtils.fetchCurrentDeviceLocation(
            context = context,
            onSuccess = { userGeoPoint ->
                isLocatingUser = false
                selectedGeoPoint = userGeoPoint
                onLocationChange(userGeoPoint.toLocationString())
            },
            onFailure = { errorMsg ->
                isLocatingUser = false
                gpsStatusMessage = errorMsg
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        hasLocationPermission = granted
        if (granted) {
            requestCurrentGpsLocation()
        } else {
            gpsStatusMessage = "Доступ до GPS відхилено. Виберіть точку натисканням на мапу."
        }
    }

    LaunchedEffect(locationValue) {
        locationValue.toGeoPointOrNull()?.let { parsed ->
            selectedGeoPoint = parsed
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LocationInputMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = inputMode == mode,
                    onClick = {
                        inputMode = mode
                        gpsStatusMessage = null
                        if (mode == LocationInputMode.PICK_ON_MAP) {
                            val currentParsed = locationValue.toGeoPointOrNull()
                            if (currentParsed != null) {
                                selectedGeoPoint = currentParsed
                            } else {
                                onLocationChange(selectedGeoPoint.toLocationString())
                            }
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = LocationInputMode.entries.size
                    ),
                    icon = {
                        Icon(
                            imageVector = if (mode == LocationInputMode.MANUAL_TEXT) {
                                Icons.Default.EditLocationAlt
                            } else {
                                Icons.Default.Map
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                ) {
                    Text(text = mode.label)
                }
            }
        }

        if (inputMode == LocationInputMode.MANUAL_TEXT) {
            OutlinedTextField(
                value = locationValue,
                onValueChange = onLocationChange,
                label = { Text("Адреса або опис локації") },
                isError = isError,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    if (isError) {
                        Text(
                            text = "Вкажіть адресу або оберіть точку на мапі",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text("Наприклад: м. Київ, вул. Політехнічна, 14")
                    }
                }
            )
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mapHeightDp.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            Configuration.getInstance().userAgentValue = ctx.packageName
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                controller.setZoom(15.0)
                                controller.setCenter(selectedGeoPoint)

                                val mapEventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                        selectedGeoPoint = p
                                        gpsStatusMessage = null
                                        onLocationChange(p.toLocationString())
                                        return true
                                    }

                                    override fun longPressHelper(p: GeoPoint): Boolean = false
                                })
                                overlays.add(mapEventsOverlay)
                            }
                        },
                        update = { mapView ->
                            mapView.controller.animateTo(selectedGeoPoint)

                            mapView.overlays.removeAll { it is Marker }
                            val marker = Marker(mapView).apply {
                                position = selectedGeoPoint
                                title = "Обрана точка підстанції"
                                snippet = selectedGeoPoint.toLocationString()
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            }
                            mapView.overlays.add(marker)
                            mapView.invalidate()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Координати: ${selectedGeoPoint.toLocationString()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Торкніться мапи, щоб змінити точку",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = {
                        if (LocationGeoUtils.hasLocationPermission(context)) {
                            hasLocationPermission = true
                            requestCurrentGpsLocation()
                        } else {
                            permissionLauncher.launch(LocationGeoUtils.LOCATION_PERMISSIONS)
                        }
                    },
                    enabled = !isLocatingUser,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isLocatingUser) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Мої GPS")
                }
            }

            if (gpsStatusMessage != null) {
                Text(
                    text = gpsStatusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
