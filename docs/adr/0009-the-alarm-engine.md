# 9. One set of rules decides what rings

Date: 2026-12-31

## Status

Accepted. Replaces the use cases, the planner and the reschedule worker described before in
[ARCHITECTURE.md](../../ARCHITECTURE.md).

## Context

The rules for ringing were spread over the service, three use cases, a planner and a worker, and
each looked at the time for itself. The gentle start rings before the set time, so "the next ring"
worked out at that moment was still the same morning. A repeating alarm stopped after its set time
was then never set again. A second alarm close to the first was dropped, an edited alarm kept the
triggers of its old version, and nothing set the alarms again after a change of time zone.

## Decision

- Plain Kotlin in `domain/alarm` holds all rules. `AlarmBook` is everything the user does to
  alarms, `AlarmRinger` everything that happens when one comes due, `AlarmArmer` sets triggers.
  Each change runs under the one lock in `AlarmSession`, and always to its end.
- Each alarm remembers the set time it last rang for. The next ring always comes strictly after it,
  whenever and however often it is worked out.
- The next day is set the moment an alarm starts to ring, not when it is stopped.
- One alarm rings at a time. Another one that comes due joins it: it counts as rung, and stopping or
  snoozing covers both.
- A trigger carries its set time. One that no longer fits its alarm, or is over ten minutes late,
  does nothing. A set time missed by less, during a restart, still rings.
- A ring that nobody stopped starts again, at full sound, when Android ends the app under it.
- A nap (a one-time alarm less than 90 minutes away) is decided when it is saved, and only for
  one-time alarms.
- Gentle start, smart wake, sensitivity and snooze belong to all alarms and are read when an alarm
  is set, so a change counts at once.
- If an alarm's row cannot be read, it still rings, with the standard sound.
- All alarms are set again when the app starts, at a restart, after an update, and when the clock,
  the time zone or the permission for exact alarms changes.

## Consequences

- `SimulatedPhone` runs whole nights in a unit test: triggers fire in order while the test moves the
  clock, restarts the app or flies to another time zone. The cases are in `AlarmTimelineTest`.
- The service, the receivers and the screens decide nothing. They play and show what
  `AlarmRinger.state` says.
- The settings for one alarm alone, which no screen offered, are gone from the database.
