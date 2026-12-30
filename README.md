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

WakeIQ starts almost silent, a few minutes before your set time. Sound and light rise together and are full at the time you set.

- In deep sleep (N3) the brain needs a much louder sound to wake than in light sleep (N1, N2) or REM. A quiet start leaves you asleep there.
- In a lighter stage the same sound is enough, so you surface gently instead of being jolted.
- With **smart wake**, the phone also feels for movement in the last 30 minutes. Movement is a sign of light sleep, so the alarm starts then. If you lie still, it rings as set. Leave the phone on the mattress, near your pillow.

At full sound WakeIQ changes to another sound every two minutes, and it rings until you stop it.

**On sound choice:** A 2020 peer-reviewed study (McFarlane et al., *PLoS ONE*) found that melodic alarm sounds showed a statistically significant relationship to reductions in perceived sleep inertia, while harsh or unmelodic sounds increased it. WakeIQ's own sounds are chosen accordingly. Your own familiar audio works well too.

**On the gentle start:** The standard 5 minutes is for comfort. Choose less for a firmer wake, more if 5 minutes feels abrupt.

---

## Features

- Alarms for any days of the week, or once
- The list tells when the next alarm rings, and what on the phone would stop it
- Gentle start of 1 to 15 minutes, with a sunrise on the screen
- Smart wake, up to 30 minutes early
- Naps ring at full sound at once: an alarm that rings once and is less than 90 minutes away
- 16 sounds from nature, the farm and music, or a file of your own
- Snooze of 1 to 30 minutes, and "Ring again" for when you stopped it half asleep
- Undo after deleting an alarm
- Rings after a restart that nobody unlocked, and at the local time when you travel
- An amber tint in the app from 6 PM to 6 AM
- Light and dark, in your wallpaper's colors; two panes on a tablet
- Updates itself (full build)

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

## Free, open source and private

WakeIQ costs nothing. It has no premium tier, subscriptions or locked features, and no advertisements.

It has no analytics, crash reports, accounts or servers. Your alarms and settings stay on your phone. The full build uses the internet for one thing: about once a day it asks GitHub which version is the newest, and downloads it from there. It sends nothing about you, and you can turn it off in Settings. The FOSS build has no internet permission at all. See the [privacy policy](PRIVACY.md).

---

## Installing and updating

Download the APK from [GitHub Releases](https://github.com/rajeshsub/WakeIQ/releases/latest):

- `app-full-release.apk` updates itself from then on. By itself it downloads on Wi-Fi only and never installs within two hours of an alarm. Android asks once whether WakeIQ may install apps.
- `app-foss-release.apk` never uses the internet, so you update it yourself.

Version 0.1.5 and older cannot update themselves. Install 0.2.0 over them once; your alarms stay.

**If alarms do not ring on time:** some makers (Xiaomi, Huawei, Oppo, Vivo, Samsung and others) close apps overnight in their own way, whatever Android says. Allow WakeIQ to start by itself and to run in the background in your phone's battery settings. [dontkillmyapp.com](https://dontkillmyapp.com) shows where for each maker.

---

## Permissions

| Permission | Why | Without it |
|---|---|---|
| `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` (Android 12) | Ring to the minute | **Nothing rings.** Only Android 12 lets you take it away. |
| `POST_NOTIFICATIONS` | Show the alarm while it rings | It still sounds, but the ringing screen may not appear |
| `USE_FULL_SCREEN_INTENT` | Show the alarm over the lock screen | You unlock the phone to stop it |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Ask Android not to close WakeIQ overnight | Some phones may close it |
| `RECEIVE_BOOT_COMPLETED` | Set the alarms again after a restart | |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `VIBRATE` | Keep ringing until you stop it | |
| `INTERNET`, `ACCESS_NETWORK_STATE` (full build) | Look for a new version, on Wi-Fi | |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` (full build) | Install it | You update by hand |

The first four can be taken away. When one that an alarm needs is missing, the list says so and has a button for it, and Settings lists them all. The app looks again every time it comes to the front.

---

## Building

Requires JDK 17, Android SDK (compile SDK 35, target SDK 35, min SDK 24 /
Android 7.0), and Python 3 with pip (used by the `pre-commit` git hooks below).

How alarms work, and what each Android version needs, is in
[ARCHITECTURE.md](ARCHITECTURE.md).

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
(OSV-Scanner).

### Dependencies

Versions are locked in `app/gradle.lockfile`, and `gradle/verification-metadata.xml` holds the
SHA-256 of every file Gradle downloads, so a swapped one stops the build. After adding or raising a
dependency:

```bash
./gradlew :app:dependencies --write-locks
./gradlew --write-verification-metadata sha256 ktlintCheck detekt lintFullDebug testFullDebugUnitTest \
  koverXmlReportLogic assembleFullDebugAndroidTest assembleFullRelease assembleFossRelease
```

### Making a release

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`, add
   `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, and merge.
2. Run the Release workflow on `main` with the version, such as `0.2.0`. It checks everything again,
   signs both APKs, creates the tag and publishes. Phones with the full build get it within a day.
   Tick "test" to publish it as a prerelease, which phones leave alone.

### Verifying a release

Each release has a `.sha256` file for each APK:

```bash
sha256sum -c app-full-release.apk.sha256
```

From 0.2.0 on, GitHub also keeps a signed record of which commit and workflow built it:

```bash
gh attestation verify app-full-release.apk --repo rajeshsub/WakeIQ
```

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
