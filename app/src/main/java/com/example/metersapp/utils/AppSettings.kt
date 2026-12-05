package com.example.metersapp.utils

import android.content.Context

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("meters_settings", Context.MODE_PRIVATE)

    // Храним статус Pro-версии. По умолчанию — false (бесплатная).
    var isProVersion: Boolean
        get() = prefs.getBoolean("is_pro_version", false)
        set(value) = prefs.edit().putBoolean("is_pro_version", value).apply()

    // 0 = Системная, 1 = Светлая, 2 = Темная
    var themeMode: Int
        get() = prefs.getInt("theme_mode", 0)
        set(value) = prefs.edit().putInt("theme_mode", value).apply()

    // Включены ли напоминания о передаче показаний
    var isReminderEnabled: Boolean
        get() = prefs.getBoolean("is_reminder_enabled", true)
        set(value) = prefs.edit().putBoolean("is_reminder_enabled", value).apply()

    // В какой день месяца напоминать (по умолчанию 20-е)
    var reminderDay: Int
        get() = prefs.getInt("reminder_day", 20)
        set(value) = prefs.edit().putInt("reminder_day", value).apply()

}