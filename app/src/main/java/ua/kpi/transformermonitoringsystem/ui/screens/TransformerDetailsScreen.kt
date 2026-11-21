package ua.kpi.transformermonitoringsystem.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlinx.coroutines.launch
import org.osmdroid.library.R
import ua.kpi.transformermonitoringsystem.ui.AccountViewModel
import ua.kpi.transformermonitoringsystem.ui.components.LocationInputSelector
import ua.kpi.transformermonitoringsystem.ui.transformers.TransformerOperationalStatus
import ua.kpi.transformermonitoringsystem.ui.transformers.TransformerViewModel
import ua.kpi.transformermonitoringsystem.ui.transformers.operationalStatus
import ua.kpi.transformermonitoringsystem.util.LocationGeoUtils
import ua.kpi.transformermonitoringsystem.util.coordinates
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransformerDetailsScreen(
    transformerId: Int,
    navController: NavHostController,
    viewModel: TransformerViewModel,
    accountViewModel: AccountViewModel
) {
    val context = LocalContext.current

    val statuses by viewModel.statuses.collectAsState()
    val avgTemp by viewModel.avgTemperature.collectAsState()
    val avgLoad by viewModel.avgLoad.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSubmitted by viewModel.isSubmitted.collectAsState()
    val selectedTransformer by viewModel.selectedTransformer.collectAsState()
    val userRole by accountViewModel.userRole.collectAsState()

    var hasLocationPermission by remember {
        mutableStateOf(LocationGeoUtils.hasLocationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions.values.any { it }
    }

    LaunchedEffect(transformerId) {
        viewModel.selectTransformer(transformerId)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isSubmitted) {
        if (isSubmitted) {
            if (showDeleteDialog) {
                showDeleteDialog = false
                viewModel.resetSubmitState()
                navController.popBackStack()
            } else if (showEditDialog) {
                showEditDialog = false
                viewModel.resetSubmitState()
            } else if (showAddDialog) {
                showAddDialog = false
                viewModel.resetSubmitState()
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(selectedTransformer?.name ?: "Деталі трансформатора") },
                    navigationIcon = {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    actions = {
                        if (userRole == "ADMIN") {
                            IconButton(onClick = { showAddDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = "Додати статус")
                            }
                            Box {
                                IconButton(onClick = { isMenuExpanded = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Меню")
                                }
                                DropdownMenu(
                                    expanded = isMenuExpanded,
                                    onDismissRequest = { isMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Редагувати") },
                                        onClick = {
                                            isMenuExpanded = false
                                            showEditDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Видалити", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            isMenuExpanded = false
                                            showDeleteDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 1.dp
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            selectedTransformer?.let { transformer ->
                item(key = "header_info") {
                    val detectedCoords = remember(transformer.location) { transformer.coordinates }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Характеристики вузла", style = MaterialTheme.typography.titleMedium)
                            Text("Поточна температура: ${transformer.temperature} °C")
                            Text("Навантаження: ${transformer.currentLoad} / ${transformer.maxLoad} кВт")

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )

                            // Автоматичне розпізнавання: координати -> інтерактивна мапа, текст -> текстова адреса
                            if (detectedCoords != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "GPS: ${transformer.location}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    if (!hasLocationPermission) {
                                        TextButton(
                                            onClick = {
                                                permissionLauncher.launch(LocationGeoUtils.LOCATION_PERMISSIONS)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MyLocation,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Моя позиція")
                                        }
                                    }
                                }

                                val statusColor = when (transformer.operationalStatus) {
                                    TransformerOperationalStatus.CRITICAL -> Color.Red
                                    TransformerOperationalStatus.WARNING -> Color(0xFFE67E22)
                                    else -> Color(0xFF2E7D32)
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { ctx ->
                                            Configuration.getInstance().userAgentValue = ctx.packageName
                                            MapView(ctx).apply {
                                                setTileSource(TileSourceFactory.MAPNIK)
                                                setMultiTouchControls(true)
                                                controller.setZoom(15.0)
                                                controller.setCenter(detectedCoords)
                                            }
                                        },
                                        update = { mapView ->
                                            mapView.controller.animateTo(detectedCoords)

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

                                            val marker = Marker(mapView).apply {
                                                position = detectedCoords
                                                title = transformer.name
                                                snippet = "Навант.: ${transformer.currentLoad} кВт | Темп.: ${transformer.temperature} °C"
                                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                                icon = ContextCompat.getDrawable(
                                                    context,
                                                    R.drawable.marker_default
                                                )?.mutate()?.apply {
                                                    setTint(statusColor.toArgb())
                                                }
                                            }
                                            mapView.overlays.add(marker)
                                            mapView.invalidate()
                                        }
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.EditLocationAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Локація (адреса): ${transformer.location}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item(key = "error_banner") {
                    Text(text = "Помилка: $errorMessage", color = MaterialTheme.colorScheme.error)
                }
            }

            item(key = "aggregated_stats") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Агреговані показники телеметрії", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Середня температура: ${String.format(Locale.US, "%.1f", avgTemp)} °C")
                        Text("Середнє навантаження: ${String.format(Locale.US, "%.1f", avgLoad)} кВт")
                    }
                }
            }

            item(key = "history_title") {
                Text("Історія показників телеметрії", style = MaterialTheme.typography.titleMedium)
            }

            if (isLoading && statuses.isEmpty()) {
                item(key = "loading_indicator") {
                    CircularProgressIndicator()
                }
            } else if (statuses.isEmpty()) {
                item(key = "empty_statuses") {
                    Text("Немає збережених показників", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                items(statuses, key = { it.id }) { status ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Напруга: ${status.voltage} В")
                                Text("Температура: ${status.temperature} °C")
                                Text("Навантаження: ${status.load} кВт")
                            }
                            if (userRole == "ADMIN") {
                                IconButton(onClick = { viewModel.deleteStatus(status) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Видалити статус",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && userRole == "ADMIN") {
        var voltage by remember { mutableStateOf("") }
        var temp by remember { mutableStateOf("") }
        var load by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                viewModel.clearError()
            },
            title = { Text("Новий показник телеметрії") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (errorMessage != null) {
                        Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(value = voltage, onValueChange = { voltage = it }, label = { Text("Напруга (В)") })
                    OutlinedTextField(value = temp, onValueChange = { temp = it }, label = { Text("Температура (°C)") })
                    OutlinedTextField(value = load, onValueChange = { load = it }, label = { Text("Навантаження (кВт)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.resetSubmitState()
                    viewModel.addStatusForSelectedTransformer(voltage, temp, load)
                }) {
                    Text("Додати")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    viewModel.clearError()
                }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showEditDialog && selectedTransformer != null && userRole == "ADMIN") {
        val currentTransformer = selectedTransformer!!
        var editName by remember(currentTransformer) { mutableStateOf(currentTransformer.name) }
        var editLocation by remember(currentTransformer) { mutableStateOf(currentTransformer.location) }
        var editMaxLoad by remember(currentTransformer) { mutableStateOf(currentTransformer.maxLoad.toString()) }

        AlertDialog(
            onDismissRequest = {
                showEditDialog = false
                viewModel.clearError()
            },
            title = { Text("Редагувати трансформатор") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (errorMessage != null) {
                        Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Назва") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LocationInputSelector(
                        locationValue = editLocation,
                        isError = editLocation.isBlank(),
                        onLocationChange = { editLocation = it },
                        mapHeightDp = 180
                    )
                    OutlinedTextField(
                        value = editMaxLoad,
                        onValueChange = { editMaxLoad = it },
                        label = { Text("Макс. навантаження (кВт)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateSelectedTransformer(editName, editLocation, editMaxLoad)
                }) {
                    Text("Зберегти")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEditDialog = false
                    viewModel.clearError()
                }) {
                    Text("Скасувати")
                }
            }
        )
    }

    if (showDeleteDialog && userRole == "ADMIN") {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Видалити трансформатор?") },
            text = { Text("Цю дію неможливо скасувати. Всі статуси трансформатора також будуть видалені.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteSelectedTransformer() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Видалити")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Скасувати")
                }
            }
        )
    }
}
