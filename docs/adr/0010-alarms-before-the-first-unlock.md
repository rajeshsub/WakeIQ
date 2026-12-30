# 10. Alarms ring before the first unlock

Date: 2026-12-31

## Status

Accepted.

## Context

After a restart Android keeps an app's normal storage closed until the phone is unlocked once. The
alarms were in that storage. If the phone restarted overnight for a system update, nothing rang.

## Decision

- Alarms, settings and the user's own sounds are kept in device-protected storage, which opens with
  the phone. `ProtectedStorage` moves them there once, at the first start after the update.
- The receivers, the service and the ringing screen are `directBootAware`. The list and the settings
  are not: they need an unlocked phone anyway.
- The user's own sound is copied into the app, because the original cannot be opened before the
  first unlock, and may be moved, deleted or still be in the cloud.

## Consequences

- This storage is encrypted with a key of the phone, not of the user's PIN. Whoever has the running,
  locked phone and a hole in Android could read alarm times and names. That is acceptable for an
  alarm clock and wrong for anything more private. See
  [DATA-CLASSIFICATION.md](../DATA-CLASSIFICATION.md).
- Until the phone was unlocked once after updating from 0.1, the old data cannot be moved. If it
  restarts before the app has run once, those alarms wait for the first unlock.
