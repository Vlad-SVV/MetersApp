package com.example.metersapp

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.metersapp.data.entity.Meter
import com.example.metersapp.data.entity.MeterType
import com.example.metersapp.data.entity.Reading
import com.example.metersapp.ui.adapter.ReadingAdapter
import com.example.metersapp.ui.viewmodel.MeterDetailViewModel
import kotlinx.coroutines.launch
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.components.XAxis

import android.widget.ListView
import android.widget.ArrayAdapter
import android.widget.LinearLayout

import com.example.metersapp.data.entity.Tariff

class MeterDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_METER_ID = "extra_meter_id"
    }

    private val viewModel: MeterDetailViewModel by viewModels()
    private lateinit var adapter: ReadingAdapter
    private var meterId: Long = 0
    private var currentMeter: Meter? = null

    private val createCsvLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) {
            writeCsvToUri(uri)
        }
    }

    private val openCsvLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            viewModel.importReadings(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_meter_detail)

        // Логика сворачивания графика
        val toggleBtn = findViewById<TextView>(R.id.toggleChartButton)
        val chartContainer = findViewById<android.view.View>(R.id.chartContainer)
        var isChartVisible = true

        toggleBtn.setOnClickListener {
            isChartVisible = !isChartVisible
            if (isChartVisible) {
                chartContainer.visibility = android.view.View.VISIBLE
                toggleBtn.text = "📉 Свернуть график"
            } else {
                chartContainer.visibility = android.view.View.GONE
                toggleBtn.text = "📈 Показать график"
            }
        }

        // Защита от перекрытия и сверху, и снизу
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val statusBarHeight = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
            val navBarHeight = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom
            view.setPadding(0, statusBarHeight, 0, navBarHeight)
            insets
        }

        meterId = intent.getLongExtra(EXTRA_METER_ID, 0)

        findViewById<ImageButton>(R.id.menuButton).setOnClickListener { view ->
            val popup = PopupMenu(this, view)
            popup.menu.add(0, 1, 0, "История тарифов")
            popup.menu.add(0, 2, 1, "Экспорт в CSV")
            popup.menu.add(0, 3, 2, "Импорт из CSV")

            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> { showTariffHistoryDialog(); true }
                    2 -> {
                        val meter = currentMeter
                        if (meter != null) {
                            val safeName = meter.name.replace(" ", "_")
                            val safeSerial = meter.serialNumber.replace(" ", "_")
                            val fileName = "Meter_${safeName}_${safeSerial}_${System.currentTimeMillis()}.csv"
                            createCsvLauncher.launch(fileName)
                        }
                        true
                    }
                    3 -> { openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain", "*/*")); true }
                    else -> false
                }
            }
            popup.show()
        }

        val recyclerView = findViewById<RecyclerView>(R.id.readingsRecyclerView)
        val emptyText = findViewById<TextView>(R.id.emptyText)
        val addReadingButton = findViewById<Button>(R.id.addReadingButton)

        adapter = ReadingAdapter { reading ->
            showReadingActionsDialog(reading)
        }
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        viewModel.setMeterId(meterId)

        lifecycleScope.launch {
            viewModel.importStatus.collect { message ->
                if (message != null) {
                    android.widget.Toast.makeText(this@MeterDetailActivity, message, android.widget.Toast.LENGTH_LONG).show()
                    viewModel.clearImportStatus()
                }
            }
        }

        lifecycleScope.launch {
            viewModel.meter.collect { meter ->
                meter?.let {
                    currentMeter = it
                    bindMeterInfo(it)
                    val currentList = viewModel.readings.value
                    // БЫЛО: adapter.submitList(currentList, it.type, it.isTwoTariff, it.tariff, it.tariffNight)
                    // СТАЛО:
                    adapter.submitList(currentList, it.type, it.isTwoTariff, viewModel.tariffs.value)
                    emptyText.visibility = if (currentList.isEmpty()) View.VISIBLE else View.GONE
                    recyclerView.visibility = if (currentList.isEmpty()) View.GONE else View.VISIBLE
                }
            }
        }

        lifecycleScope.launch {
            viewModel.readings.collect { list ->
                val meter = currentMeter
                if (meter != null) {
                    // БЫЛО: adapter.submitList(list, meter.type, meter.isTwoTariff, meter.tariff, meter.tariffNight)
                    // СТАЛО:
                    adapter.submitList(list, meter.type, meter.isTwoTariff, viewModel.tariffs.value)
                    updateChart(list, viewModel.tariffs.value)
                }
                emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                recyclerView.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
            }
        }

        // Слушаем изменения тарифов, чтобы пересчитывать стоимость
        lifecycleScope.launch {
            viewModel.tariffs.collect { tariffsList ->
                val meter = currentMeter
                if (meter != null) {
                    val currentList = viewModel.readings.value
                    adapter.submitList(currentList, meter.type, meter.isTwoTariff, tariffsList)
                    updateChart(currentList, viewModel.tariffs.value)
                }
            }
        }

        addReadingButton.setOnClickListener { showReadingDialog(null) }

        // Настройка графика
        val chart = findViewById<LineChart>(R.id.consumptionChart)
        chart.description.isEnabled = false // Убираем текст в углу
        chart.legend.isEnabled = false      // Убираем легенду
        chart.setTouchEnabled(false)        // Отключаем зум/скролл пальцем (чтобы не мешал листать)
        chart.axisRight.isEnabled = false   // Убираем правую ось Y

        // Настройка нижней оси (X)
        val xAxis = chart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.setDrawGridLines(false)       // Убираем сетку по вертикали
        xAxis.granularity = 1f

        // Настройка левой оси (Y)
        chart.axisLeft.setDrawGridLines(true)
        chart.axisLeft.axisMinimum = 0f     // Расход не может быть отрицательным
    }


    private fun updateChart(readings: List<Reading>, currentTariffs: List<Tariff>) {
        val chart = findViewById<com.github.mikephil.charting.charts.LineChart>(R.id.consumptionChart)
        val totalConsText = findViewById<TextView>(R.id.totalConsumptionText)
        val totalCostText = findViewById<TextView>(R.id.totalCostText)
        val totalsLayout = findViewById<android.view.View>(R.id.totalsLayout)
        val meter = currentMeter ?: return

        if (readings.size < 2) {
            chart.clear()
            chart.setNoDataText("Добавьте больше показаний для графика")
            chart.invalidate()
            totalsLayout.visibility = android.view.View.GONE

            // Прячем кнопку переключения, если графика нет
            findViewById<TextView>(R.id.toggleChartButton).visibility = android.view.View.GONE
            return
        } else {
            // Показываем кнопку, если данные есть
            findViewById<TextView>(R.id.toggleChartButton).visibility = android.view.View.VISIBLE
        }

        val chronologicalReadings = readings.reversed()
        val entries = ArrayList<com.github.mikephil.charting.data.Entry>()

        var totalConsumption = 0.0
        var totalCost = 0.0
        var totalDayConsumption = 0.0
        var totalNightConsumption = 0.0

        for (i in 1 until chronologicalReadings.size) {
            val current = chronologicalReadings[i]
            val previous = chronologicalReadings[i - 1]

            val applicableTariff = currentTariffs.filter { it.dateFrom <= current.date }.maxByOrNull { it.dateFrom }

            var consumption = 0.0
            if (current.value != null && previous.value != null) {
                consumption = current.value - previous.value
                if (consumption >= 0) { // <-- Защита от минуса
                    totalConsumption += consumption
                    if (applicableTariff != null) totalCost += consumption * applicableTariff.rate
                }
            } else if (current.valueDay != null && current.valueNight != null && previous.valueDay != null && previous.valueNight != null) {
                val diffDay = current.valueDay - previous.valueDay
                val diffNight = current.valueNight - previous.valueNight

                if (diffDay >= 0 && diffNight >= 0) { // <-- Защита от минуса
                    consumption = diffDay + diffNight
                    totalConsumption += consumption
                    if (applicableTariff != null && applicableTariff.rateNight != null) {
                        totalCost += (diffDay * applicableTariff.rate) + (diffNight * applicableTariff.rateNight)
                    }
                }
            }

            if (consumption >= 0) {
                entries.add(com.github.mikephil.charting.data.Entry(i.toFloat(), consumption.toFloat()))
            }
        }

        val unit = when (meter.type) {
            MeterType.COLD_WATER, MeterType.HOT_WATER, MeterType.GAS -> "м³"
            MeterType.ELECTRICITY -> "кВт·ч"
        }

        totalsLayout.visibility = android.view.View.VISIBLE
        totalConsText.text = "Общий расход: %.2f %s".format(totalConsumption, unit)
        totalCostText.text = "Общая стоимость: %.2f руб.".format(totalCost)

        if (entries.isEmpty()) {
            chart.clear()
            chart.invalidate()
            return
        }

        val dataSet = com.github.mikephil.charting.data.LineDataSet(entries, "Расход")
        dataSet.color = android.graphics.Color.parseColor("#1976D2")
        dataSet.lineWidth = 3f
        dataSet.setCircleColor(android.graphics.Color.parseColor("#1976D2"))
        dataSet.circleRadius = 5f
        dataSet.setDrawCircleHole(true)
        dataSet.setDrawFilled(true)
        dataSet.fillColor = android.graphics.Color.parseColor("#E3F2FD")
        dataSet.fillAlpha = 255
        dataSet.mode = com.github.mikephil.charting.data.LineDataSet.Mode.CUBIC_BEZIER

        chart.data = com.github.mikephil.charting.data.LineData(dataSet)
        chart.animateY(1000)
        chart.invalidate()
    }

    private fun bindMeterInfo(meter: Meter) {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        findViewById<TextView>(R.id.meterNameText).text = meter.name
        findViewById<TextView>(R.id.meterTypeText).text = when (meter.type) {
            MeterType.COLD_WATER -> "Холодная вода"
            MeterType.HOT_WATER -> "Горячая вода"
            MeterType.ELECTRICITY -> if (meter.isTwoTariff) "Электро (день/ночь)" else "Электроэнергия"
            MeterType.GAS -> "Газ" // <-- Добавили
        }
        findViewById<TextView>(R.id.meterSerialText).text = "Заводской №: ${meter.serialNumber}"

        val verificationTextView = findViewById<TextView>(R.id.meterVerificationText)
        val currentTime = System.currentTimeMillis()
        val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
        val text = "Поверка: ${dateFormat.format(Date(meter.verificationDate))} — ${dateFormat.format(Date(meter.verificationEndDate))}"

        when {
            meter.verificationEndDate < currentTime -> {
                verificationTextView.text = "$text\n⚠️ ПОВЕРКА ПРОСРОЧЕНА!"
                verificationTextView.setTextColor(android.graphics.Color.RED)
            }
            meter.verificationEndDate - currentTime < thirtyDaysInMillis -> {
                verificationTextView.text = "$text\n⚠️ Скоро заканчивается!"
                verificationTextView.setTextColor(android.graphics.Color.parseColor("#FF9800"))
            }
            else -> {
                verificationTextView.text = text
                verificationTextView.setTextColor(android.graphics.Color.parseColor("#666666"))
            }
        }
    }

    private fun showTariffHistoryDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_tariff_history, null)
        val listView = view.findViewById<ListView>(R.id.tariffsListView)
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

        val dialog = AlertDialog.Builder(this)
            .setTitle("История тарифов")
            .setView(view)
            .setPositiveButton("Добавить") { _, _ -> showAddTariffDialog() }
            .setNegativeButton("Закрыть", null)
            .create()

        // Подписываемся на обновления тарифов
        lifecycleScope.launch {
            viewModel.tariffs.collect { list ->
                val displayList = list.map {
                    val nightStr = if (it.rateNight != null) ", ночь: ${it.rateNight}" else ""
                    "С ${dateFormat.format(Date(it.dateFrom))}: ${it.rate} руб.$nightStr"
                }
                val adapter = ArrayAdapter(this@MeterDetailActivity, android.R.layout.simple_list_item_1, displayList)
                listView.adapter = adapter

                listView.setOnItemClickListener { _, _, position, _ ->
                    val selected = list[position]
                    AlertDialog.Builder(this@MeterDetailActivity)
                        .setTitle("Удалить тариф?")
                        .setMessage(displayList[position])
                        .setPositiveButton("Удалить") { _, _ -> viewModel.deleteTariff(selected) }
                        .setNegativeButton("Отмена", null)
                        .show()
                }
            }
        }
        dialog.show()
    }

    private fun showAddTariffDialog() {
        val meter = currentMeter ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_tariff, null)
        val tariffInput = dialogView.findViewById<EditText>(R.id.tariffInput)
        val tariffNightInput = dialogView.findViewById<EditText>(R.id.tariffNightInput)

        // Нам нужна дата начала действия тарифа.
        // Для простоты переиспользуем dateInput из dialog_add_reading? Нет, давайте добавим EditText программно или создадим новый layout.
        // Создадим программно, чтобы не плодить файлы:
        val dateInput = EditText(this)
        dateInput.hint = "Дата начала действия (ДД.ММ.ГГГГ)"
        dateInput.isFocusable = false
        dateInput.setText(SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date()))

        val layout = dialogView as LinearLayout
        layout.addView(dateInput, 0) // Добавляем дату в самое начало формы

        dateInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(this, { _, year, month, day ->
                val cal = Calendar.getInstance(); cal.set(year, month, day, 0, 0, 0); cal.set(Calendar.MILLISECOND, 0)
                dateInput.setText(SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(cal.time))
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        if (meter.isTwoTariff) {
            tariffNightInput.visibility = View.VISIBLE
        } else {
            tariffNightInput.visibility = View.GONE
        }

        AlertDialog.Builder(this)
            .setTitle("Новый тариф")
            .setView(dialogView)
            .setPositiveButton("Сохранить") { _, _ ->
                val dateStr = dateInput.text.toString()
                val date = try { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(dateStr)?.time } catch (e: Exception) { null }
                val rate = tariffInput.text.toString().replace(',', '.').toDoubleOrNull()
                val rateNight = if (meter.isTwoTariff) tariffNightInput.text.toString().replace(',', '.').toDoubleOrNull() else null

                if (date != null && rate != null) {
                    viewModel.addTariff(date, rate, rateNight)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
    private fun showReadingActionsDialog(reading: Reading) {
        val options = arrayOf("Редактировать", "Удалить")
        AlertDialog.Builder(this).setTitle("Показание")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showReadingDialog(reading)
                    1 -> confirmDelete(reading)
                }
            }.show()
    }

    private fun confirmDelete(reading: Reading) {
        AlertDialog.Builder(this).setTitle("Удалить показание?").setMessage("Это действие нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ -> viewModel.deleteReading(reading) }
            .setNegativeButton("Отмена", null).show()
    }

    private fun showTariffDialog() {
        val meter = currentMeter ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_tariff, null)
        val tariffInput = dialogView.findViewById<EditText>(R.id.tariffInput)
        val tariffNightInput = dialogView.findViewById<EditText>(R.id.tariffNightInput)

        tariffInput.setText(meter.tariff?.toString() ?: "")
        if (meter.isTwoTariff) {
            tariffNightInput.visibility = View.VISIBLE
            tariffNightInput.setText(meter.tariffNight?.toString() ?: "")
        } else {
            tariffNightInput.visibility = View.GONE
        }

        AlertDialog.Builder(this).setTitle("Тариф").setView(dialogView)
            .setPositiveButton("Сохранить") { _, _ ->
                val tariff = tariffInput.text.toString().replace(',', '.').toDoubleOrNull()
                val tariffNight = if (meter.isTwoTariff) tariffNightInput.text.toString().replace(',', '.').toDoubleOrNull() else null
                viewModel.updateMeter(meter.copy(tariff = tariff, tariffNight = tariffNight))
            }.setNegativeButton("Отмена", null).show()
    }

    private fun showReadingDialog(existing: Reading?) {
        val meter = currentMeter ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_reading, null)
        val dateInput = dialogView.findViewById<EditText>(R.id.dateInput)
        val valueInput = dialogView.findViewById<EditText>(R.id.valueInput)
        val valueDayInput = dialogView.findViewById<EditText>(R.id.valueDayInput)
        val valueNightInput = dialogView.findViewById<EditText>(R.id.valueNightInput)
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

        if (meter.isTwoTariff) {
            valueInput.visibility = View.GONE
            valueDayInput.visibility = View.VISIBLE
            valueNightInput.visibility = View.VISIBLE
        } else {
            valueInput.visibility = View.VISIBLE
            valueDayInput.visibility = View.GONE
            valueNightInput.visibility = View.GONE
        }

        if (existing != null) {
            dateInput.setText(dateFormat.format(Date(existing.date)))
            if (meter.isTwoTariff) {
                valueDayInput.setText(existing.valueDay?.toString() ?: "")
                valueNightInput.setText(existing.valueNight?.toString() ?: "")
            } else {
                valueInput.setText(existing.value?.toString() ?: "")
            }
        } else {
            dateInput.setText(dateFormat.format(Date()))
        }

        dateInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            if (existing != null) calendar.timeInMillis = existing.date
            DatePickerDialog(this, { _, year, month, day ->
                val cal = Calendar.getInstance(); cal.set(year, month, day, 0, 0, 0); cal.set(Calendar.MILLISECOND, 0)
                dateInput.setText(dateFormat.format(cal.time))
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        AlertDialog.Builder(this).setTitle(if (existing == null) "Новое показание" else "Редактировать показание").setView(dialogView)
            .setPositiveButton("Сохранить") { _, _ ->
                val date = try { dateFormat.parse(dateInput.text.toString())?.time ?: System.currentTimeMillis() } catch (e: Exception) { System.currentTimeMillis() }
                if (meter.isTwoTariff) {
                    val day = valueDayInput.text.toString().replace(',', '.').toDoubleOrNull()
                    val night = valueNightInput.text.toString().replace(',', '.').toDoubleOrNull()
                    if (day != null && night != null) {
                        if (existing == null) viewModel.addReading(date, null, day, night)
                        else viewModel.updateReading(existing.copy(date = date, value = null, valueDay = day, valueNight = night))
                    }
                } else {
                    val value = valueInput.text.toString().replace(',', '.').toDoubleOrNull()
                    if (value != null) {
                        if (existing == null) viewModel.addReading(date, value, null, null)
                        else viewModel.updateReading(existing.copy(date = date, value = value, valueDay = null, valueNight = null))
                    }
                }
            }.setNegativeButton("Отмена", null).show()
    }


    private fun writeCsvToUri(uri: Uri) {
        val meter = currentMeter ?: return
        val readings = adapter.getItems()
        val tariffsList = viewModel.tariffs.value // <-- Берем актуальный список тарифов
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

        try {
            contentResolver.openOutputStream(uri)?.use { outputStream ->
                val writer = OutputStreamWriter(outputStream)
                writer.write("Дата;Показание;Показание день;Показание ночь;Расход;Стоимость\n")

                for (i in readings.indices) {
                    val r = readings[i]
                    val prev = readings.getOrNull(i + 1)
                    val dateStr = dateFormat.format(Date(r.date))

                    var consumption = ""
                    var cost = ""

                    // Ищем тариф, действовавший на дату этого показания
                    val applicableTariff = tariffsList.filter { it.dateFrom <= r.date }.maxByOrNull { it.dateFrom }

                    if (r.value != null && prev?.value != null) {
                        val diff = r.value - prev.value
                        if (diff >= 0) {
                            consumption = "%.2f".format(diff).replace(',', '.')
                            if (applicableTariff != null) {
                                cost = "%.2f".format(diff * applicableTariff.rate).replace(',', '.')
                            }
                        } else {
                            consumption = "Ошибка ввода"
                        }
                    } else if (r.valueDay != null && r.valueNight != null && prev?.valueDay != null && prev.valueNight != null) {
                        val diffDay = r.valueDay - prev.valueDay
                        val diffNight = r.valueNight - prev.valueNight

                        if (diffDay >= 0 && diffNight >= 0) {
                            consumption = "День: %.2f, Ночь: %.2f".format(diffDay, diffNight).replace(',', '.')
                            if (applicableTariff != null && applicableTariff.rateNight != null) {
                                val sum = diffDay * applicableTariff.rate + diffNight * applicableTariff.rateNight
                                cost = "%.2f".format(sum).replace(',', '.')
                            }
                        } else {
                            consumption = "Ошибка ввода"
                        }
                    }

                    writer.write("$dateStr;${r.value ?: ""};${r.valueDay ?: ""};${r.valueNight ?: ""};$consumption;$cost\n")
                }
                writer.flush()
            }
            android.widget.Toast.makeText(this, "Файл сохранён!", android.widget.Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Ошибка: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}