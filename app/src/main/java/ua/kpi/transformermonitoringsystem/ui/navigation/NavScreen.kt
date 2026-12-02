package ua.kpi.transformermonitoringsystem.ui.navigation

sealed class NavScreen(val route: String) {
    object List : NavScreen("transformer_list")
    object Form : NavScreen("transformer_form")
    object Details : NavScreen("transformer_details/{transformerId}") {
        fun createRoute(transformerId: Int) = "transformer_details/$transformerId"
    }
    object HardwareSensors : NavScreen("hardware_sensors")
    object TelemetryAnalytics : NavScreen("telemetry_analytics")
    object CustomWidgets : NavScreen("custom_widgets")
}
