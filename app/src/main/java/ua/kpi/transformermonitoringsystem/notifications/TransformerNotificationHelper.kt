package ua.kpi.transformermonitoringsystem.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ua.kpi.transformermonitoringsystem.MainActivity
import ua.kpi.transformermonitoringsystem.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

// Допоміжний компонент формування повідомлень сповіщень
@Singleton
class TransformerNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_CRITICAL_ID = "transformer_critical_channel"
        const val CHANNEL_MAINTENANCE_ID = "transformer_maintenance_channel"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_ALERT_TITLE = "extra_alert_title"

        private val notificationIdGenerator = AtomicInteger(1001)
    }

    init {
        createNotificationChannels()
    }

    fun nextNotificationId(): Int = notificationIdGenerator.getAndIncrement()

    private fun createNotificationChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val criticalChannel = NotificationChannel(
            CHANNEL_CRITICAL_ID,
            "Критичні аварії трансформаторів",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Миттєві сповіщення при перевищенні порогів магнітного поля або вібрації"
            enableVibration(true)
        }

        val maintenanceChannel = NotificationChannel(
            CHANNEL_MAINTENANCE_ID,
            "Регламентне обслуговування",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Нагадування про перевірку підстанцій"
        }

        manager.createNotificationChannel(criticalChannel)
        manager.createNotificationChannel(maintenanceChannel)
    }

    fun showInteractiveCriticalAlert(
        title: String,
        message: String,
        notificationId: Int = nextNotificationId()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Унікальні requestCode (notificationId * 10 + offset) запобігають колізіям PendingIntent
        val confirmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_CONFIRM
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ALERT_TITLE, title)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_ALERT_TITLE, title)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CRITICAL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$title (#$notificationId)")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "Підтвердити", confirmPendingIntent)
            .addAction(0, "Відкласти (1 хв)", snoozePendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
    fun showMaintenanceReminder(
        notificationId: Int = nextNotificationId(),
        title: String,
        message: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_MAINTENANCE_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
