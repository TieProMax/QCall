# QCall

<div align="center">

**Open-source Android incoming call simulator**

[简体中文](README.md) · English

[![Download APK](https://img.shields.io/badge/Download-APK-brightgreen?style=for-the-badge)](https://github.com/TieProMax/QCall/releases/latest)
[![GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue?style=for-the-badge)](LICENSE)

</div>

QCall lets you schedule simulated incoming calls, customize caller details and play prerecorded audio when you answer. It uses Android's Telecom Framework to display calls through the system Phone app rather than drawing a mock call screen. No real telephone call is placed.

## Features

- **Scheduled calls:** trigger immediately or schedule a call for a chosen time.
- **Custom caller details:** choose a display name, number or private-number presentation.
- **Audio playback:** play a selected audio file after answering.
- **Interactive voice menus (IVR):** assign audio to keypad digits, including nested menus and folder-based MP3 menus.
- **Simulated call recording:** record microphone audio during a simulation, subject to permission and consent.
- **Alarm mode:** use a simulated call as a reminder, with snooze.
- **Quick triggers:** launch saved presets via shortcuts, quick settings tiles or accessibility controls.
- **Automation:** supports Tasker, MacroDroid and ADB broadcast integration.
- **Chinese localization and stability improvements:** localized interface and fixes for scheduling and startup issues.

## Screenshots

[Browse existing project screenshots and demonstration video](Screenshots/). These reference images may show an earlier interface.

## Download and setup

1. Download the latest APK from [GitHub Releases](https://github.com/TieProMax/QCall/releases/latest).
2. Install on Android 6.0 or newer.
3. Follow the in-app setup guide, grant the required permissions and enable the app's calling account in system settings.
4. Create a call preset and test it on your device.

Compatibility varies by device and Android version. Some devices may require additional setup described in the app.

## Automation

The existing broadcast action is `com.upnp.fakeCall.TRIGGER`. Optional parameters are `caller_name` (String), `caller_number` (String), and `delay` (Int, seconds). The original application ID is retained for compatibility.

## QCall changes

- Full Chinese localization (419 strings).
- Fixes for short-delay calls (2–50 seconds) not ringing, using an in-app timer.
- Recovery of missed scheduled calls within five minutes when reopening the app, with a notification.
- Fixes for startup crashes caused by damaged IVR configurations.
- Private-number compatibility and TTS initialization stability fixes.
- QCall branding and update checks pointing to this repository.

## Responsible use

For lawful personal reminders, demonstrations, testing and entertainment only. Do not use simulated calls for impersonation, fraud or harassment. Obtain consent before recording others and follow applicable laws.

## License and credits

QCall is a modified version of [DDOneApps/Phony](https://github.com/DDOneApps/Phony). Original copyright remains with the original authors. Thanks also to [NLL Apps](https://github.com/NLLAPPS) for implementation inspiration.

The project is licensed under GNU GPL v3.0; see [LICENSE](LICENSE). Original copyright notices and licensing are retained. The application ID remains `com.upnp.fakeCall` for compatibility with calling accounts, shortcuts and automation.

Report bugs or suggest features via [GitHub Issues](https://github.com/TieProMax/QCall/issues).
