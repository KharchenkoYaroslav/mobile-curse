package ua.kpi.transformermonitoringsystem.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Обчислює обмежене горизонтальне зміщення (pan) так, щоб графік не виходив за межі області побудови.
 * Використовується як у рендерингу Canvas, так і під час розпізнавання натискань.
 */
private fun computeClampedPan(
    plotWidth: Float,
    zoomScale: Float,
    rawPanX: Float
): Float {
    val scaledWidth = plotWidth * zoomScale
    val minPan = (plotWidth - scaledWidth).coerceAtMost(0f)
    return rawPanX.coerceIn(minPan, 0f)
}

/**
 * Обчислює X-координату центру стовпчика або вузла лінійного графіка з урахуванням масштабу та зсуву.
 */
private fun computeElementCenterX(
    index: Int,
    totalCount: Int,
    plotLeft: Float,
    plotWidth: Float,
    zoomScale: Float,
    clampedPan: Float,
    chartMode: ChartMode
): Float {
    if (totalCount <= 0) return plotLeft
    return when (chartMode) {
        ChartMode.BAR, ChartMode.COMBO -> {
            val slotWidth = (plotWidth * zoomScale) / totalCount
            plotLeft + index * slotWidth + slotWidth / 2f + clampedPan
        }
        ChartMode.LINE -> {
            val stepX = if (totalCount > 1) {
                (plotWidth * zoomScale) / (totalCount - 1)
            } else {
                plotWidth / 2f
            }
            plotLeft + index * stepX + clampedPan
        }
    }
}

/**
 * Інтерактивний графік показників апаратних сенсорів.
 * Реалізує:
 * - одночасне відображення стовпчикового та лінійного графіків для одного набору даних (ChartMode.COMBO);
 * - шкалу значень по осі Y та синхронізовану часову вісь X;
 * - референсні лінії середнього (AVG), пікового (PEAK) та критичного порогового значень;
 * - масштабування Pinch-to-Zoom (1.0x–4.0x), горизонтальне панорамування та вибір точки дотиком.
 */
