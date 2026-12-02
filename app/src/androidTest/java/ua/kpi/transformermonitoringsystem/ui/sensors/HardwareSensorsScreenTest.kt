package ua.kpi.transformermonitoringsystem.ui.sensors

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ua.kpi.transformermonitoringsystem.ui.theme.TransformerMonitoringSystemTheme

// Андроїд тест екрана сенсорів
class HardwareSensorsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun displaysSensorTelemetryAndThresholdExceededIndicator() {
        composeTestRule.setContent {
            TransformerMonitoringSystemTheme(dynamicColor = false) {
                HardwareSensorsScreen(
                    isMagneticEnabled = true,
                    isAccelerometerEnabled = true,
                    magneticValue = 125.0f, // перевищує поріг 100.0
                    vibrationValue = 1.2f,  // в межах норми (< 2.5)
                    magneticThreshold = 100.0f,
                    vibrationThreshold = 2.5f,
                    alertActionStatus = "Очікування дій оператора...",
                    filteredLogEntries = emptyList(),
                    selectedFilter = SensorLogFilter.ALL,
                    selectedSort = SensorLogSort.TIME_DESC,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {},
                    onNavigateToCustomWidgets = {},
                    onMagneticToggle = {},
                    onAccelerometerToggle = {},
                    onMagneticThresholdChange = {},
                    onVibrationThresholdChange = {},
                    onFilterSelected = {},
                    onSortSelected = {},
                    onClearLogs = {},
                    onTriggerAlert = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Діагностика сенсорів").assertIsDisplayed()
        composeTestRule.onNodeWithText("Магнітне поле осердя").assertIsDisplayed()
        composeTestRule.onNodeWithText("Вібрація корпусу").assertIsDisplayed()
        composeTestRule.onNodeWithText("ПОРІГ ПЕРЕВИЩЕНО!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Норма").assertIsDisplayed()
    }

    @Test
    fun displaysPlaceholderWhenAllSensorsDisabledAndEnablesOnClick() {
        var magneticEnabledCalled = false
        var accelEnabledCalled = false

        composeTestRule.setContent {
            TransformerMonitoringSystemTheme(dynamicColor = false) {
                HardwareSensorsScreen(
                    isMagneticEnabled = false,
                    isAccelerometerEnabled = false,
                    magneticValue = 0f,
                    vibrationValue = 0f,
                    magneticThreshold = 100f,
                    vibrationThreshold = 2.5f,
                    alertActionStatus = "Очікування дій оператора...",
                    filteredLogEntries = emptyList(),
                    selectedFilter = SensorLogFilter.ALL,
                    selectedSort = SensorLogSort.TIME_DESC,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {},
                    onNavigateToCustomWidgets = {},
                    onMagneticToggle = { if (it) magneticEnabledCalled = true },
                    onAccelerometerToggle = { if (it) accelEnabledCalled = true },
                    onMagneticThresholdChange = {},
                    onVibrationThresholdChange = {},
                    onFilterSelected = {},
                    onSortSelected = {},
                    onClearLogs = {},
                    onTriggerAlert = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Усі апаратні сенсори вимкнено").assertIsDisplayed()
        composeTestRule.onNodeWithText("Увімкнути всі сенсори").performClick()

        assertTrue(magneticEnabledCalled)
        assertTrue(accelEnabledCalled)
    }

    @Test
    fun clickingTestAlertButtonTriggersCallback() {
        var alertTriggered = false

        composeTestRule.setContent {
            TransformerMonitoringSystemTheme(dynamicColor = false) {
                HardwareSensorsScreen(
                    isMagneticEnabled = true,
                    isAccelerometerEnabled = false,
                    magneticValue = 45.0f,
                    vibrationValue = 0f,
                    magneticThreshold = 100f,
                    vibrationThreshold = 2.5f,
                    alertActionStatus = "Очікування дій оператора...",
                    filteredLogEntries = emptyList(),
                    selectedFilter = SensorLogFilter.ALL,
                    selectedSort = SensorLogSort.TIME_DESC,
                    onNavigateBack = {},
                    onNavigateToAnalytics = {},
                    onNavigateToCustomWidgets = {},
                    onMagneticToggle = {},
                    onAccelerometerToggle = {},
                    onMagneticThresholdChange = {},
                    onVibrationThresholdChange = {},
                    onFilterSelected = {},
                    onSortSelected = {},
                    onClearLogs = {},
                    onTriggerAlert = { alertTriggered = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Тест критичного сповіщення").performClick()
        assertTrue(alertTriggered)
    }
}
