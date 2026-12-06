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
            // 3. Проверяем, есть ли уже показания за этот месяц
            val hasReadings = hasReadingsThisMonth(calendar)

            // 4. Передаем результат в уведомление (true = есть, false = нет)
            showNotification(hasReadings)
        }

        return Result.success()
    }

    private suspend fun hasReadingsThisMonth(calendar: Calendar): Boolean {
        // Начало месяца
        val startOfMonth = calendar.clone() as Calendar
        startOfMonth.set(Calendar.DAY_OF_MONTH, 1)
        startOfMonth.set(Calendar.HOUR_OF_DAY, 0)
        startOfMonth.set(Calendar.MINUTE, 0)
        startOfMonth.set(Calendar.SECOND, 0)
        startOfMonth.set(Calendar.MILLISECOND, 0)

        // Конец месяца
        val endOfMonth = calendar.clone() as Calendar
        endOfMonth.set(Calendar.DAY_OF_MONTH, endOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH))
        endOfMonth.set(Calendar.HOUR_OF_DAY, 23)
        endOfMonth.set(Calendar.MINUTE, 59)
        endOfMonth.set(Calendar.SECOND, 59)
        endOfMonth.set(Calendar.MILLISECOND, 999)

        val db = AppDatabase.getInstance(applicationContext)
        val count = db.readingDao().getReadingsCountInPeriod(startOfMonth.timeInMillis, endOfMonth.timeInMillis)

        return count > 0
    }

    private fun showNotification(hasReadings: Boolean) {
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

        // --- НОВАЯ ЛОГИКА ТЕКСТА ---
        val title: String
        val text: String

        if (hasReadings) {
            // Показания уже есть, нужно только передать
            title = "Пора передать показания в УК!"
            text = "Вы уже ввели показания в этом месяце. Не забудьте передать их в управляющую компанию."
        } else {
            // Показаний нет, нужно и снять, и передать
            title = "Пора снять и передать показания!"
            text = "Вы еще не вводили показания в этом месяце. Снимите данные со счётчиков и передайте их в УК."
        }
        // ---------------------------

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_cold_water)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)) // Чтобы текст не обрезался
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(1, notification)
        } catch (e: SecurityException) {}
    }
}