package com.wakeiq.domain.repository

import com.wakeiq.domain.model.Alarm
import kotlinx.coroutines.flow.Flow

interface AlarmRepository {
    fun observeAll(): Flow<List<Alarm>>
    suspend fun getAll(): List<Alarm>
    suspend fun getById(id: Long): Alarm?

    /** Adds the alarm, or replaces the one with its id. Returns the id. */
    suspend fun save(alarm: Alarm): Long
    suspend fun delete(id: Long)
}
