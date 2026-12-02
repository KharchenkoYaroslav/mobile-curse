package ua.kpi.transformermonitoringsystem.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Єдиний репозиторій стану інтерактивних дій зі сповіщень.
 * Використовується одночасно у BroadcastReceiver та ViewModel для миттєвого оновлення UI.
 */
@Singleton
class AlertStateRepository @Inject constructor() {

    private val _lastActionStatus = MutableStateFlow("Очікування дій оператора...")
    val lastActionStatus: StateFlow<String> = _lastActionStatus.asStateFlow()

    fun recordNotificationAction(actionDescription: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _lastActionStatus.value = "[$time] $actionDescription"
    }
}
