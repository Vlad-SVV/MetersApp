package com.example.metersapp.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tariffs",
    foreignKeys = [
        ForeignKey(
            entity = Meter::class,
            parentColumns = ["id"],
            childColumns = ["meterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meterId")]
)
data class Tariff(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** К какому счётчику относится тариф */
    val meterId: Long,

    /** С какой даты действует тариф (timestamp в миллисекундах) */
    val dateFrom: Long,

    /** Дневной тариф (или обычный для однотарифного) */
    val rate: Double,

    /** Ночной тариф (только для двухтарифного) */
    val rateNight: Double? = null
)