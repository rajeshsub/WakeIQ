# Privacy Policy for WakeIQ

**Effective date:** 18 June 2026
**Last updated:** 31 December 2026

This Privacy Policy describes how the WakeIQ Android application ("WakeIQ", "the app", "we", "us", or "our") handles information. It applies to the WakeIQ app as open-source software, from GitHub or from an app store.

## The short version

**WakeIQ does not collect, store off your device, transmit, sell, or share any personal information.** There are no user accounts, no analytics, no advertising, no tracking, and no servers of ours. Your alarms, settings and sounds never leave your device. The only thing the app uses the internet for is its own updates, and only in the build that updates itself (see [Updates](#updates)). We genuinely have no way to see your alarms, your settings, your sleep patterns, or anything else about you.

WakeIQ is also fully open source. You do not have to take our word for any of this; you can read the complete source code at **https://github.com/rajeshsub/WakeIQ**.

## Information we collect

**None.** WakeIQ does not collect any personal data or sensitive user data, including but not limited to:

- No name, email address, phone number, or contact details
- No account or login of any kind
- No location data
- No advertising identifiers or device identifiers
- No usage analytics, telemetry, or behavioural data
- No crash or diagnostic reports sent to us
- No sleep data, motion data, or alarm history transmitted anywhere

The app does not contain any advertising and does not display ads of any kind.

## Information stored on your device

To function as an alarm clock, WakeIQ stores the following **locally on your device only**, never transmitted to us or any third party:

- Your alarms (times, days, names, colours and sounds), and when each last rang
- Your settings (such as gentle start, snooze length and smart wake)
- A copy of any sound file you choose

This information is held in the app's private storage on your device, in the part that Android opens before the first unlock after a restart, so that your alarms can ring then. It is removed when you delete the app or clear the app's data through your device settings. We have no access to it at any time.

## Permissions and why they are used

WakeIQ requests certain Android permissions purely to operate as a reliable alarm clock. None of these permissions are used to collect or transmit data:

| Permission | Purpose | Data leaves device? |
|---|---|---|
| Exact alarm scheduling | Fire alarms at the precise time you set | No |
| Notifications | Show the alarm and its controls | No |
| Foreground service | Keep the alarm playing so the system does not kill it | No |
| Wake lock / full-screen intent | Wake the screen and show the alarm over the lock screen | No |
| Boot completed | Re-register your alarms after the device restarts | No |
| Vibrate | Vibrate during an alarm | No |
| Ignore battery optimisations | Ask the system not to delay alarms in order to save battery | No |
| Internet and network state (full build only) | Look for a new version and download it | Only the request to GitHub, see [Updates](#updates) |
| Install packages, update without user action (full build only) | Install the new version of WakeIQ | No |

Smart wake uses the phone's accelerometer, which needs no permission. Movement is looked at in the moment and never stored.

If you choose a custom sound file, WakeIQ keeps a copy of it inside the app, so it can still wake you if the original is moved or deleted. The copy is deleted when no alarm uses it any more. It is never uploaded or shared.

## Updates

The full build of WakeIQ, from GitHub Releases, updates itself. About once a day and when you open the app, it asks GitHub (api.github.com) which version is the newest, and downloads it from GitHub when there is one. GitHub sees your internet address, as any website does, and that WakeIQ is asking. Nothing about you, your alarms or your phone is sent. GitHub handles that request under [its own privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement). You can turn this off in Settings, under "Update by itself".

The FOSS build has no internet permission and does not update itself.

## Third parties

WakeIQ contains **no third-party advertising networks, no analytics SDKs, and no tracking SDKs**. We do not share data with third parties because we do not collect any.

If you install the app from an app store such as Google Play, the store may independently collect certain information (for example, aggregated, anonymised crash and performance diagnostics through Android and Google Play, or installation statistics) in accordance with its own privacy policy. This collection is performed by the store, is governed by its policies rather than ours, and is not something WakeIQ controls, initiates, or receives identifiable data from.

## Children's privacy

WakeIQ is a general-purpose alarm clock and is not directed at children under the age of 13 (or the equivalent minimum age in your jurisdiction). Because the app collects no personal information from anyone, it collects none from children.

## Data security

Because WakeIQ stores your data only on your device, your information is protected by your device's own security (such as your screen lock and the operating system's app sandboxing). There is no server, database, or account that could be breached on our side, because none exists.

## Your rights

Privacy regulations such as the EU/UK General Data Protection Regulation (GDPR), the California Consumer Privacy Act (CCPA), and the Australian Privacy Principles grant rights to access, correct, or delete personal data held about you. Because WakeIQ holds no personal data about you on any server, there is nothing for us to access, export, correct, or delete on your behalf. You remain in full control of the data stored locally on your device and can remove it at any time by clearing the app's data or uninstalling the app.

## Changes to this policy

We may update this Privacy Policy from time to time, for example to reflect changes to the app or to legal requirements. Any changes will be posted at this URL with an updated "Last updated" date. Because the app is open source, the full history of changes to this policy is also visible in the project's version-control history.

## Source code

**Source code:** https://github.com/rajeshsub/WakeIQ

---

*WakeIQ is free, open-source software provided "as is", without warranty of any kind, as described in its MIT License. This Privacy Policy describes data handling only and does not modify the terms of that license.*
