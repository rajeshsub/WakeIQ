# 11. The full build updates itself from GitHub

Date: 2026-12-31

## Status

Accepted.

## Context

WakeIQ is installed by hand from GitHub Releases, so a fix reaches nobody until they look for it.
invoiceGen already updates itself this way. An alarm clock has one more thing to respect: an install
ends the app, and must never do so near a ring.

## Decision

- The `full` build looks at the latest release once a day and when the app opens, downloads it on
  Wi-Fi and installs it. The `foss` build does not: it has no `INTERNET` permission, and a store
  updates it.
- Only GitHub's public API is asked, without anything about the phone or its user.
- A file is installed only if all of this holds: the release is not a draft or a prerelease, its size
  and SHA-256 are the ones GitHub lists, it is `com.wakeiq`, its version is the release's and newer
  than the installed one, and its signing certificate is the installed app's. Android checks the
  certificate again.
- It installs by itself only when nothing rings, is watched or is snoozed, the first sound is more
  than two hours away, and the app has been out of sight for 15 minutes. When the user presses
  "Install now", ten minutes before the first sound is enough, and any network will do. "Check now"
  only looks.
- A file that was refused is not downloaded again by itself.
- After an update Android tells the app, and all alarms are set again.
- The decisions are plain functions, `UpdateRules` and `Releases`, with a unit test each. The user
  can turn updates off in Settings.

## Consequences

- Whoever holds the signing key and the GitHub account can put code on every phone with the `full`
  build. Both were already trusted for the APK on the release page. The key is only in the
  repository's Actions secrets.
- Android 12 and newer install without a press, after the user allowed it once. Older versions, and
  some phones, ask each time. Then the list and a notification say so.
- Google Play does not allow an app to update itself, so only the `foss` build could go there.
- A release marked as a prerelease reaches nobody by itself, which is how to try one first.
