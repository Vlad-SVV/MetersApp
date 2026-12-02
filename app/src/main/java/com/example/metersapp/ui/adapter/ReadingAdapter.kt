package com.example.metersapp.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.metersapp.R
import com.example.metersapp.data.entity.MeterType
import com.example.metersapp.data.entity.Reading
import com.example.metersapp.data.entity.Tariff
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReadingAdapter(
    private val onClick: (Reading) -> Unit
) : RecyclerView.Adapter<ReadingAdapter.ReadingViewHolder>() {

    private var items: List<Reading> = emptyList()
    private var meterType: MeterType = MeterType.COLD_WATER
    private var isTwoTariff: Boolean = false
    private var tariffs: List<Tariff> = emptyList()
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    fun submitList(
        newItems: List<Reading>,
        type: MeterType,
        twoTariff: Boolean,
        tariffsList: List<Tariff>
    ) {
        items = newItems
        meterType = type
        isTwoTariff = twoTariff
        this.tariffs = tariffsList
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReadingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reading, parent, false)
        return ReadingViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReadingViewHolder, position: Int) {
        val item = items[position]
        val previous = items.getOrNull(position + 1)
        holder.bind(item, previous)
        holder.itemView.setOnClickListener { onClick(item) }

        // Зебра (адаптированная под темную тему)
        val typedValue = android.util.TypedValue()
        holder.itemView.context.theme.resolveAttribute(android.R.attr.windowBackground, typedValue, true)
        if (position % 2 == 0) {
            holder.itemView.setBackgroundColor(typedValue.data)
        } else {
            holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#15808080"))
        }
    }

    override fun getItemCount(): Int = items.size

    inner class ReadingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val dateText: TextView = itemView.findViewById(R.id.readingDate)
        private val valueText: TextView = itemView.findViewById(R.id.readingValue)
        private val consumptionText: TextView = itemView.findViewById(R.id.readingConsumption)

        fun bind(reading: Reading, previous: Reading?) {
            dateText.text = dateFormat.format(Date(reading.date))

            val unit = when (meterType) {
                MeterType.COLD_WATER, MeterType.HOT_WATER, MeterType.GAS -> "м³"
                MeterType.ELECTRICITY -> "кВт·ч"
            }

            val valueStr = when {
                reading.value != null -> "${reading.value}"
                reading.valueDay != null && reading.valueNight != null ->
                    "День: ${reading.valueDay}, Ночь: ${reading.valueNight}"
                else -> "—"
            }
            valueText.text = valueStr

            val applicableTariff = tariffs.filter { it.dateFrom <= reading.date }.maxByOrNull { it.dateFrom }

            val consumption = when {
                reading.value != null && previous?.value != null -> {
                    val diff = reading.value - previous.value
                    if (diff >= 0) "Расход: %.2f %s".format(diff, unit)
                    else "Ошибка ввода: меньше пред. (%s)".format(previous.value)
                }
                reading.valueDay != null && reading.valueNight != null &&
                        previous?.valueDay != null && previous.valueNight != null -> {
                    val diffDay = reading.valueDay - previous.valueDay
                    val diffNight = reading.valueNight - previous.valueNight
                    if (diffDay >= 0 && diffNight >= 0) "Расход: день %.2f %s, ночь %.2f %s".format(diffDay, unit, diffNight, unit)
                    else "Ошибка ввода: показания уменьшились"
                }
                else -> null
            }

            val cost = when {
                reading.value != null && previous?.value != null && applicableTariff != null -> {
                    val diff = reading.value - previous.value
                    if (diff >= 0) "Стоимость: %.2f руб.".format(diff * applicableTariff.rate)
                    else null
                }
                reading.valueDay != null && reading.valueNight != null &&
                        previous?.valueDay != null && previous.valueNight != null &&
                        applicableTariff != null && applicableTariff.rateNight != null -> {
                    val diffDay = reading.valueDay - previous.valueDay
                    val diffNight = reading.valueNight - previous.valueNight
                    if (diffDay >= 0 && diffNight >= 0) {
                        val sum = diffDay * applicableTariff.rate + diffNight * applicableTariff.rateNight
                        "Стоимость: %.2f руб.".format(sum)
                    } else null
                }
                else -> null
            }

            val fullText = buildString {
                if (consumption != null) append(consumption)
                if (cost != null) {
                    if (isNotEmpty()) append("\n")
                    append(cost)
                }
            }

            consumptionText.text = fullText
            consumptionText.visibility = if (fullText.isNotEmpty()) View.VISIBLE else View.GONE
        }
    }

    fun getItems(): List<Reading> = items
}