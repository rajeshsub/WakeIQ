package com.wakeiq.domain.alarm

import com.wakeiq.domain.model.Alarm
import com.wakeiq.domain.model.RingSettings
import com.wakeiq.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.yield
import java.io.IOException
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * A phone whose clock the test moves. Triggers fire when their time comes, in order, so a test reads
 * as a night: set the alarm, let the hours pass, look at what rings.
 */
class SimulatedPhone(start: String, zone: String = "Australia/Melbourne", settingsFrom: RingSettingsSource? = null) {
    var now: ZonedDateTime = ZonedDateTime.parse("$start[$zone]", ISO)
        private set
    val pending = mutableListOf<AlarmTrigger>()
    val settings = MutableStateFlow(RingSettings())
    val store = MemoryRepository()

    private val setter = object : TriggerSetter {
        override fun set(trigger: AlarmTrigger) {
            pending.removeAll { it.alarmId == trigger.alarmId && it.kind == trigger.kind }
            pending += trigger
        }

        override fun cancelAll(alarmId: Long) {
            pending.removeAll { it.alarmId == alarmId }
        }
    }
    private val source = settingsFrom ?: object : RingSettingsSource {
        override val ringSettings: Flow<RingSettings> get() = settings
    }
    val time = TimeSource { now }
    private val armer = AlarmArmer(store, setter, source, time)
    var session = AlarmSession()
        private set
    var book = AlarmBook(store, armer, session, time)
        private set
    var ringer = AlarmRinger(store, armer, setter, source, session, time)
        private set

    val ring: Ring? get() = ringer.state.value.ring

    /** The set time of what rings now, as a clock would show it. */
    val ringsFor: String? get() = ring?.target?.atZone(now.zone)?.toLocalTime()?.toString()

    suspend fun until(clock: String) {
        var end = now.with(LocalTime.parse(clock))
        if (end < now) end = end.plusDays(1)
        pass(Duration.between(now, end))
    }

    suspend fun pass(duration: Duration) {
        val end = now + duration
        while (true) {
            val due = pending.filter { it.fireAt <= end.toInstant() }.minByOrNull { it.fireAt } ?: break
            pending -= due
            if (due.fireAt > now.toInstant()) now = due.fireAt.atZone(now.zone)
            ringer.onTrigger(due)
        }
        now = end
    }

    /** Off: the triggers are lost, as they are on a real phone, and time goes on. */
    fun offFor(duration: Duration) {
        now += duration
        pending.clear()
        restartApp()
    }

    /** The app's process ends. What it knew is gone, what the phone and the database hold stays. */
    fun restartApp() {
        session = AlarmSession()
        book = AlarmBook(store, armer, session, time)
        ringer = AlarmRinger(store, armer, setter, source, session, time)
    }

    fun travelTo(zone: String) {
        now = now.withZoneSameInstant(ZoneId.of(zone))
    }

    fun setClock(to: String) {
        now = ZonedDateTime.parse("$to[${now.zone}]", ISO)
    }

    /** The coming ring triggers, as clock times. */
    fun ringTriggers(): List<String> = pending.filter { it.kind == TriggerKind.RING }.sortedBy { it.fireAt }
        .map { it.fireAt.atZone(now.zone).toLocalDateTime().toString() }

    private companion object {
        val ISO: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatterBuilder()
            .append(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .appendLiteral('[').appendZoneRegionId().appendLiteral(']').toFormatter()
    }
}

class MemoryRepository : AlarmRepository {
    private val rows = MutableStateFlow<Map<Long, Alarm>>(emptyMap())
    var isBroken = false

    /** Reads go on, but nothing can be stored. */
    var isFull = false

    override fun observeAll(): Flow<List<Alarm>> = rows.map { it.values.toList() }

    override suspend fun getAll(): List<Alarm> = read().values.toList()

    override suspend fun getById(id: Long): Alarm? = read()[id]

    override suspend fun save(alarm: Alarm): Long {
        if (isFull) throw IOException("no space left")
        // A real database takes a moment, in which other things happen.
        yield()
        val id = if (alarm.id != 0L) alarm.id else (read().keys.maxOrNull() ?: 0L) + 1
        rows.value = read() + (id to alarm.copy(id = id))
        return id
    }

    override suspend fun delete(id: Long) {
        rows.value = read() - id
    }

    private fun read(): Map<Long, Alarm> = if (isBroken) throw IOException("unreadable") else rows.value
}
