package com.example.metersapp

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.metersapp.data.entity.Meter
import com.example.metersapp.data.entity.MeterType
import com.example.metersapp.ui.adapter.MeterAdapter
import com.example.metersapp.ui.viewmodel.MeterListViewModel
import com.example.metersapp.utils.AppSettings
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MeterListActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_OBJECT_NAME = "extra_object_name"
        const val EXTRA_OBJECT_ID = "extra_object_id"
    }

    private val viewModel: MeterListViewModel by viewModels()
    private lateinit var adapter: MeterAdapter
    private var objectId: Long = 0
    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_meter_list)

        // Защита от перекрытия нижней панелью навигации
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val statusBar = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
            val navBar = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom
            view.setPadding(0, statusBar, 0, navBar)
            insets
        }

        settings = AppSettings(this)

        val objectName = intent.getStringExtra(EXTRA_OBJECT_NAME) ?: "Объект"
        objectId = intent.getLongExtra(EXTRA_OBJECT_ID, 0)

        findViewById<TextView>(R.id.objectNameText).text = objectName

        val recyclerView = findViewById<RecyclerView>(R.id.metersRecyclerView)
        val emptyText = findViewById<TextView>(R.id.emptyText)
        val addButton = findViewById<Button>(R.id.addMeterButton)

        adapter = MeterAdapter(
            onClick = { meter ->
                val intent = android.content.Intent(this, MeterDetailActivity::class.java)
                intent.putExtra(MeterDetailActivity.EXTRA_METER_ID, meter.id)
                startActivity(intent)
            },
            onLongClick = { meter ->
                showMeterActionsDialog(meter)
            }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        viewModel.setObjectId(objectId)

        lifecycleScope.launch {
            viewModel.meters.collect { list ->
                adapter.submitList(list)
                emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                recyclerView.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
            }
        }

        addButton.setOnClickListener {
            if (!settings.isProVersion && viewModel.meters.value.size >= 2) {
                AlertDialog.Builder(this)
                    .setTitle("Ограничение бесплатной версии")
                    .setMessage("В бесплатной версии к одному объекту можно добавить не более 2 счётчиков.")
                    .setPositiveButton("Понятно", null)
                    .show()
            } else {
                showAddEditMeterDialog(null)
            }
        }
    }

    /** Меню действий при долгом нажатии на счётчик */
    private fun showMeterActionsDialog(meter: Meter) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this)
            .setTitle(meter.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showAddEditMeterDialog(meter)
                    1 -> confirmDeleteMeter(meter)
                }
            }
            .show()
    }

    /** Подтверждение удаления */
    private fun confirmDeleteMeter(meter: Meter) {
        AlertDialog.Builder(this)
            .setTitle("Удалить счётчик?")
            .setMessage("Внимание! Все показания, привязанные к этому счётчику, также будут удалены. Это действие нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ ->
                viewModel.deleteMeter(meter)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    /** Диалог добавления / редактирования счётчика */
    private fun showAddEditMeterDialog(existing: Meter?) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_meter, null)
        val typeSpinner = dialogView.findViewById<Spinner>(R.id.typeSpinner)
        val nameInput = dialogView.findViewById<EditText>(R.id.nameInput)
        val serialInput = dialogView.findViewById<EditText>(R.id.serialInput)
        val verificationDateInput = dialogView.findViewById<EditText>(R.id.verificationDateInput)
        val verificationEndDateInput = dialogView.findViewById<EditText>(R.id.verificationEndDateInput)
        val twoTariffCheckbox = dialogView.findViewById<CheckBox>(R.id.twoTariffCheckbox)
        val tariffInput = dialogView.findViewById<EditText>(R.id.tariffInput)
        val tariffNightInput = dialogView.findViewById<EditText>(R.id.tariffNightInput)

        val types = listOf("Холодная вода", "Горячая вода", "Электроэнергия", "Газ")
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, types)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        typeSpinner.adapter = spinnerAdapter

        // Календарь для дат
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        verificationDateInput.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                val c = Calendar.getInstance(); c.set(y, m, d); verificationDateInput.setText(dateFormat.format(c.time))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        verificationEndDateInput.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(this, { _, y, m, d ->
                val c = Calendar.getInstance(); c.set(y, m, d); verificationEndDateInput.setText(dateFormat.format(c.time))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        typeSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                twoTariffCheckbox.visibility = if (position == 2) View.VISIBLE else View.GONE
                if (position != 2) {
                    twoTariffCheckbox.isChecked = false
                    tariffNightInput.visibility = View.GONE
                }
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        twoTariffCheckbox.setOnCheckedChangeListener { _, checked ->
            tariffNightInput.visibility = if (checked && typeSpinner.selectedItemPosition == 2) View.VISIBLE else View.GONE
        }

        // Если редактируем — заполняем поля текущими данными
        if (existing != null) {
            typeSpinner.setSelection(when (existing.type) {
                MeterType.COLD_WATER -> 0
                MeterType.HOT_WATER -> 1
                MeterType.ELECTRICITY -> 2
                MeterType.GAS -> 3 // <--- ДОБАВИТЬ ВОТ ЭТУ СТРОКУ
            })
            nameInput.setText(existing.name)
            serialInput.setText(existing.serialNumber)
            verificationDateInput.setText(dateFormat.format(Date(existing.verificationDate)))
            verificationEndDateInput.setText(dateFormat.format(Date(existing.verificationEndDate)))
            twoTariffCheckbox.isChecked = existing.isTwoTariff
            tariffInput.setText(existing.tariff?.toString() ?: "")
            tariffNightInput.setText(existing.tariffNight?.toString() ?: "")
        }

        val title = if (existing == null) "Новый счётчик" else "Редактировать счётчик"

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(dialogView)
            .setPositiveButton("Сохранить") { _, _ ->
                val type = when (typeSpinner.selectedItemPosition) {
                    0 -> MeterType.COLD_WATER
                    1 -> MeterType.HOT_WATER
                    2 -> MeterType.ELECTRICITY
                    else -> MeterType.GAS // <-- Добавили это
                }
                val name = nameInput.text.toString().trim()
                val serial = serialInput.text.toString().trim()
                val tariff = tariffInput.text.toString().replace(',', '.').toDoubleOrNull()
                val tariffNight = tariffNightInput.text.toString().replace(',', '.').toDoubleOrNull()

                if (name.isEmpty() || serial.isEmpty()) return@setPositiveButton

                val vDate = try { dateFormat.parse(verificationDateInput.text.toString())?.time } catch (e: Exception) { null } ?: System.currentTimeMillis()
                val vEndDate = try { dateFormat.parse(verificationEndDateInput.text.toString())?.time } catch (e: Exception) { null } ?: System.currentTimeMillis()

                if (existing == null) {
                    viewModel.addMeter(objectId, type, name, serial, vDate, vEndDate, twoTariffCheckbox.isChecked, tariff, tariffNight)
                } else {
                    viewModel.updateMeter(existing.copy(
                        type = type, name = name, serialNumber = serial,
                        verificationDate = vDate, verificationEndDate = vEndDate,
                        isTwoTariff = twoTariffCheckbox.isChecked, tariff = tariff, tariffNight = tariffNight
                    ))
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}