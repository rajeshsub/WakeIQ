package com.wakeiq.data.repository

import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.data.db.AlarmDao
import com.wakeiq.data.db.AlarmEntity
import com.wakeiq.data.db.toEntity
import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject

@InstrumentedOnly
class AlarmRepositoryImpl @Inject constructor(private val dao: AlarmDao) : AlarmRepository {

    override fun observeAll(): Flow<List<Alarm>> = dao.observeAll().map { it.readable() }

    override suspend fun getAll(): List<Alarm> = dao.getAll().readable()

    override suspend fun getById(id: Long): Alarm? = dao.getById(id)?.toDomain()

    override suspend fun save(alarm: Alarm): Long = dao.insert(alarm.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    // One damaged row must not silence all the other alarms.
    private fun List<AlarmEntity>.readable(): List<Alarm> = mapNotNull { row ->
        runCatching { row.toDomain() }.onFailure { Timber.e(it, "Alarm ${row.id} is damaged") }.getOrNull()
    }
}
