package ua.kpi.transformermonitoringsystem.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ua.kpi.transformermonitoringsystem.data.model.TelemetryRiskLevel
import ua.kpi.transformermonitoringsystem.data.model.TelemetryStreamStatus
import ua.kpi.transformermonitoringsystem.ui.LiveTelemetryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Екран потокового моніторингу телеметрії трансформаторів у реальному часі (ПЗ №13).
 */
@Composable
fun LiveTelemetryScreen(
    modifier: Modifier = Modifier,
    telemetryViewModel: LiveTelemetryViewModel = hiltViewModel()
) {
    val transformers by telemetryViewModel.availableTransformers.collectAsState()
    val selectedNodeId by telemetryViewModel.selectedNodeId.collectAsState()
    val telemetry by telemetryViewModel.combinedTelemetryState.collectAsState()
    val streamStatus by telemetryViewModel.streamStatus.collectAsState()

    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    if (transformers.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Список трансформаторів порожній.\nДодайте вузол на вкладці «Заміри» та оновіть список.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = { telemetryViewModel.refreshTransformers() }) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Оновити з репозиторію")
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Вибір підтягнутого трансформатора з репозиторію
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Вузол для моніторингу:",
                style = MaterialTheme.typography.labelLarge
            )
            IconButton(onClick = { telemetryViewModel.refreshTransformers() }) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Оновити список вузлів"
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            transformers.forEach { node ->
                FilterChip(
                    selected = node.id == selectedNodeId,
                    onClick = { telemetryViewModel.selectTransformer(node.id) },
                    label = { Text(node.name) }
                )
            }
        }

        // 2. Картка статусу «гарячого» потоку та перевірки retryWhen
        val statusContainerColor by animateColorAsState(
            targetValue = when (streamStatus) {
                is TelemetryStreamStatus.Active -> MaterialTheme.colorScheme.primaryContainer
                is TelemetryStreamStatus.Retrying -> MaterialTheme.colorScheme.tertiaryContainer
                is TelemetryStreamStatus.Error -> MaterialTheme.colorScheme.errorContainer
                is TelemetryStreamStatus.Initializing -> MaterialTheme.colorScheme.surfaceVariant
            },
            label = "streamStatusColor"
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = statusContainerColor)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (streamStatus) {
                            is TelemetryStreamStatus.Active -> Icons.Default.CheckCircle
                            is TelemetryStreamStatus.Retrying -> Icons.Default.Refresh
                            is TelemetryStreamStatus.Error -> Icons.Default.ErrorOutline
                            is TelemetryStreamStatus.Initializing -> Icons.Default.Sensors
                        },
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (val status = streamStatus) {
                            is TelemetryStreamStatus.Active ->
                                "Гарячий потік (SharedFlow) активний"
                            is TelemetryStreamStatus.Retrying ->
                                "Авто-відновлення (retryWhen): спроба #${status.attempt}"
                            is TelemetryStreamStatus.Error ->
                                "Помилка потоку: ${status.message}"
                            is TelemetryStreamStatus.Initializing ->
                                "Ініціалізація потоків телеметрії..."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (streamStatus is TelemetryStreamStatus.Retrying) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = (streamStatus as TelemetryStreamStatus.Retrying).reason,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { telemetryViewModel.triggerSimulatedStreamError() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Зімітувати збій датчика (тест retryWhen)")
                }
            }
        }

        // 3. Відображення результатів combine(sensor, forecast)
        if (telemetry == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Синхронізація потоків даних...")
                }
            }
        } else {
            val data = telemetry!!

            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.transformerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = data.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Badge(
                            containerColor = when (data.riskLevel) {
                                TelemetryRiskLevel.CRITICAL -> MaterialTheme.colorScheme.errorContainer
                                TelemetryRiskLevel.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
                                TelemetryRiskLevel.NORMAL -> MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = data.riskLevel.label,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text(
                        text = "Аналіз combine (Датчик + Прогноз):",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Відхилення факту від прогнозу: ${
                            String.format(Locale.US, "%+.2f", data.loadDeviation)
                        } %"
                    )
                    Text(
                        text = "Тепловий запас до 85 °C: ${
                            String.format(Locale.US, "%.1f", data.thermalMarginCelsius)
                        } °C"
                    )
                    Text(
                        text = "Коефіцієнт завантаження (map): ${
                            String.format(Locale.US, "%.1f", data.sensor.loadUtilizationPercent)
                        } % від макс. (${data.maxLoad} %)"
                    )
                }
            }

            // Картка Джерела №1: Потік датчиків (1.0 с)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Потік №1: Датчики вузла (1.0 с)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Напруга мережі: ${String.format(Locale.US, "%.2f", data.sensor.voltage)} В")
                    Text("Температура масла: ${String.format(Locale.US, "%.1f", data.sensor.temperature)} °C")
                    Text("Поточне навантаження: ${String.format(Locale.US, "%.2f", data.sensor.load)} %")
                    Text(
                        text = "Оновлено: ${timeFormatter.format(Date(data.sensor.timestampMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Картка Джерела №2: Потік прогнозної моделі (1.5 с)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Timeline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Потік №2: Прогнозна модель (1.5 с)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Прогноз навантаження: ${
                            String.format(Locale.US, "%.2f", data.forecast.predictedLoad)
                        } %"
                    )
                    Text(
                        text = "Прогноз температури: ${
                            String.format(Locale.US, "%.1f", data.forecast.predictedTemperature)
                        } °C"
                    )
                    Text("Достовірність моделі: ${data.forecast.confidencePercent} %")
                    Text(
                        text = "Оновлено: ${timeFormatter.format(Date(data.forecast.timestampMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
