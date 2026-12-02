package ua.kpi.transformermonitoringsystem.ui.custom

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.kpi.transformermonitoringsystem.ui.sensors.HardwareSensorsViewModel
import kotlin.math.cos
import kotlin.math.sin

enum class WidgetColorPreset(
    val title: String,
    val primaryColor: Color,
    val accentColor: Color
) {
    CYAN_ENERGY("Енерго-бірюза", Color(0xFF00ACC1), Color(0xFFFF7043)),
    AMBER_INDUSTRIAL("Бурштин", Color(0xFFFFA000), Color(0xFFE53935)),
    EMERALD_GRID("Смарагд", Color(0xFF2E7D32), Color(0xFF00838F))
}

enum class WidgetSizePreset(val title: String, val gaugeSize: Dp) {
    COMPACT("Компактний", 165.dp),
    EXPANDED("Розширений", 215.dp)
}

// Екран віджетів

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomSensorWidgetsScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit,
    viewModel: CustomSensorWidgetsViewModel = hiltViewModel(),
    hardwareSensorsViewModel: HardwareSensorsViewModel = hiltViewModel(),
) {
    val isMagneticEnabled by viewModel.isMagneticEnabled.collectAsStateWithLifecycle()
    val isAccelerometerEnabled by viewModel.isAccelerometerEnabled.collectAsStateWithLifecycle()
    val magneticField by viewModel.magneticField.collectAsStateWithLifecycle()
    val accelerationVector by viewModel.accelerationVector.collectAsStateWithLifecycle()

    val magneticThreshold by hardwareSensorsViewModel.magneticThreshold.collectAsStateWithLifecycle()
    val alertActionStatus by hardwareSensorsViewModel.alertActionStatus.collectAsStateWithLifecycle()

    var selectedColorPreset by remember { mutableStateOf(WidgetColorPreset.CYAN_ENERGY) }
    var selectedSizePreset by remember { mutableStateOf(WidgetSizePreset.EXPANDED) }
    var vectorSensitivity by remember { mutableFloatStateOf(1.0f) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Користувацькі віджети сенсорів") },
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
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Налаштування відображення віджетів",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "Колірна палітра:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetColorPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedColorPreset == preset,
                                onClick = { selectedColorPreset = preset },
                                label = { Text(preset.title) }
                            )
                        }
                    }

                    Text(
                        text = "Розмір індикаторів:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetSizePreset.entries.forEach { sizePreset ->
                            FilterChip(
                                selected = selectedSizePreset == sizePreset,
                                onClick = { selectedSizePreset = sizePreset },
                                label = { Text(sizePreset.title) }
                            )
                        }
                    }

                    Text(
                        text = "Масштаб осцилографа вібрації: ${"%.1f".format(vectorSensitivity)}x",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = vectorSensitivity,
                        onValueChange = { vectorSensitivity = it },
                        valueRange = 0.5f..2.5f
                    )
                }
            }

            if (isMagneticEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Магнітна індукція осердя",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        RadialTelemetryGauge(
                            currentValue = magneticField,
                            maxValue = (magneticThreshold * 1.4f).coerceAtLeast(100f),
                            thresholdValue = magneticThreshold,
                            primaryColor = selectedColorPreset.primaryColor,
                            alertColor = selectedColorPreset.accentColor,
                            gaugeSize = selectedSizePreset.gaugeSize
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${"%.1f".format(magneticField)} / ${"%.1f".format(magneticThreshold)} мкТл",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                InactiveWidgetCard(
                    widgetTitle = "Радіальний індикатор ЕМП",
                    sensorName = "Магнітометр",
                    onEnableClick = viewModel::enableMagneticSensor
                )
            }

            if (isAccelerometerEnabled) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "2D-осцилограф вібрації (X / Y)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        VectorOscilloscopePad(
                            xAxis = accelerationVector.first,
                            yAxis = accelerationVector.second,
                            sensitivityScale = vectorSensitivity,
                            gridColor = selectedColorPreset.primaryColor,
                            vectorColor = selectedColorPreset.accentColor,
                            padSize = selectedSizePreset.gaugeSize
                        )
                    }
                }
            } else {
                InactiveWidgetCard(
                    widgetTitle = "Векторний осцилограф вібрацій",
                    sensorName = "Акселерометр",
                    onEnableClick = viewModel::enableAccelerometerSensor
                )
            }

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
                    Text(
                        text = "Інтерактивні сповіщення диспетчера",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Статус дії: $alertActionStatus",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { hardwareSensorsViewModel.triggerTestCriticalAlert() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Тест тривоги (нове сповіщення)")
                    }
                }
            }
        }
    }
}

