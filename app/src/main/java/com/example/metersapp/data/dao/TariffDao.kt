package com.example.metersapp.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.example.metersapp.data.entity.Tariff
import kotlinx.coroutines.flow.Flow

@Dao
interface TariffDao {

    /** Все тарифы для счётчика (сначала новые) */
    @Query("SELECT * FROM tariffs WHERE meterId = :meterId ORDER BY dateFrom DESC")
    fun getByMeter(meterId: Long): Flow<List<Tariff>>

    @Insert
    suspend fun insert(tariff: Tariff)

    @Delete
    suspend fun delete(tariff: Tariff)
}