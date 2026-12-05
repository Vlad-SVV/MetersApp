package com.example.metersapp

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate // <-- Добавили импорт
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.metersapp.data.entity.MeterObject
import com.example.metersapp.ui.adapter.ObjectAdapter
import com.example.metersapp.ui.viewmodel.MainViewModel
import com.example.metersapp.utils.AppSettings
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    // Лаунчер для запроса разрешения на уведомления
    private val requestNotificationPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            android.widget.Toast.makeText(this, "Уведомления отключены", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private val viewModel: MainViewModel by viewModels()
    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Применяем сохраненную тему ДО setContentView
        settings = AppSettings(this)
        when (settings.themeMode) {
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }

        setContentView(R.layout.activity_main)

        // Запрос разрешения на уведомления для Android 13+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 2. Защита от перекрытия панелями
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val statusBar = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
            val navBar = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom
            view.setPadding(0, statusBar, 0, navBar)
            insets
        }

        // 3. Кнопка настроек
        findViewById<android.widget.ImageButton>(R.id.settingsButton).setOnClickListener {
            startActivity(android.content.Intent(this, SettingsActivity::class.java))
        }

        settings.isProVersion = false

        /*
        // СЕКРЕТНЫЙ ПЕРЕКЛЮЧАТЕЛЬ (зажать на 3 секунды)
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val proRunnable = Runnable {
            settings.isProVersion = !settings.isProVersion
            val status = if (settings.isProVersion) "ВКЛЮЧЕН (Безлимит)" else "ВЫКЛЮЧЕН (Лимиты)"
            android.widget.Toast.makeText(this, "Pro-режим: $status", android.widget.Toast.LENGTH_LONG).show()
        }

        findViewById<android.widget.TextView>(R.id.titleText).setOnTouchListener { _, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    handler.postDelayed(proRunnable, 3000)
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(proRunnable)
                    true
                }
                else -> false
            }
        }
        */

        val recyclerView = findViewById<RecyclerView>(R.id.objectsRecyclerView)
        val addButton = findViewById<Button>(R.id.addObjectButton)
        val emptyStateLayout = findViewById<android.view.View>(R.id.emptyStateLayout)

        val adapter = ObjectAdapter(
            onClick = { obj ->
                val intent = android.content.Intent(this, MeterListActivity::class.java)
                intent.putExtra(MeterListActivity.EXTRA_OBJECT_NAME, obj.name)
                intent.putExtra(MeterListActivity.EXTRA_OBJECT_ID, obj.id)
                startActivity(intent)
            },
            onLongClick = { obj ->
                showObjectActionsDialog(obj)
            }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        lifecycleScope.launch {
            viewModel.objects.collect { list ->
                adapter.submitList(list)
                emptyStateLayout.visibility = if (list.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            }
        }

        addButton.setOnClickListener {
            showAddEditObjectDialog(null)
        }
    }

    private fun showObjectActionsDialog(obj: MeterObject) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle(obj.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showAddEditObjectDialog(obj)
                    1 -> confirmDeleteObject(obj)
                }
            }
            .show()
    }

    private fun confirmDeleteObject(obj: MeterObject) {
        AlertDialog.Builder(this)
            .setTitle("Удалить объект?")
            .setMessage("Внимание! Все счётчики и показания, привязанные к этому объекту, также будут удалены. Это действие нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ ->
                viewModel.deleteObject(obj)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAddEditObjectDialog(existing: MeterObject?) {
        val input = EditText(this)

        if (existing == null && !settings.isProVersion && viewModel.objects.value.size >= 1) {
            AlertDialog.Builder(this)
                .setTitle("Ограничение бесплатной версии")
                .setMessage("В бесплатной версии можно создать только 1 объект.\n\nВ будущем здесь появится кнопка «Купить Pro».")
                .setPositiveButton("Понятно", null)
                .show()
            return
        }

        if (existing != null) {
            input.setText(existing.name)
        }

        val title = if (existing == null) "Новый объект" else "Редактировать объект"
        val message = if (existing == null) "Введите название (например, «Квартира» или «Дом»)" else "Измените название объекта"

        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setView(input)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    if (existing == null) {
                        viewModel.addObject(name)
                    } else {
                        viewModel.updateObject(existing.copy(name = name))
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}