# QCall

<div align="center">

**Open-source Android incoming call &amp; SMS simulator**

[简体中文](README.md) · English

[![Download APK](https://img.shields.io/badge/Download-APK-brightgreen?style=for-the-badge)](https://github.com/TieProMax/QCall/releases/latest)
[![GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue?style=for-the-badge)](LICENSE)

</div>

QCall lets you schedule simulated incoming calls, customize caller details and play prerecorded audio when you answer. It uses Android's Telecom Framework to display calls through the system Phone app rather than drawing a mock call screen. No real telephone call is placed.

Since v2.11 it also includes a **virtual SMS** module: compose simulated messages with a chosen direction and timestamp, and write them into the system Messages database. Once QCall is set as the default SMS app, it also relays real incoming texts (notification plus normal delivery to the inbox).

## Features

- **Scheduled calls:** trigger immediately or schedule a call for a chosen time.
- **Custom caller details:** choose a display name, number or private-number presentation; saved contacts can be removed from the quick list.
- **Audio playback:** play a selected audio file after answering.
- **Interactive voice menus (IVR):** assign audio to keypad digits, including nested menus.
- **Alarm mode:** use a simulated call as a reminder, with snooze.
- **Quick triggers:** launch saved presets via shortcuts, quick settings tiles or accessibility controls.
- **Virtual SMS:** create simulated conversations with a selectable received/sent direction and a custom timestamp (that exact time is written to the system database); written messages stay unread; edit or delete single messages, or delete a whole conversation.
- **Contact picker:** pick a number from the system contacts; only the name and number are read, nothing is modified.
- **35 languages:** the interface follows the system language; all 409 strings are translated.
- **Automation:** supports Tasker, MacroDroid and ADB broadcast integration.

## Screenshots

[Browse existing project screenshots and demonstration video](Screenshots/). These reference images may show an earlier interface.

## Download and setup

1. Download the latest APK from [GitHub Releases](https://github.com/TieProMax/QCall/releases/latest).
2. Install on Android 6.0 or newer.
3. Follow the in-app setup guide, grant the required permissions and enable the app's calling account in system settings.
4. Create a call preset and test it on your device.

Compatibility varies by device and Android version. Some devices may require additional setup described in the app.

**Virtual SMS:** writing simulated messages into the system Messages database requires QCall to be the default SMS app. Saving a message from the SMS tab opens the system confirmation dialog; one tap is enough. Alternatively choose QCall under Settings → Default apps → SMS. While QCall holds the role it relays real incoming texts (notification plus inbox delivery) — **switch the role back to your original Messages app before uninstalling, or texts will not arrive**. Known limits: MMS received during that period is only announced, its content is not saved; editing or deleting an existing system record only works while QCall still holds the role.

## Automation

The existing broadcast action is `com.upnp.fakeCall.TRIGGER`. Optional parameters are `caller_name` (String), `caller_number` (String), and `delay` (Int, seconds). The original application ID is retained for compatibility.

## QCall changes

- Full localization of all 409 strings, expanded to 35 interface languages.
- Fixes for short-delay calls (2–50 seconds) not ringing, using an in-app timer.
- Recovery of missed scheduled calls within five minutes when reopening the app, with a notification.
- Fixes for startup crashes caused by damaged IVR configurations.
- Private-number compatibility and TTS initialization stability fixes.
- QCall branding and update checks pointing to this repository.
- **Virtual SMS module** (v2.11): simulated conversations, custom timestamps, writing into the system Messages database as unread, per-message edit/delete and whole-conversation delete.
- **Default SMS app eligibility fixed** (v2.14): AOSP requires four components for the SMS role; the build was missing the `RESPOND_VIA_MESSAGE` service, so QCall never appeared under Default apps → SMS and the role request dialog was dismissed immediately. With it declared, one tap on the system dialog grants the role.
- **UI simplification** (v2.19): removed the status card that duplicated the time card, merged the countdown into the primary button, dropped the duplicated write-to-system switch, and collapsed the calling-service group in Settings (auto-expanded while the provider is disabled or permissions are missing).

## Responsible use

For lawful personal reminders, demonstrations, testing and entertainment only. Do not use simulated calls or messages for impersonation, fabricating someone else's communication records, fraud or harassment. Follow applicable laws.

## License and credits

QCall is a modified version of [DDOneApps/Phony](https://github.com/DDOneApps/Phony). Original copyright remains with the original authors. Thanks also to [NLL Apps](https://github.com/NLLAPPS) for implementation inspiration.

The project is licensed under GNU GPL v3.0; see [LICENSE](LICENSE). Original copyright notices and licensing are retained. The application ID remains `com.upnp.fakeCall` for compatibility with calling accounts, shortcuts and automation.

Report bugs or suggest features via [GitHub Issues](https://github.com/TieProMax/QCall/issues).
