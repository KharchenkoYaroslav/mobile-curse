package ua.kpi.transformermonitoringsystem.ui.transformers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.library.R
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.util.LocationGeoUtils
import ua.kpi.transformermonitoringsystem.util.coordinates
import ua.kpi.transformermonitoringsystem.util.hasCoordinates

/**
 * Спільний екран інтерактивної OpenStreetMap та синхронізованого списку LazyColumn
 */
@Composable
fun TransformersMapScreen(
    viewModel: TransformerViewModel,
    onNavigateToDetails: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var hasLocationPermission by remember {
        mutableStateOf(LocationGeoUtils.hasLocationPermission(context))
    }
    var userLocation by remember { mutableStateOf<GeoPoint?>(null) }
    val mapViewRef = remember { mutableStateOf<MapView?>(null) }

    val mappedTransformers = remember(uiState.transformers) {
        uiState.transformers.mapNotNull { transformer ->
            transformer.coordinates?.let { coords -> transformer to coords }
        }
    }

    val initialTarget = remember(uiState.selectedTransformerId, mappedTransformers) {
        mappedTransformers.find { it.first.id == uiState.selectedTransformerId }?.second
            ?: mappedTransformers.firstOrNull()?.second
            ?: LocationGeoUtils.DEFAULT_KYIV_CENTER
    }

    val lazyListState = rememberLazyListState()

    fun centerOnUserLocation() {
        LocationGeoUtils.fetchCurrentDeviceLocation(
            context = context,
            onSuccess = { geoPoint ->
                userLocation = geoPoint
                mapViewRef.value?.controller?.animateTo(geoPoint, 15.0, 500L)
            },
            onFailure = { msg ->
                onShowMessage(msg)
            }
        )
    }

    fun fitAllMarkers() {
        val points = mappedTransformers.map { it.second }.toMutableList()
        userLocation?.let { points.add(it) }

        if (points.isEmpty()) {
            mapViewRef.value?.controller?.animateTo(LocationGeoUtils.DEFAULT_KYIV_CENTER, 12.0, 500L)
        } else if (points.size == 1) {
            mapViewRef.value?.controller?.animateTo(points.first(), 15.0, 500L)
        } else {
            val boundingBox = BoundingBox.fromGeoPoints(points)
            mapViewRef.value?.zoomToBoundingBox(boundingBox, true, 100)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        hasLocationPermission = granted
        if (granted) {
            centerOnUserLocation()
        } else {
            onShowMessage("Доступ до GPS не надано. Відображаються координати підстанцій.")
        }
    }

    LaunchedEffect(Unit) {
        if (LocationGeoUtils.hasLocationPermission(context)) {
            hasLocationPermission = true
            LocationGeoUtils.fetchCurrentDeviceLocation(
                context = context,
                onSuccess = { geoPoint -> userLocation = geoPoint },
                onFailure = { /* залишаємо дефолтний центр */ }
            )
        } else {
            permissionLauncher.launch(LocationGeoUtils.LOCATION_PERMISSIONS)
        }
    }

    LaunchedEffect(uiState.selectedTransformerId, uiState.transformers) {
        val selectedId = uiState.selectedTransformerId ?: return@LaunchedEffect

        val listIndex = uiState.transformers.indexOfFirst { it.id == selectedId }
        if (listIndex >= 0) {
            lazyListState.animateScrollToItem(listIndex)
        }

        val selectedPair = mappedTransformers.find { it.first.id == selectedId }
        if (selectedPair != null) {
            mapViewRef.value?.controller?.animateTo(selectedPair.second, 15.5, 500L)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth > 650.dp

        val mapSection: @Composable (Modifier) -> Unit = { sectionModifier ->
            Box(modifier = sectionModifier) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        Configuration.getInstance().userAgentValue = ctx.packageName
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(12.5)
                            controller.setCenter(initialTarget)
                            mapViewRef.value = this
                        }
                    },
                    update = { mapView ->
                        mapViewRef.value = mapView
                        mapView.overlays.removeAll { it is Marker || it is MyLocationNewOverlay }

                        if (hasLocationPermission) {
                            val myLocationOverlay = MyLocationNewOverlay(
                                GpsMyLocationProvider(context),
                                mapView
                            ).apply {
                                enableMyLocation()
                            }
                            mapView.overlays.add(myLocationOverlay)
                        }

                        mappedTransformers.forEach { (transformer, coords) ->
                            val statusColor = mapStatusColor(transformer.operationalStatus)

                            val marker = Marker(mapView).apply {
                                position = coords
                                title = transformer.name
                                snippet = "Навант.: ${transformer.currentLoad.formatOneDecimal()} кВт | Темп.: ${transformer.temperature.formatOneDecimal()} °C"
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                icon = ContextCompat.getDrawable(
                                    context,
                                    R.drawable.marker_default
                                )?.mutate()?.apply {
                                    setTint(statusColor.toArgb())
                                }
                                setOnMarkerClickListener { _, _ ->
                                    viewModel.onMapMarkerSelect(transformer.id)
                                    true
                                }
                            }
                            mapView.overlays.add(marker)
                        }
                        mapView.invalidate()
                    }
                )

                // Картка обраного трансформатора на мапі
                val selectedTransformer = remember(uiState.selectedTransformerId, uiState.transformers) {
                    uiState.transformers.find { it.id == uiState.selectedTransformerId }
                }

                if (selectedTransformer != null && mappedTransformers.any { it.first.id == selectedTransformer.id }) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 52.dp, start = 12.dp, end = 12.dp)
                            .clickable { onNavigateToDetails(selectedTransformer.id) }
                    ) {
                        MapMarkerInfoCard(transformer = selectedTransformer)
                    }
                }

                // Верхній інформаційний бейдж кількості об'єктів на мапі
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 3.dp
                ) {
                    Text(
                        text = "На мапі: ${mappedTransformers.size} з ${uiState.transformers.size} вузлів",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                // Кнопки керування камерою: центрувати всі вузли та моя GPS-локація
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = { fitAllMarkers() },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Показати всі підстанції"
                        )
                    }

                    SmallFloatingActionButton(
                        onClick = {
                            if (LocationGeoUtils.hasLocationPermission(context)) {
                                hasLocationPermission = true
                                centerOnUserLocation()
                            } else {
                                permissionLauncher.launch(LocationGeoUtils.LOCATION_PERMISSIONS)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Моє місцезнаходження"
                        )
                    }
                }
            }
        }

        val listSection: @Composable (Modifier) -> Unit = { sectionModifier ->
            Column(
                modifier = sectionModifier.background(MaterialTheme.colorScheme.background)
            ) {
                // Швидкі фільтри статусу на екрані мапи
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TransformerOperationalStatus.entries) { status ->
                        val count = uiState.statusCounts[status] ?: 0
                        FilterChip(
                            selected = uiState.selectedStatus == status,
                            onClick = { viewModel.onStatusFilterSelect(status) },
                            label = { Text("${status.label} ($count)") },
                            leadingIcon = if (status != TransformerOperationalStatus.ALL) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(mapStatusColor(status))
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                if (uiState.transformers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Немає трансформаторів за обраним фільтром",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = uiState.transformers,
                            key = { it.id }
                        ) { transformer ->
                            val isSelected = uiState.selectedTransformerId == transformer.id
                            MapSynchronizedTransformerCard(
                                transformer = transformer,
                                isSelected = isSelected,
                                onSelectOnMap = {
                                    viewModel.onMapMarkerSelect(transformer.id)
                                    val coords = transformer.coordinates
                                    if (coords != null) {
                                        mapViewRef.value?.controller?.animateTo(coords, 15.5, 500L)
                                    } else {
                                        onShowMessage(
                                            "Для «${transformer.name}» вказано текстову адресу без GPS-координат"
                                        )
                                    }
                                },
                                onOpenDetails = { onNavigateToDetails(transformer.id) }
                            )
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                mapSection(
                    Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                )
                listSection(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                mapSection(
                    Modifier
                        .fillMaxWidth()
                        .weight(1.1f)
                )
                listSection(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

/**
 * Вікно маркера трансформатора на мапі.
 */
@Composable
private fun MapMarkerInfoCard(transformer: Transformer) {
    val status = transformer.operationalStatus
    val statusColor = mapStatusColor(status)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = transformer.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = "Координати: ${transformer.location}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Навантаження: ${transformer.currentLoad.formatOneDecimal()} / ${transformer.maxLoad.formatOneDecimal()} кВт (${transformer.loadPercentage.formatOneDecimal()}%)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Температура: ${transformer.temperature.formatOneDecimal()} °C",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (transformer.temperature > 85.0) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Text(
                text = "Натисніть вікно для детальної телеметрії →",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Компактна картка елемента LazyColumn, синхронізованого з мапою.
 */
@Composable
private fun MapSynchronizedTransformerCard(
    transformer: Transformer,
    isSelected: Boolean,
    onSelectOnMap: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val status = transformer.operationalStatus
    val statusColor = mapStatusColor(status)
    val isGps = transformer.hasCoordinates

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelectOnMap),
        shape = RoundedCornerShape(14.dp),
        border = if (isSelected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transformer.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isGps) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = if (isGps) "GPS" else "Текст",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isGps) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isGps) Icons.Default.LocationOn else Icons.Default.EditLocationAlt,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = transformer.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${transformer.currentLoad.formatOneDecimal()}/${transformer.maxLoad.formatOneDecimal()} кВт",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Thermostat,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = statusColor
                        )
                        Text(
                            text = "${transformer.temperature.formatOneDecimal()} °C",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (isSelected) {
                FilledTonalIconButton(onClick = onOpenDetails) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Детальна телеметрія"
                    )
                }
            } else {
                IconButton(onClick = onOpenDetails) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Детальна телеметрія"
                    )
                }
            }
        }
    }
}

private fun mapStatusColor(status: TransformerOperationalStatus): Color {
    return when (status) {
        TransformerOperationalStatus.CRITICAL -> Color(0xFFE53935)
        TransformerOperationalStatus.WARNING -> Color(0xFFE67E22)
        TransformerOperationalStatus.NORMAL -> Color(0xFF2E7D32)
        TransformerOperationalStatus.ALL -> Color(0xFF1976D2)
    }
}
