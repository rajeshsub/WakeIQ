# How an alarm rings

This is the path from a saved alarm to a ringing phone. The reasons behind it are in
[docs/adr](docs/adr), above all [0009](docs/adr/0009-the-alarm-engine.md),
[0010](docs/adr/0010-alarms-before-the-first-unlock.md) and
[0011](docs/adr/0011-the-app-updates-itself.md).

## Parts

| Part | What it does |
|---|---|
| `domain/alarm` | All rules, in plain Kotlin |
| `AlarmBook` | Everything the user does to alarms: save, turn on and off, delete, bring back |
| `AlarmRinger` | Everything that happens when one comes due: watch, ring, snooze, stop |
| `AlarmArmer` | Sets the phone's triggers for an alarm |
| `RingTimes`, `ComingRing` | When an alarm rings next, for the triggers and for the screens |
| `AlarmSession` | What is watched or ringing now, and the lock every change runs under |
| `AlarmScheduler` | Hands triggers to Android's `AlarmManager` |
| `AlarmReceiver` | Gets a trigger back when its time has come and starts the service |
| `AlarmForegroundService` | Plays, watches and stops as `AlarmRinger.state` says |
| `AlarmActivity` | The ringing screen, over the lock |
| `SystemEventReceiver` | Sets all alarms again after a restart, an update or a change of clock |
| `AppUpdates` | Replaces the app with its next version (`full` build only) |

## Triggers

For a gentle alarm with smart wake, two triggers are set:

```
[watch from]            [quiet start]     [set time]
     |                        |               |
   WATCH ------------------ RING -------- full sound and light
   (movement can start the ring at any moment)
```

- `WATCH` fires at the set time minus the smart wake window. The service watches the accelerometer.
  Movement starts the ring early.
- `RING` fires at the set time minus the gentle start, whatever happened before. Sound and light are
  full at the set time.
- `SNOOZE` fires when a snooze is over, and starts gently again.

A nap has only `RING`, at its set time and at full sound.

Every trigger uses `AlarmManager.setAlarmClock()`. It rings on time while the phone sleeps, shows in
Android's status bar, and lets the app start its service and open the ringing screen from the
background. An intent carries the alarm's id, the kind of trigger and the set time it serves.

## When it comes due

```
AlarmManager
  -> AlarmReceiver
    -> AlarmForegroundService: notification at once, then
      -> AlarmRinger.onTrigger: does it still fit the alarm? mark it as rung, set the next day
        -> AlarmRinger.state
          -> the service plays, the activity shows
```

Android gives a service a few seconds to show a notification, so the first one goes up before the
database is read. If Android ends the app while it rings, it starts the service again with the same
trigger, and it rings on.

After full sound the service changes to another sound every two minutes. It never stops by itself.

## Storage

Room and DataStore live in device-protected storage, so an alarm rings after an overnight restart
that nobody unlocked. The database has a migration for every version, and `app/schemas` keeps its
shape. The `OldDataTest` on the emulator opens databases of older versions.

## What changes with Android's version

| Android | What it needs |
|---|---|
| 8 and newer | A notification channel; its own allowance for installing updates |
| 10 and newer | The service's type is `mediaPlayback`. `systemExempted` needs a permission WakeIQ cannot get and crashes the service. |
| 12 | The user can take exact alarms away. Then nothing can be set, and the list says so. |
| 12 and newer | An app can update itself without a press |
| 13 and newer | The user must allow notifications |
| 14 and newer | The user can take the full-screen notification away. The service opens the ringing screen itself as well. |
| 15 | No media service may start at a restart. `SystemEventReceiver` only sets alarms. |