@Composable
fun InteractiveTelemetryChart(
    points: List<SensorTelemetryPoint>,
    chartMode: ChartMode,
    thresholdValue: Float,
    averageValue: Float,
    peakValue: Float,
    unit: String,
    selectedIndex: Int?,
    zoomScale: Float,
    onZoomChange: (Float) -> Unit,
    onPointSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return

    val primaryColor = MaterialTheme.colorScheme.primary
    val lineOverlayColor = MaterialTheme.colorScheme.secondary
    val avgLineColor = MaterialTheme.colorScheme.tertiary
    val thresholdColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val textMeasurer = rememberTextMeasurer()
    var panOffsetX by remember { mutableFloatStateOf(0f) }

    val currentZoomScale by rememberUpdatedState(zoomScale)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)
    val currentPoints by rememberUpdatedState(points)
    val currentChartMode by rememberUpdatedState(chartMode)
    val currentOnPointSelected by rememberUpdatedState(onPointSelected)

    LaunchedEffect(zoomScale) {
        if (zoomScale <= 1.01f) {
            panOffsetX = 0f
        }
    }

    val yAxisMax = remember(points, thresholdValue, peakValue) {
        val rawMax = maxOf(peakValue, thresholdValue, 1f)
        (rawMax * 1.18f).coerceAtLeast(5f)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(270.dp)
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    val leftAxisReserve = 46.dp.toPx()
                    val plotWidth = (size.width.toFloat() - leftAxisReserve).coerceAtLeast(1f)
                    val pts = currentPoints
                    if (pts.isEmpty()) return@detectTapGestures

                    val clampedPan = computeClampedPan(plotWidth, currentZoomScale, panOffsetX)
                    val mode = currentChartMode

                    val tappedIndex = when (mode) {
                        ChartMode.BAR, ChartMode.COMBO -> {
                            val slotWidth = (plotWidth * currentZoomScale) / pts.size
                            ((tapOffset.x - leftAxisReserve - clampedPan) / slotWidth)
                                .toInt()
                                .coerceIn(0, pts.lastIndex)
                        }
                        ChartMode.LINE -> {
                            pts.indices.minByOrNull { idx ->
                                val cx = computeElementCenterX(
                                    index = idx,
                                    totalCount = pts.size,
                                    plotLeft = leftAxisReserve,
                                    plotWidth = plotWidth,
                                    zoomScale = currentZoomScale,
                                    clampedPan = clampedPan,
                                    chartMode = ChartMode.LINE
                                )
                                abs(cx - tapOffset.x)
                            } ?: 0
                        }
                    }
                    currentOnPointSelected(tappedIndex)
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val leftAxisReserve = 46.dp.toPx()
                    val plotWidth = (size.width.toFloat() - leftAxisReserve).coerceAtLeast(1f)
                    val focusX = (centroid.x - leftAxisReserve).coerceIn(0f, plotWidth)

                    val oldZoom = currentZoomScale
                    val newZoom = (oldZoom * zoom).coerceIn(1f, 4.0f)
                    val zoomFactor = if (oldZoom > 0f) newZoom / oldZoom else 1f

                    val unclampedPanX = focusX - (focusX - panOffsetX) * zoomFactor + pan.x
                    panOffsetX = computeClampedPan(
                        plotWidth = plotWidth,
                        zoomScale = newZoom,
                        rawPanX = unclampedPanX
                    )
                    currentOnZoomChange(newZoom)
                }
            }
    ) {
        val leftAxisWidth = 46.dp.toPx()
        val bottomAxisHeight = 28.dp.toPx()
        val topPadding = 16.dp.toPx()
        val rightPadding = 8.dp.toPx()

        val plotWidth = (size.width - leftAxisWidth - rightPadding).coerceAtLeast(1f)
        val plotBottom = size.height - bottomAxisHeight
        val plotHeight = (plotBottom - topPadding).coerceAtLeast(1f)
        val clampedPan = computeClampedPan(plotWidth, zoomScale, panOffsetX)

        fun valueToY(value: Float): Float {
            val normalized = (value / yAxisMax).coerceIn(0f, 1f)
            return topPadding + plotHeight * (1f - normalized)
        }

        val ySteps = 4
        for (step in 0..ySteps) {
            val fraction = step.toFloat() / ySteps
            val tickValue = yAxisMax * fraction
            val y = valueToY(tickValue)

            drawLine(
                color = gridColor.copy(alpha = 0.4f),
                start = Offset(leftAxisWidth, y),
                end = Offset(leftAxisWidth + plotWidth, y),
                strokeWidth = 1.dp.toPx()
            )

            val tickText = String.format(Locale.US, "%.0f", tickValue)
            val measuredTick = textMeasurer.measure(
                text = tickText,
                style = TextStyle(color = labelColor, fontSize = 10.sp)
            )
            drawText(
                textLayoutResult = measuredTick,
                topLeft = Offset(
                    x = (leftAxisWidth - measuredTick.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = y - measuredTick.size.height / 2f
                )
            )
        }

        clipRect(
            left = leftAxisWidth,
            top = 0f,
            right = leftAxisWidth + plotWidth,
            bottom = size.height
        ) {
            selectedIndex?.let { selIdx ->
                if (selIdx in points.indices) {
                    val focusX = computeElementCenterX(
                        index = selIdx,
                        totalCount = points.size,
                        plotLeft = leftAxisWidth,
                        plotWidth = plotWidth,
                        zoomScale = zoomScale,
                        clampedPan = clampedPan,
                        chartMode = chartMode
                    )
                    drawLine(
                        color = lineOverlayColor.copy(alpha = 0.45f),
                        start = Offset(focusX, topPadding),
                        end = Offset(focusX, plotBottom),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                }
            }

            // 3. Стовпчиковий шар (режими BAR та COMBO)
            if (chartMode == ChartMode.BAR || chartMode == ChartMode.COMBO) {
                val slotWidth = (plotWidth * zoomScale) / points.size
                val barWidth = (slotWidth * 0.56f).coerceIn(4f, 36.dp.toPx())

                points.forEachIndexed { index, point ->
                    val centerX = computeElementCenterX(
                        index = index,
                        totalCount = points.size,
                        plotLeft = leftAxisWidth,
                        plotWidth = plotWidth,
                        zoomScale = zoomScale,
                        clampedPan = clampedPan,
                        chartMode = chartMode
                    )
                    val topY = valueToY(point.value)
                    val barHeight = (plotBottom - topY).coerceAtLeast(2f)
                    val isSelected = selectedIndex == index

                    val barColor = when {
                        isSelected -> lineOverlayColor
                        point.isExceeded -> thresholdColor.copy(alpha = 0.80f)
                        chartMode == ChartMode.COMBO -> primaryColor.copy(alpha = 0.35f)
                        else -> primaryColor.copy(alpha = 0.82f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX - barWidth / 2f, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            if (chartMode == ChartMode.LINE || chartMode == ChartMode.COMBO) {
                val linePath = Path()
                val fillPath = Path()
                val activeLineColor = if (chartMode == ChartMode.COMBO) lineOverlayColor else primaryColor

                points.forEachIndexed { index, point ->
                    val x = computeElementCenterX(
                        index = index,
                        totalCount = points.size,
                        plotLeft = leftAxisWidth,
                        plotWidth = plotWidth,
                        zoomScale = zoomScale,
                        clampedPan = clampedPan,
                        chartMode = chartMode
                    )
                    val y = valueToY(point.value)
                    if (index == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, plotBottom)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (index == points.lastIndex) {
                        fillPath.lineTo(x, plotBottom)
                        fillPath.close()
                    }
                }

                if (chartMode == ChartMode.LINE && points.size > 1) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.25f),
                                primaryColor.copy(alpha = 0.02f)
                            ),
                            startY = topPadding,
                            endY = plotBottom
                        )
                    )
                }

                drawPath(
                    path = linePath,
                    color = activeLineColor,
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                val showAllDots = (plotWidth * zoomScale) / points.size.coerceAtLeast(1) >= 12.dp.toPx()
                points.forEachIndexed { index, point ->
                    val isSelected = selectedIndex == index
                    if (showAllDots || isSelected || point.isExceeded) {
                        val x = computeElementCenterX(
                            index = index,
                            totalCount = points.size,
                            plotLeft = leftAxisWidth,
                            plotWidth = plotWidth,
                            zoomScale = zoomScale,
                            clampedPan = clampedPan,
                            chartMode = chartMode
                        )
                        val y = valueToY(point.value)
                        val dotColor = when {
                            isSelected -> lineOverlayColor
                            point.isExceeded -> thresholdColor
                            else -> activeLineColor
                        }
                        drawCircle(
                            color = dotColor,
                            radius = if (isSelected) 6.5.dp.toPx() else 3.8.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }

            val avgY = valueToY(averageValue)
            drawLine(
                color = avgLineColor.copy(alpha = 0.9f),
                start = Offset(leftAxisWidth, avgY),
                end = Offset(leftAxisWidth + plotWidth, avgY),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
            val avgTag = textMeasurer.measure(
                text = String.format(Locale.US, "AVG %.1f", averageValue),
                style = TextStyle(
                    color = avgLineColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
            drawText(
                textLayoutResult = avgTag,
                topLeft = Offset(leftAxisWidth + 4.dp.toPx(), (avgY - avgTag.size.height - 2.dp.toPx()).coerceAtLeast(2f))
            )

            if (thresholdValue <= yAxisMax) {
                val thresholdY = valueToY(thresholdValue)
                drawLine(
                    color = thresholdColor.copy(alpha = 0.92f),
                    start = Offset(leftAxisWidth, thresholdY),
                    end = Offset(leftAxisWidth + plotWidth, thresholdY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 6f), 0f)
                )
                val thresholdTag = textMeasurer.measure(
                    text = String.format(Locale.US, "Поріг %.1f %s", thresholdValue, unit),
                    style = TextStyle(
                        color = thresholdColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = thresholdTag,
                    topLeft = Offset(
                        x = (leftAxisWidth + plotWidth - thresholdTag.size.width - 4.dp.toPx()).coerceAtLeast(
                            leftAxisWidth
                        ),
                        y = (thresholdY - thresholdTag.size.height - 2.dp.toPx()).coerceAtLeast(2f)
                    )
                )
            }

            val minLabelSpacingPx = 56.dp.toPx()
            val effectiveStepPx = (plotWidth * zoomScale) / points.size.coerceAtLeast(1)
            val labelSkipStep = ceil(minLabelSpacingPx / effectiveStepPx).toInt().coerceAtLeast(1)

            points.forEachIndexed { index, point ->
                if (index % labelSkipStep == 0) {
                    val centerX = computeElementCenterX(
                        index = index,
                        totalCount = points.size,
                        plotLeft = leftAxisWidth,
                        plotWidth = plotWidth,
                        zoomScale = zoomScale,
                        clampedPan = clampedPan,
                        chartMode = chartMode
                    )
                    val measuredText = textMeasurer.measure(
                        text = point.timeLabel,
                        style = TextStyle(color = labelColor, fontSize = 10.sp)
                    )
                    val textX = centerX - measuredText.size.width / 2f
                    val textY = plotBottom + 6.dp.toPx()

                    if (textX + measuredText.size.width >= leftAxisWidth && textX <= leftAxisWidth + plotWidth) {
                        drawText(
                            textLayoutResult = measuredText,
                            topLeft = Offset(textX, textY)
                        )
                    }
                }
            }
        }
    }
}
