# WakeIQ

[![CI](https://github.com/rajeshsub/WakeIQ/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/rajeshsub/WakeIQ/actions/workflows/ci.yml)
[![Release](https://github.com/rajeshsub/WakeIQ/actions/workflows/release.yml/badge.svg)](https://github.com/rajeshsub/WakeIQ/actions/workflows/release.yml)
[![Dependency Scan](https://github.com/rajeshsub/WakeIQ/actions/workflows/dependency-scan.yml/badge.svg)](https://github.com/rajeshsub/WakeIQ/actions/workflows/dependency-scan.yml)

A free, open-source Android alarm app that wakes you gently, by working with your sleep cycle instead of against it.

![Feature graphic](play-store/feature-graphic.png)

---

## The problem with normal alarms

Every mainstream alarm app fires at a fixed time, at full volume, regardless of what your body is doing. If you happen to be in deep sleep (N3 slow-wave), you get yanked out of it. The result is sleep inertia: cognitive fog, slowed reaction time, and impaired decision-making that can persist for 30 minutes or more, and in some cases for up to four hours.

This is not a minor inconvenience. A University of Colorado Boulder study found that immediately after waking, cognitive performance can be worse than after 24 hours without sleep. The fix is not a louder alarm or more caffeine. It is waking at the right moment in your cycle.

---

## How WakeIQ works

WakeIQ starts the alarm 30 minutes before your set time, beginning at near-silence. Sound rises gradually over your configured ramp duration and reaches full volume by your hard deadline.

The mechanism is passive. Auditory arousal thresholds (the minimum sound intensity required to wake a sleeper) vary dramatically and predictably with sleep stage. In deep NREM (N3), the brain requires significantly louder stimulation to rouse than in light sleep (N1, N2) or REM. As WakeIQ's sound gradually increases:

- While you are in N3, the sound stays below your brain's arousal threshold. You are not disturbed and you do not wake.
- As you naturally cycle into a lighter stage, your threshold drops. The sound, now at a moderate level, is sufficient to rouse you gently.
- You surface gradually rather than being jolted. Your brain has time to transition.

If you stay in a light stage through the entire window, the sound reaches full volume at your deadline. No sleep stage detection required. This assumes WakeIQ actually has the permissions it needs to schedule and ring the alarm — see [Permissions](#permissions) below for what happens, and what WakeIQ tells you in-app, when one of those is missing.

**On sound choice:** A 2020 peer-reviewed study (McFarlane et al., *PLoS ONE*) found that melodic alarm sounds showed a statistically significant relationship to reductions in perceived sleep inertia, while harsh or unmelodic sounds increased it. WakeIQ's bundled sounds are chosen accordingly. Your own familiar, meaningful audio works particularly well.

**On ramp length:** The 5-minute default is a comfort setting. Shorter if you need a more assertive wake. Longer if 5 minutes feels abrupt. Treat it as personal preference, not a clinical parameter.

---

## Features

- Recurring alarms by day of week, or one-shot
- 30-minute smart window before your set time (configurable 0–30 min)
- Gradual sound ramp: configurable 1–15 min, defaults to 5 min
- Screen brightness ramps alongside sound
- Includes natural and melodic alarm sounds across nature, farm, and music categories, chosen for sleep-inertia-reducing properties. Custom audio from device storage also supported.
- Preview the sound options available for alarms
- Motion detection enhancement (Wear OS wrist or phone-on-mattress): optional early trigger if light sleep is confirmed before the ramp start
- Warm colour themes (Amber, Rose, Sage, Ocean, Violet)
- Blue light reduction tint from 6 pm to 6 am
- Snooze support
- Two sensible default alarms on first launch (Weekdays 6:00 am, Weekends 7:00 am), both off until enabled

---

## Screenshots

<table>
  <tr>
    <td><img src="play-store/screenshots/1.png" width="180"/></td>
    <td><img src="play-store/screenshots/2.png" width="180"/></td>
    <td><img src="play-store/screenshots/3.png" width="180"/></td>
    <td><img src="play-store/screenshots/4.png" width="180"/></td>
    <td><img src="play-store/screenshots/5.png" width="180"/></td>
  </tr>
</table>

---

## Free, open source and private forever.

WakeIQ costs nothing. It has no premium tier, recurring subscriptions or locked features. Everything is available for all users.

**No advertisements, ever.** The app is free and contains zero ads: no banners, interstitials or sponsored content.

Your data never leaves your device. No analytics, telemetry, crash reporting or remote servers. Nothing is transmitted anywhere. Your sleep patterns are yours.

---

## Permissions

| Permission | Why | If denied |
|---|---|---|
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Fire at precisely the time you set | **The alarm is never scheduled and will not ring at all** ([`AlarmScheduler.schedule()`](app/src/main/kotlin/com/wakeiq/data/alarm/AlarmScheduler.kt) refuses to schedule without it). Surfaced on the Permissions screen and as a persistent warning banner on the Home screen. |
| `RECEIVE_BOOT_COMPLETED` | Re-register alarms after restart | Alarms lost on reboot |
| `WAKE_LOCK` | Keep CPU alive with screen off | Alarm may not fire when idle |
| `FOREGROUND_SERVICE` | Run alarm service the OS won't kill | OS may silence the alarm |
| `POST_NOTIFICATIONS` | Show alarm notification | The alarm still rings and still shows full-screen (the foreground service and audio do not require this permission), but there is no visible notification and no snooze/dismiss controls in the notification shade. Surfaced on the Permissions screen and Home banner. |
| `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` | Load custom audio files | A custom sound whose file access has since been revoked (moved, deleted, permission revoked) automatically falls back to a bundled sound at alarm time rather than ringing silently. This is checked and surfaced in-app on the alarm edit screen (both when picking a new file and when reopening an alarm that already has one), not only discovered at 6 a.m. |
| `WRITE_SETTINGS` | Control screen brightness | Brightness ramp disabled |
| `HIGH_SAMPLING_RATE_SENSORS` | Wrist/mattress accelerometer for early-trigger detection | Optional detection less precise; ramp still works fully |
| `DISABLE_KEYGUARD` | Show alarm screen over lock screen | Alarm shows behind lock screen |
| `USE_FULL_SCREEN_INTENT` (API 34+) | Launch the alarm UI over the lock screen automatically | Falls back to a direct activity launch, which works within the background-activity-start exemption granted when the alarm fires (see [ARCHITECTURE.md](ARCHITECTURE.md)). Surfaced on the Permissions screen and Home banner. |

The Home screen shows a persistent warning banner whenever any of the permissions above that WakeIQ
depends on for exact scheduling, notification, or full-screen delivery is missing or has been
revoked, and the Permissions screen (`Settings > Permissions`) lists each one individually with
what it means for your alarms. These checks are re-evaluated every time the app returns to the
foreground, so a permission revoked after setup (e.g. via system Settings) is caught, not just
missed permissions at first launch.

---

## Building

Requires JDK 17, Android SDK (compile SDK 35, target SDK 35, min SDK 24 /
Android 7.0), and Python 3 with pip (used by the `pre-commit` git hooks below).

Background execution behaviour changes across that range: exact-alarm scheduling
requires the `SCHEDULE_EXACT_ALARM` permission gate on API 31+ (a user-revocable
`USE_EXACT_ALARM` grant on API 33+), and full-screen intent delivery requires
`USE_FULL_SCREEN_INTENT` on API 34+. See [ARCHITECTURE.md](ARCHITECTURE.md) for
details.

One-step setup after cloning, wires the git hooks described below and needs no
other manual steps:

```bash
./gradlew bootstrap        # Windows: gradlew.bat bootstrap
```

```bash
# Debug APK (full flavour)
./gradlew assembleFullDebug

# Release APKs (full + FOSS)
./gradlew assembleFullRelease assembleFossRelease

# Unit tests
./gradlew testFullDebugUnitTest

# Instrumented tests (requires connected device or emulator)
./gradlew connectedFullDebugAndroidTest

# Lint and style checks
./gradlew ktlintCheck detekt lintFullDebug
```

### Git hooks

One config, `.pre-commit-config.yaml`, drives both stages:

- **pre-commit** (fast, runs on every commit): ktlint, detekt, Android Lint,
  file hygiene (trailing whitespace, end-of-file, merge conflicts, large
  files, line endings), and a no-println check. No tests, to keep commits quick.
- **pre-push**: the full unit test suite (`testFullDebugUnitTest`).

CI runs the same pre-commit config, plus the full unit test suite, coverage
reporting, and instrumented (emulator) tests, so nothing skipped locally goes
unchecked before merge. Start it on the branch with
`gh workflow run ci.yml --ref <branch>`; it also runs once a week if `main`
changed since it last passed. On a branch, CI additionally fails if changed
lines fall under 80% coverage on the `logic` Kover variant (`diff-cover`). A
separate weekly run checks the locked versions for known vulnerabilities
(OSV-Scanner). Dependency versions are locked (`app/gradle.lockfile`); regenerate after any add/bump
with `./gradlew :app:dependencies --write-locks`.

### Verifying a release

Every tagged release publishes signed APKs to
[GitHub Releases](https://github.com/rajeshsub/WakeIQ/releases) alongside a
`.sha256` checksum file for each APK, generated in CI at build time. To verify
a downloaded APK:

```bash
sha256sum -c app-full-release.apk.sha256
```

Release tags from this point forward are signed (`git tag -s`); verify with
`git tag -v <tag>`. Tags `v0.1.0`-`v0.1.2` predate this practice and are
unsigned.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Dependency injection | Hilt |
| Database | Room |
| Audio | Media3 / ExoPlayer |
| Async | Coroutines + Flow |
| Build | Gradle 8 (Kotlin DSL) |

---

## Science references

- Williams H.L. et al. (1964). Responses to auditory stimulation, sleep loss and the EEG stages of sleep. *Electroencephalography and Clinical Neurophysiology*, 16, 269–279. [DOI: 10.1016/0013-4694(64)90109-9](https://doi.org/10.1016/0013-4694(64)90109-9)
- Rechtschaffen A., Hauri P., Zeitlin M. (1966). Auditory awakening thresholds in REM and NREM sleep stages. *Perceptual and Motor Skills*, 22(3), 927–942. [DOI: 10.2466/pms.1966.22.3.927](https://doi.org/10.2466/pms.1966.22.3.927)
- Ferrara M. et al. (2000). Auditory arousal thresholds after selective slow-wave sleep deprivation. *Clinical Neurophysiology*, 110(12), 2148–2152. [DOI: 10.1016/S1388-2457(99)00171-6](https://doi.org/10.1016/S1388-2457(99)00171-6)
- McFarlane S.J. et al. (2020). Alarm tones, music and their elements: Analysis of reported waking sounds to counteract sleep inertia. *PLoS ONE*, 15(1), e0215788. [DOI: 10.1371/journal.pone.0215788](https://doi.org/10.1371/journal.pone.0215788)
- McFarlane S.J. et al. (2020). Auditory countermeasures for sleep inertia: Exploring the effect of melody and rhythm in an ecological context. *Frontiers in Neuroscience*. [PMC7445849](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC7445849/)
- Hilditch C.J., McHill A.W. (2019). Sleep inertia: current insights. *Nature and Science of Sleep*, 11, 155–165. [DOI: 10.2147/NSS.S188911](https://doi.org/10.2147/NSS.S188911)
- Vallat R. et al. (2019). Hard to wake up? The cerebral correlates of sleep inertia assessed using combined behavioral, EEG and fMRI measures. *NeuroImage*, 184, 266–278. [DOI: 10.1016/j.neuroimage.2018.09.033](https://doi.org/10.1016/j.neuroimage.2018.09.033)

---

## License

[MIT](LICENSE)
