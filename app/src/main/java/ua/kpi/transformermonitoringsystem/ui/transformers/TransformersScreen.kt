package ua.kpi.transformermonitoringsystem.ui.transformers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.data.model.TransformerStats
import ua.kpi.transformermonitoringsystem.ui.AccountViewModel
import ua.kpi.transformermonitoringsystem.ui.screens.LiveTelemetryScreen
import ua.kpi.transformermonitoringsystem.ui.screens.LogsScreen
import ua.kpi.transformermonitoringsystem.ui.screens.UserProfileScreen
import ua.kpi.transformermonitoringsystem.util.hasCoordinates

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransformersScreen(
    viewModel: TransformerViewModel,
    accountViewModel: AccountViewModel,
    onNavigateToForm: () -> Unit,
    onNavigateToDetails: (Int) -> Unit = {},
    onNavigateToHardwareSensors: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val userRole by accountViewModel.userRole.collectAsState()
    val username by accountViewModel.username.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var selectedTabItem by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.loadData()
        accountViewModel.loadUserProfile()
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    val topBarTitle = when (selectedTabItem) {
        1 -> "Логи"
        2 -> "Профіль користувача"
        3 -> "Потокова телеметрія"
        4 -> "Мапа підстанцій"
        else -> "Заміри"
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        Surface(
                            onClick = { selectedTabItem = 2 },
                            shape = MaterialTheme.shapes.small,
                            color = if (userRole == "ADMIN") {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(
                                text = userRole,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (userRole == "ADMIN") {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(onClick = onNavigateToHardwareSensors) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = "Діагностика сенсорів"
                            )
                        }
                        IconButton(onClick = { accountViewModel.logout() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Вийти з системи"
                            )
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
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTabItem == 0,
                    onClick = { selectedTabItem = 0 },
                    icon = { Icon(Icons.Default.Bolt, contentDescription = null) },
                    label = { Text("Заміри") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 4,
                    onClick = { selectedTabItem = 4 },
                    icon = { Icon(Icons.Default.Map, contentDescription = null) },
                    label = { Text("Мапа") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 3,
                    onClick = { selectedTabItem = 3 },
                    icon = { Icon(Icons.Default.Sensors, contentDescription = null) },
                    label = { Text("Потік") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 1,
                    onClick = { selectedTabItem = 1 },
                    icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                    label = { Text("Логи") }
                )
                NavigationBarItem(
                    selected = selectedTabItem == 2,
                    onClick = { selectedTabItem = 2 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text(username ?: "Профіль") }
                )
            }
        },
        floatingActionButton = {
            if (selectedTabItem == 0 && userRole == "ADMIN") {
                FloatingActionButton(onClick = onNavigateToForm) {
                    Icon(Icons.Default.Add, contentDescription = "Додати трансформатор")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (selectedTabItem) {
                1 -> LogsScreen()
                2 -> UserProfileScreen(accountViewModel = accountViewModel)
                3 -> LiveTelemetryScreen()
                4 -> TransformersMapScreen(
                    viewModel = viewModel,
                    onNavigateToDetails = onNavigateToDetails,
                    onShowMessage = { msg ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                )
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        TransformerFilterAndSortHeader(
                            uiState = uiState,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onClearSearch = viewModel::onClearSearch,
                            onStatusSelect = viewModel::onStatusFilterSelect,
                            onLoadThresholdSelect = viewModel::onLoadThresholdSelect,
                            onSortFieldSelect = viewModel::onSortFieldSelect,
                            onToggleSortDirection = viewModel::onToggleSortDirection,
                            onResetAllFilters = viewModel::onResetAllFilters,
                            onRefresh = viewModel::refreshTransformers
                        )

                        uiState.stats?.let { stats ->
                            NetworkStatsSummaryCard(
                                stats = stats
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        when {
                            uiState.isLoading && uiState.totalCount == 0 -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Завантаження параметрів підстанцій...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            uiState.errorMessage != null && uiState.totalCount == 0 -> {
                                ErrorTransformersState(
                                    message = uiState.errorMessage.orEmpty(),
                                    onRetry = viewModel::refreshTransformers
                                )
                            }

                            uiState.transformers.isEmpty() -> {
                                EmptyTransformersState(
                                    hasActiveFilters = uiState.hasActiveFilters,
                                    onResetFilters = viewModel::onResetAllFilters,
                                    onRefresh = viewModel::refreshTransformers
                                )
                            }

                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 12.dp,
                                        bottom = 84.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = uiState.transformers,
                                        key = { transformer -> transformer.id }
                                    ) { transformer ->
                                        val isSelected = uiState.selectedTransformerId == transformer.id
                                        TransformerListItemCard(
                                            transformer = transformer,
                                            isSelected = isSelected,
                                            onCardClick = { viewModel.onTransformerCardSelect(transformer.id) },
                                            onOpenDetailsClick = { onNavigateToDetails(transformer.id) },
                                            onShowOnMapClick = {
                                                viewModel.onMapMarkerSelect(transformer.id)
                                                selectedTabItem = 4
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransformerFilterAndSortHeader(
    uiState: TransformerListUiState,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onStatusSelect: (TransformerOperationalStatus) -> Unit,
    onLoadThresholdSelect: (LoadThresholdFilter) -> Unit,
    onSortFieldSelect: (TransformerSortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onResetAllFilters: () -> Unit,
    onRefresh: () -> Unit
) {
    var isSortMenuExpanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (uiState.sortDirection == SortDirection.ASCENDING) 0f else 180f,
        label = "sort_direction_rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = {
                    Text(
                        text = "Пошук за назвою, локацією або #ID...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Пошук трансформатора"
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Очистити пошук"
                            )
                        }
                    }
                }
            )

            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Оновити дані"
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TransformerOperationalStatus.entries) { status ->
                val count = uiState.statusCounts[status] ?: 0
                val isSelected = uiState.selectedStatus == status
                FilterChip(
                    selected = isSelected,
                    onClick = { onStatusSelect(status) },
                    label = {
                        Text(text = "${status.label} ($count)")
                    },
                    leadingIcon = if (status != TransformerOperationalStatus.ALL) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusIndicatorColor(status))
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Навант.:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LoadThresholdFilter.entries) { threshold ->
                    FilterChip(
                        selected = uiState.selectedLoadThreshold == threshold,
                        onClick = { onLoadThresholdSelect(threshold) },
                        label = {
                            Text(
                                text = threshold.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Показано: ${uiState.transformers.size} з ${uiState.totalCount}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (uiState.hasActiveFilters) {
                    TextButton(
                        onClick = onResetAllFilters,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterListOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Скинути",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(
                        onClick = { isSortMenuExpanded = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Поле сортування",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.sortField.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    DropdownMenu(
                        expanded = isSortMenuExpanded,
                        onDismissRequest = { isSortMenuExpanded = false }
                    ) {
                        TransformerSortField.entries.forEach { field ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = field.label,
                                        fontWeight = if (field == uiState.sortField) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    )
                                },
                                onClick = {
                                    onSortFieldSelect(field)
                                    isSortMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(onClick = onToggleSortDirection) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = uiState.sortDirection.label,
                        modifier = Modifier.rotate(arrowRotation),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TransformerListItemCard(
    transformer: Transformer,
    isSelected: Boolean,
    onCardClick: () -> Unit,
    onOpenDetailsClick: () -> Unit,
    onShowOnMapClick: () -> Unit
) {
    val status = transformer.operationalStatus
    val statusColor = statusIndicatorColor(status)
    val loadPercent = transformer.loadPercentage
    val progressValue = (loadPercent / 100f).coerceIn(0f, 1f)
    val isGpsLocation = transformer.hasCoordinates

    val cardBorder = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(16.dp),
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 4.dp else 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transformer.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isGpsLocation) {
                                Icons.Default.LocationOn
                            } else {
                                Icons.Default.EditLocationAlt
                            },
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (isGpsLocation) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = transformer.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = status.label.uppercase(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${transformer.currentLoad.formatOneDecimal()} / ${transformer.maxLoad.formatOneDecimal()} кВт",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Thermostat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (transformer.temperature > 85.0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${transformer.temperature.formatOneDecimal()} °C",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (transformer.temperature > 85.0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progressValue },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MetricColumn(
                            title = "ID вузла",
                            value = "#${transformer.id}"
                        )
                        MetricColumn(
                            title = "Завантаження",
                            value = "${loadPercent.formatOneDecimal()} %"
                        )
                        MetricColumn(
                            title = "Запас до 85 °C",
                            value = "${transformer.thermalMarginCelsius.formatOneDecimal()} °C",
                            isAlert = transformer.thermalMarginCelsius < 0.0
                        )
                    }

                    Text(
                        text = when (status) {
                            TransformerOperationalStatus.CRITICAL ->
                                "Увага: перевищено допустимий тепловий або навантажувальний поріг. Потрібне розвантаження лінії."
                            TransformerOperationalStatus.WARNING ->
                                "Підвищене навантаження. Рекомендовано посилити моніторинг температурного режиму."
                            else ->
                                "Параметри трансформатора стабільні, резерв потужності в межах норми."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isGpsLocation) {
                            OutlinedButton(
                                onClick = onShowOnMapClick,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "На мапі")
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenDetailsClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(text = "Детальніше")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}



@Composable
private fun EmptyTransformersState(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (hasActiveFilters) {
                    "Трансформаторів за обраними фільтрами не знайдено"
                } else {
                    "Список трансформаторів порожній"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasActiveFilters) {
                    "Спробуйте змінити пошуковий запит, поріг навантаження або скинути активні фільтри."
                } else {
                    "Дані про підстанції ще не завантажені або відсутні в локальній базі."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (hasActiveFilters) {
                FilledTonalButton(onClick = onResetFilters) {
                    Text(text = "Скинути фільтри")
                }
            } else {
                OutlinedButton(onClick = onRefresh) {
                    Text(text = "Оновити список")
                }
            }
        }
    }
}

@Composable
private fun ErrorTransformersState(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Помилка завантаження даних",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(
                onClick = onRetry,
                colors = ButtonDefaults.filledTonalButtonColors()
            ) {
                Text(text = "Повторити спробу")
            }
        }
    }
}

@Composable
private fun statusIndicatorColor(status: TransformerOperationalStatus): Color {
    return when (status) {
        TransformerOperationalStatus.CRITICAL -> MaterialTheme.colorScheme.error
        TransformerOperationalStatus.WARNING -> Color(0xFFE67E22)
        TransformerOperationalStatus.NORMAL -> Color(0xFF2E7D32)
        TransformerOperationalStatus.ALL -> MaterialTheme.colorScheme.primary
    }
}

@Composable
private fun NetworkStatsSummaryCard(
    stats: TransformerStats,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Зведена статистика мережі",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Вузлів: ${stats.totalCount}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricColumn(
                    title = "Сер. навант.",
                    value = "${stats.averageLoad.formatOneDecimal()} кВт",
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    horizontalAlignment = Alignment.CenterHorizontally
                )
                MetricColumn(
                    title = "Сер. темп.",
                    value = "${stats.averageTemperature.formatOneDecimal()} °C",
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    horizontalAlignment = Alignment.CenterHorizontally
                )
                MetricColumn(
                    title = "Сумарна потужн.",
                    value = "${stats.totalPower.formatOneDecimal()} кВт",
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    horizontalAlignment = Alignment.CenterHorizontally
                )
                MetricColumn(
                    title = "Критичні",
                    value = stats.criticalIssues.toString(),
                    isAlert = stats.criticalIssues > 0,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    horizontalAlignment = Alignment.CenterHorizontally
                )
            }
        }
    }
}

@Composable
private fun MetricColumn(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.75f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (isAlert) MaterialTheme.colorScheme.error else contentColor
        )
    }
}
