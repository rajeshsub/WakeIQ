package com.wakeiq.data.alarm

import android.content.Context
import android.content.Intent
import com.wakeiq.core.InstrumentedOnly
import com.wakeiq.domain.alarm.AlarmTrigger
import com.wakeiq.domain.alarm.TriggerKind
import java.time.Instant

/** Carries an [AlarmTrigger] through Android's alarm clock and into the service. */
@InstrumentedOnly
object TriggerIntents {
    // The name from 0.1: after an update, setting an alarm again replaces the one the old app set.
    private const val ACTION_FIRE = "com.wakeiq.ACTION_FIRE_ALARM"
    private const val EXTRA_ALARM_ID = "extra_alarm_id"
    private const val EXTRA_KIND = "extra_kind"
    private const val EXTRA_FIRE_AT = "extra_fire_at"
    private const val EXTRA_TARGET = "extra_target"
    private const val MISSING = -1L

    // Alarm ids stay far below this, so each kind of trigger has numbers of its own.
    private const val KIND_SPACING = 100_000L

    fun requestCode(alarmId: Long, kind: TriggerKind): Int {
        val offset = when (kind) {
            TriggerKind.RING -> 0
            TriggerKind.WATCH -> 1
            TriggerKind.SNOOZE -> 2
        }
        return (alarmId + offset * KIND_SPACING).toInt()
    }

    fun receiverIntent(context: Context): Intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE)

    fun Intent.put(trigger: AlarmTrigger): Intent = putExtra(EXTRA_ALARM_ID, trigger.alarmId)
        .putExtra(EXTRA_KIND, trigger.kind.name)
        .putExtra(EXTRA_FIRE_AT, trigger.fireAt.toEpochMilli())
        .putExtra(EXTRA_TARGET, trigger.target.toEpochMilli())

    /** The trigger inside, or null when a version before 0.2 made the intent. */
    fun Intent.trigger(): AlarmTrigger? {
        val id = getLongExtra(EXTRA_ALARM_ID, MISSING)
        val target = getLongExtra(EXTRA_TARGET, MISSING)
        val kind = TriggerKind.entries.find { it.name == getStringExtra(EXTRA_KIND) }
        if (id == MISSING || target == MISSING || kind == null) return null
        val fireAt = Instant.ofEpochMilli(getLongExtra(EXTRA_FIRE_AT, target))
        return AlarmTrigger(id, kind, fireAt, Instant.ofEpochMilli(target))
    }
}
