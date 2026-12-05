package com.example.metersapp

import android.os.Bundle
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.example.metersapp.utils.AppSettings
import android.widget.CheckBox

class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        settings = AppSettings(this)

        val reminderCheckbox = findViewById<android.widget.CheckBox>(R.id.reminderCheckbox)
        val daySpinner = findViewById<android.widget.Spinner>(R.id.daySpinner)

        // Заполняем спиннер числами от 1 до 31
        val daysList = (1..31).toList()
        val spinnerAdapter = android.widget.ArrayAdapter(this, android.R.layout.simple_spinner_item, daysList)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        daySpinner.adapter = spinnerAdapter

        // Устанавливаем текущие значения из настроек
        reminderCheckbox.isChecked = settings.isReminderEnabled
        daySpinner.setSelection(daysList.indexOf(settings.reminderDay).coerceAtLeast(0))

        // Сохраняем при переключении галочки
        reminderCheckbox.setOnCheckedChangeListener { _, isChecked ->
            settings.isReminderEnabled = isChecked
        }

        // Сохраняем при выборе дня в спиннере
        daySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                settings.reminderDay = daysList[position]
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        val radioGroup = findViewById<RadioGroup>(R.id.themeRadioGroup)
        val radioSystem = findViewById<android.widget.RadioButton>(R.id.radioSystem)
        val radioLight = findViewById<android.widget.RadioButton>(R.id.radioLight)
        val radioDark = findViewById<android.widget.RadioButton>(R.id.radioDark)

        // Показываем версию приложения
        val versionText = findViewById<TextView>(R.id.versionText)
        versionText.text = "Версия приложения: ${BuildConfig.VERSION_NAME}"

        // Устанавливаем галочку на текущей теме
        when (settings.themeMode) {
            1 -> radioLight.isChecked = true
            2 -> radioDark.isChecked = true
            else -> radioSystem.isChecked = true
        }

        // Обработка переключения темы
        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            val newMode = when (checkedId) {
                R.id.radioLight -> 1
                R.id.radioDark -> 2
                else -> 0
            }

            if (settings.themeMode != newMode) {
                settings.themeMode = newMode
                applyTheme(newMode)
            }
        }

        // Очистка кэша
        findViewById<Button>(R.id.clearCacheButton).setOnClickListener {
            try {
                cacheDir.deleteRecursively()
                Toast.makeText(this, "Кэш успешно очищен!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Ошибка очистки", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun applyTheme(mode: Int) {
        when (mode) {
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
        // Пересоздаем активити, чтобы тема применилась мгновенно
        recreate()
    }
}