@Composable
private fun InactiveWidgetCard(
    widgetTitle: String,
    sensorName: String,
    onEnableClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = widgetTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Віджет вимкнено ($sensorName неактивний)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            TextButton(onClick = onEnableClick) {
                Text("Увімкнути")
            }
        }
    }
}

@Composable
fun RadialTelemetryGauge(
    currentValue: Float,
    maxValue: Float,
    thresholdValue: Float,
    primaryColor: Color,
    alertColor: Color,
    gaugeSize: Dp,
    modifier: Modifier = Modifier
) {
    val targetFraction = (currentValue / maxValue).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "gauge_sweep_animation"
    )

    val activeColor = if (currentValue >= thresholdValue) alertColor else primaryColor

    Canvas(modifier = modifier.size(gaugeSize)) {
        val strokeWidth = 16.dp.toPx()
        val arcDiameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(arcDiameter, arcDiameter)

        drawArc(
            color = primaryColor.copy(alpha = 0.18f),
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        drawArc(
            color = activeColor,
            startAngle = 150f,
            sweepAngle = 240f * animatedFraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val needleAngleRad = Math.toRadians((150f + 240f * animatedFraction).toDouble())
        val radius = arcDiameter / 2f - strokeWidth
        val needleEnd = Offset(
            x = center.x + (radius * cos(needleAngleRad)).toFloat(),
            y = center.y + (radius * sin(needleAngleRad)).toFloat()
        )

        drawLine(
            color = activeColor,
            start = center,
            end = needleEnd,
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = activeColor, radius = 7.dp.toPx(), center = center)
    }
}

@Composable
fun VectorOscilloscopePad(
    xAxis: Float,
    yAxis: Float,
    sensitivityScale: Float,
    gridColor: Color,
    vectorColor: Color,
    padSize: Dp,
    modifier: Modifier = Modifier
) {
    val normalizedX by animateFloatAsState(
        targetValue = ((xAxis / 10f) * sensitivityScale).coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "oscilloscope_x"
    )
    val normalizedY by animateFloatAsState(
        targetValue = ((yAxis / 10f) * sensitivityScale).coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "oscilloscope_y"
    )

    Canvas(modifier = modifier.size(padSize)) {
        val maxRadius = size.minDimension / 2f - 8.dp.toPx()

        listOf(0.33f, 0.66f, 1.0f).forEach { ringRatio ->
            drawCircle(
                color = gridColor.copy(alpha = 0.25f),
                radius = maxRadius * ringRatio,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        drawLine(
            color = gridColor.copy(alpha = 0.35f),
            start = Offset(center.x - maxRadius, center.y),
            end = Offset(center.x + maxRadius, center.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = gridColor.copy(alpha = 0.35f),
            start = Offset(center.x, center.y - maxRadius),
            end = Offset(center.x, center.y + maxRadius),
            strokeWidth = 1.dp.toPx()
        )

        val targetPoint = Offset(
            x = center.x + normalizedX * maxRadius,
            y = center.y + normalizedY * maxRadius
        )

        drawLine(
            color = vectorColor,
            start = center,
            end = targetPoint,
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = vectorColor,
            radius = 8.dp.toPx(),
            center = targetPoint
        )
    }
}
