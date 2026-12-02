package ua.kpi.transformermonitoringsystem.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import java.util.concurrent.TimeUnit
import javax.inject.Inject


// Обробник натискань на інтерактивні кнопки у сповіщенні без відкриття UI застосунку.

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CONFIRM = "ua.kpi.transformermonitoringsystem.ACTION_CONFIRM_ALERT"
        const val ACTION_SNOOZE = "ua.kpi.transformermonitoringsystem.ACTION_SNOOZE_ALERT"
        const val ACTION_ACKNOWLEDGE = "ua.kpi.transformermonitoringsystem.ACTION_ACKNOWLEDGE"
    }

    @Inject
    lateinit var alertStateRepository: AlertStateRepository

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(
            TransformerNotificationHelper.EXTRA_NOTIFICATION_ID,
            -1
        )
        val alertTitle = intent.getStringExtra(
            TransformerNotificationHelper.EXTRA_ALERT_TITLE
        ) ?: "Тривога підстанції"

        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }

        when (intent.action) {
            ACTION_CONFIRM, ACTION_ACKNOWLEDGE -> {
                alertStateRepository.recordNotificationAction(
                    "Підтверджено оператором: «$alertTitle» (ID #$notificationId)"
                )
            }

            ACTION_SNOOZE -> {
                val inputData = Data.Builder()
                    .putString(TransformerNotificationHelper.EXTRA_ALERT_TITLE, alertTitle)
                    .build()

                val snoozeRequest = OneTimeWorkRequestBuilder<MaintenanceReminderWorker>()
                    .setInitialDelay(1, TimeUnit.MINUTES)
                    .setInputData(inputData)
                    .build()

                WorkManager.getInstance(context).enqueue(snoozeRequest)
                alertStateRepository.recordNotificationAction(
                    "Відкладено на 1 хв через WorkManager: «$alertTitle»"
                )
            }
        }
    }
}
