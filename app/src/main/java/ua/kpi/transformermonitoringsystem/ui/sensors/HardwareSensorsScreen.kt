package ua.kpi.transformermonitoringsystem.ui.sensors

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@Composable
fun HardwareSensorsRoute(
    onNavigateBack: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToCustomWidgets: () -> Unit,
    viewModel: HardwareSensorsViewModel = hiltViewModel()
) {
    val isMagneticEnabled by viewModel.isMagneticEnabled.collectAsStateWithLifecycle()
    val isAccelerometerEnabled by viewModel.isAccelerometerEnabled.collectAsStateWithLifecycle()
    val magneticValue by viewModel.magneticMagnitude.collectAsStateWithLifecycle()
    val vibrationValue by viewModel.vibrationMagnitude.collectAsStateWithLifecycle()
    val magneticThreshold by viewModel.magneticThreshold.collectAsStateWithLifecycle()
    val vibrationThreshold by viewModel.vibrationThreshold.collectAsStateWithLifecycle()
    val alertActionStatus by viewModel.alertActionStatus.collectAsStateWithLifecycle()
    val filteredEntries by viewModel.filteredLogEntries.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()

    HardwareSensorsScreen(
        isMagneticEnabled = isMagneticEnabled,
        isAccelerometerEnabled = isAccelerometerEnabled,
        magneticValue = magneticValue,
        vibrationValue = vibrationValue,
        magneticThreshold = magneticThreshold,
        vibrationThreshold = vibrationThreshold,
        alertActionStatus = alertActionStatus,
        filteredLogEntries = filteredEntries,
        selectedFilter = selectedFilter,
        selectedSort = selectedSort,
        onNavigateBack = onNavigateBack,
        onNavigateToAnalytics = onNavigateToAnalytics,
        onNavigateToCustomWidgets = onNavigateToCustomWidgets,
        onMagneticToggle = viewModel::setMagneticSensorEnabled,
        onAccelerometerToggle = viewModel::setAccelerometerSensorEnabled,
        onMagneticThresholdChange = viewModel::updateMagneticThreshold,
        onVibrationThresholdChange = viewModel::updateVibrationThreshold,
        onFilterSelected = viewModel::updateFilter,
        onSortSelected = viewModel::updateSort,
        onClearLogs = viewModel::clearLogs,
        onTriggerAlert = viewModel::triggerTestCriticalAlert
    )
}

// Основний екран сенсорів

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HardwareSensorsScreen(
    isMagneticEnabled: Boolean,
    isAccelerometerEnabled: Boolean,
    magneticValue: Float,
    vibrationValue: Float,
    magneticThreshold: Float,
    vibrationThreshold: Float,
    alertActionStatus: String,
    filteredLogEntries: List<SensorLogEntry>,
    selectedFilter: SensorLogFilter,
    selectedSort: SensorLogSort,
    onNavigateBack: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToCustomWidgets: () -> Unit,
    onMagneticToggle: (Boolean) -> Unit,
    onAccelerometerToggle: (Boolean) -> Unit,
    onMagneticThresholdChange: (Float) -> Unit,
    onVibrationThresholdChange: (Float) -> Unit,
    onFilterSelected: (SensorLogFilter) -> Unit,
    onSortSelected: (SensorLogSort) -> Unit,
    onClearLogs: () -> Unit,
    onTriggerAlert: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Діагностика сенсорів") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onNavigateToAnalytics,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Analytics, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("Аналітика")
                }
                OutlinedButton(
                    onClick = onNavigateToCustomWidgets,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Dashboard, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("Віджети")
                }
            }

            SensorSelectionBar(
                isMagneticEnabled = isMagneticEnabled,
                onMagneticToggle = onMagneticToggle,
                isAccelerometerEnabled = isAccelerometerEnabled,
                onAccelerometerToggle = onAccelerometerToggle
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Дії зі шторки сповіщень",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = alertActionStatus,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onTriggerAlert,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Тест критичного сповіщення")
                    }
                }
            }

            AnimatedVisibility(
                visible = isMagneticEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                SensorTelemetryCard(
                    title = "Магнітне поле осердя",
                    subtitle = "Контроль електромагнітної індукції трансформатора",
                    unit = "мкТл",
                    currentValue = magneticValue,
                    threshold = magneticThreshold,
                    thresholdRange = 30f..350f,
                    onThresholdChange = onMagneticThresholdChange
                )
            }

            AnimatedVisibility(
                visible = isAccelerometerEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                SensorTelemetryCard(
                    title = "Вібрація корпусу",
                    subtitle = "Контроль механічного прискорення",
                    unit = "м/с²",
                    currentValue = vibrationValue,
                    threshold = vibrationThreshold,
                    thresholdRange = 0.5f..15f,
                    onThresholdChange = onVibrationThresholdChange
                )
            }

            if (!isMagneticEnabled && !isAccelerometerEnabled) {
                DisabledSensorsPlaceholder(
                    onEnableAll = {
                        onMagneticToggle(true)
                        onAccelerometerToggle(true)
                    }
                )
            }

            SensorHistoryTableSection(
                entries = filteredLogEntries,
                selectedFilter = selectedFilter,
                selectedSort = selectedSort,
                onFilterSelected = onFilterSelected,
                onSortSelected = onSortSelected,
                onClearLogs = onClearLogs
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SensorSelectionBar(
    isMagneticEnabled: Boolean,
    onMagneticToggle: (Boolean) -> Unit,
    isAccelerometerEnabled: Boolean,
    onAccelerometerToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Активні сенсори моніторингу",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isMagneticEnabled,
                    onClick = { onMagneticToggle(!isMagneticEnabled) },
                    label = { Text("Магнітометр (ЕМП)") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isMagneticEnabled) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = isAccelerometerEnabled,
                    onClick = { onAccelerometerToggle(!isAccelerometerEnabled) },
                    label = { Text("Акселерометр") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isAccelerometerEnabled) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DisabledSensorsPlaceholder(onEnableAll: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SensorsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Усі апаратні сенсори вимкнено",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Опитування сенсорів зупинено, а відповідні віджети телеметрії деактивовано.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            FilledTonalButton(onClick = onEnableAll) {
                Text("Увімкнути всі сенсори")
            }
        }
    }
}

@Composable
private fun SensorTelemetryCard(
    title: String,
    subtitle: String,
    unit: String,
    currentValue: Float,
    threshold: Float,
    thresholdRange: ClosedFloatingPointRange<Float>,
    onThresholdChange: (Float) -> Unit
) {
    val isExceeded = currentValue >= threshold
    val progress = (currentValue / (threshold * 1.5f)).coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f %s", currentValue, unit),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isExceeded) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Text(
                    text = if (isExceeded) "ПОРІГ ПЕРЕВИЩЕНО!" else "Норма",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isExceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = if (isExceeded) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Поріг тривоги",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f %s", threshold, unit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = threshold,
                    onValueChange = onThresholdChange,
                    valueRange = thresholdRange
                )
            }
        }
    }
}
