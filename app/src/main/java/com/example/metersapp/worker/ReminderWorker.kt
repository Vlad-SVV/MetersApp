package com.example.metersapp.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.metersapp.MainActivity
import com.example.metersapp.R
import com.example.metersapp.data.AppDatabase
import com.example.metersapp.utils.AppSettings
import java.util.Calendar

class ReminderWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = AppSettings(applicationContext)

        // 1. Если напоминания выключены в настройках, просто выходим
        if (!settings.isReminderEnabled) return Result.success()

        // 2. Проверяем, сегодня ли нужный день
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

        if (currentDay == settings.reminderDay) {
            // 3. Проверяем, вводил ли пользователь показания в этом месяце
            if (!hasReadingsThisMonth(calendar)) {
                showNotification()
            }
        }

        return Result.success()
    }

    private suspend fun hasReadingsThisMonth(calendar: Calendar): Boolean {
        // Начало месяца
        val startOfMonth = Calendar.getInstance()
        startOfMonth.timeInMillis = calendar.timeInMillis
        startOfMonth.set(Calendar.DAY_OF_MONTH, 1)
        startOfMonth.set(Calendar.HOUR_OF_DAY, 0)
        startOfMonth.set(Calendar.MINUTE, 0)
        startOfMonth.set(Calendar.SECOND, 0)
        startOfMonth.set(Calendar.MILLISECOND, 0)

        // Конец месяца
        val endOfMonth = Calendar.getInstance()
        endOfMonth.timeInMillis = calendar.timeInMillis
        endOfMonth.set(Calendar.DAY_OF_MONTH, endOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH))
        endOfMonth.set(Calendar.HOUR_OF_DAY, 23)
        endOfMonth.set(Calendar.MINUTE, 59)
        endOfMonth.set(Calendar.SECOND, 59)
        endOfMonth.set(Calendar.MILLISECOND, 999)

        val db = AppDatabase.getInstance(applicationContext)
        val count = db.readingDao().getReadingsCountInPeriod(startOfMonth.timeInMillis, endOfMonth.timeInMillis)

        // ВЫВОДИМ В ЛОГИ, ЧТО НАШЛА ПРОГРАММА
        android.util.Log.d("REMINDER_TEST", "Найдено показаний за этот месяц: $count")

        return count > 0
    }

    private fun showNotification() {
        val channelId = "meter_reminders"
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Напоминания о показаниях", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(applicationContext, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_cold_water) // Оставляем вашу любимую иконку
            .setContentTitle("Пора передать показания!")
            .setContentText("Не забудьте внести показания счётчиков за этот месяц.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(1, notification)
        } catch (e: SecurityException) {}
    }
}