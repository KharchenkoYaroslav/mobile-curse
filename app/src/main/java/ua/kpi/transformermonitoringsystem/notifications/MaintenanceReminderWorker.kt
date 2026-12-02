package ua.kpi.transformermonitoringsystem.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

// Компонент створення сповіщень
class MaintenanceReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "Регламентний огляд трансформатора"
        val message = inputData.getString(KEY_MESSAGE)
            ?: "Перевірте електромагнітну індукцію та та рівень вібрації підстанції."
        val isCritical = inputData.getBoolean(KEY_IS_CRITICAL, false)

        val helper = TransformerNotificationHelper(applicationContext)
        if (isCritical) {
            helper.showInteractiveCriticalAlert(
                title = title,
                message = message
            )
        } else {
            helper.showMaintenanceReminder(
                title = title,
                message = message
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "key_title"
        const val KEY_MESSAGE = "key_message"
        const val KEY_IS_CRITICAL = "key_is_critical"
    }
}
