package ua.kpi.transformermonitoringsystem.ui.analytics

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

// Екран аналітики сенсорів
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelemetryAnalyticsScreen(
    onNavigateBack: () -> Unit,
    viewModel: TelemetryAnalyticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Аналітика") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::togglePause) {
                        Icon(
                            imageVector = if (uiState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (uiState.isPaused) "Відновити запис" else "Пауза запису"
                        )
                    }
                    IconButton(onClick = {
                        selectedIndex = null
                        viewModel.clearHistory()
                    }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Очистити історію")
                    }
                    IconButton(onClick = {
                        zoomScale = 1f
                        selectedIndex = null
                    }) {
                        Icon(Icons.Default.ZoomOutMap, contentDescription = "Скинути масштаб")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AnalyticsSensorType.entries.forEachIndexed { index, sensorType ->
                    SegmentedButton(
                        selected = uiState.selectedSensor == sensorType,
                        onClick = {
                            selectedIndex = null
                            zoomScale = 1f
                            viewModel.selectSensor(sensorType)
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = AnalyticsSensorType.entries.size
                        )
                    ) {
                        Text(sensorType.title)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ChartMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = uiState.chartMode == mode,
                        onClick = {
                            selectedIndex = null
                            viewModel.setChartMode(mode)
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ChartMode.entries.size
                        )
                    ) {
                        Text(mode.label)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = uiState.selectedInterval == interval,
                            onClick = {
                                selectedIndex = null
                                viewModel.setInterval(interval)
                            },
                            label = { Text(interval.label) }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoomScale = (zoomScale - 0.5f).coerceIn(1f, 4f) },
                        enabled = zoomScale > 1f
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Зменшити масштаб")
                    }
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomScale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.5f).coerceIn(1f, 4f) },
                        enabled = zoomScale < 4f
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Збільшити масштаб")
                    }
                }
            }

            val isLiveExceeded = uiState.currentValue >= uiState.thresholdValue && uiState.points.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricSummaryCard(
                    title = if (uiState.isPaused) "На паузі (LIVE)" else "Поточне (LIVE)",
                    value = String.format(Locale.US, "%.1f %s", uiState.currentValue, uiState.unit),
                    subtitle = if (isLiveExceeded) "ПОРІГ ПЕРЕВИЩЕНО!" else "Норма (поріг ${String.format(Locale.US, "%.1f", uiState.thresholdValue)})",
                    isAlert = isLiveExceeded,
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryCard(
                    title = "Середнє (AVG)",
                    value = String.format(Locale.US, "%.1f %s", uiState.averageValue, uiState.unit),
                    subtitle = "Вибірка: ${uiState.points.size} точок",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricSummaryCard(
                    title = "Пікове (PEAK)",
                    value = String.format(Locale.US, "%.1f %s", uiState.peakValue, uiState.unit),
                    subtitle = String.format(Locale.US, "Мін.: %.1f %s", uiState.minValue, uiState.unit),
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryCard(
                    title = "Перевищення порогу",
                    value = "${uiState.exceededCount}",
                    subtitle = "За інтервал ${uiState.selectedInterval.label}",
                    isAlert = uiState.exceededCount > 0,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!uiState.isSensorEnabled) {
                SensorStateNoticeCard(
                    icon = Icons.Default.SensorsOff,
                    title = "Сенсор «${uiState.selectedSensor.shortLabel}» вимкнено",
                    description = "Увімкніть опитування датчика, щоб будувати графіки в реальному часі.",
                    actionLabel = "Увімкнути сенсор",
                    onAction = viewModel::enableSelectedSensor
                )
            } else if (!uiState.isSensorHardwareAvailable && uiState.points.isEmpty()) {
                SensorStateNoticeCard(
                    icon = Icons.Default.WarningAmber,
                    title = "Апаратний датчик не знайдено",
                    description = "На поточному пристрої відсутній фізичний сенсор «${uiState.selectedSensor.title}»."
                )
            } else if (uiState.points.isEmpty()) {
                SensorStateNoticeCard(
                    icon = Icons.Default.Sensors,
                    title = "Очікування даних із сенсора...",
                    description = "Зчитування потоку «${uiState.selectedSensor.shortLabel}». Змініть положення або оточення пристрою."
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ChartLegendRow(chartMode = uiState.chartMode)

                        Spacer(modifier = Modifier.height(10.dp))

                        InteractiveTelemetryChart(
                            points = uiState.points,
                            chartMode = uiState.chartMode,
                            thresholdValue = uiState.thresholdValue,
                            averageValue = uiState.averageValue,
                            peakValue = uiState.peakValue,
                            unit = uiState.unit,
                            selectedIndex = selectedIndex,
                            zoomScale = zoomScale,
                            onZoomChange = { zoomScale = it },
                            onPointSelected = { idx -> selectedIndex = idx }
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Жести: зведення/розведення пальців — масштаб, перетягування — зсув, дотик — деталі вимірювання",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            selectedIndex?.let { idx ->
                uiState.points.getOrNull(idx)?.let { point ->
                    val deltaFromAvg = point.value - uiState.averageValue
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (point.isExceeded) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Точка вимірювання: ${point.timeLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (point.isExceeded) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Модуль вектора: %.2f %s (поріг: %.1f %s | від AVG: %+.2f)",
                                    point.value,
                                    uiState.unit,
                                    point.threshold,
                                    uiState.unit,
                                    deltaFromAvg
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )

                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Проекції осей: X = %.2f | Y = %.2f | Z = %.2f %s",
                                    point.x,
                                    point.y,
                                    point.z,
                                    uiState.unit
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ChartLegendRow(chartMode: ChartMode) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot(
            color = MaterialTheme.colorScheme.primary,
            label = when (chartMode) {
                ChartMode.COMBO -> "Стовпчики + Лінія"
                ChartMode.LINE -> "Динаміка сенсора"
                ChartMode.BAR -> "Значення сенсора"
            }
        )
        LegendDot(
            color = MaterialTheme.colorScheme.tertiary,
            label = "Середнє (AVG)"
        )
        LegendDot(
            color = MaterialTheme.colorScheme.error,
            label = "Поріг / Тривога"
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (isAlert) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SensorStateNoticeCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(color = Color.Transparent) {
                    Button(onClick = onAction) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}
