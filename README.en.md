# QCall

<div align="center">

**Open-source Android incoming call &amp; SMS simulator**

[简体中文](README.md) · English

[![Download on GitHub](https://img.shields.io/badge/GitHub-Download-brightgreen?style=for-the-badge)](https://github.com/TieProMax/QCall/releases/latest)
[![Download on Gitee](https://img.shields.io/badge/Gitee-Download-orange?style=for-the-badge)](https://gitee.com/TieProMax/qcall/releases)
[![GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue?style=for-the-badge)](LICENSE)

</div>

QCall lets you schedule simulated incoming calls, customize caller details and play prerecorded audio when you answer. It uses Android's Telecom Framework to display calls through the system Phone app rather than drawing a mock call screen. No real telephone call is placed.

Since v2.20 there are **two ways to present a call**. Pick one in the first-run guide, and change it later under Settings → Provider → Call screen:

- **In-app full screen** (default): QCall draws its own full-screen call screen (blurred wallpaper, dimmed, large white text) without registering a calling account, so it also works on devices that refuse to enable one. Sizes, font scale and dark mode adapt to the current phone. It works right after install; no calling account required.
- **System phone app**: registers a Telecom calling account, so answering, declining and the call log behave exactly like a real call. Switching to it registers the account and opens the system calling-accounts page, where QCall just needs to be enabled.

Since v3.0.1 there are **two builds**: the direct build (from GitHub / Gitee, with in-app updates) and the store build (for app marketplaces, with no network calls, declared as an offline app). Calls and SMS work identically in both; only the upgrade path differs — in-app for the direct build, through the store for the other.

v3.1.0 aligns the interface with the design source: the bottom navigation is now four labelled items (Calls / Alarms / SMS / Settings), the top-right gear on the dashboard is gone, the contact card is rearranged so long names show in full, and tapping the audio card opens the "audio after answer" picker directly. Since v3.1.2, a downloaded and signature-verified update opens the system installer automatically — no need to tap "install" in the app (the final confirmation in the system dialog is still required by Android security).

Since v2.11 it also includes a **virtual SMS** module: compose simulated messages with a chosen direction and timestamp, and write them into the system Messages database. Once QCall is set as the default SMS app, it also relays real incoming texts (notification plus normal delivery to the inbox).

## Features

- **Scheduled calls:** trigger immediately or schedule a call for a chosen time.
- **In-app full-screen call** (v2.20): no calling account needed. Blurred wallpaper background, follows system dark mode, font scale and screen ratio, so no per-brand code is required. Background and lock-screen delivery uses a full-screen notification.
- **Custom caller details:** choose a display name, number or private-number presentation; saved contacts can be removed from the quick list.
- **Audio playback:** play a selected audio file after answering.
- **Alarm mode:** use a simulated call as a reminder, with snooze.
- **Virtual SMS:** create simulated conversations with a selectable received/sent direction and a custom timestamp (that exact time is written to the system database); written messages stay unread; edit or delete single messages, or delete a whole conversation.
- **Contact picker:** pick a number from the system contacts; only the name and number are read, nothing is modified.
- **35 languages:** the interface follows the system language; all strings are translated.
- **Consistent visual language** (v2.24): the brand colour is fixed to mint and no longer sampled from the wallpaper (Android 12+ used to recolour the whole app per wallpaper, so the same build looked different on every phone). A very light four-corner glow sits behind the content so white cards lift off the surface; corner radii follow one concentric scale of 28 / 22 / 18 / 14; the primary action and the bottom navigation carry a same-colour shadow. Light and dark mode are still followed.
- **In-app updates** (v2.25): when a newer release is found the dialog downloads the APK itself, verifies package name and signing certificate, then hands it to the system installer. If the network stalls, one tap opens the Releases page instead, so you never have to hunt for the download in a browser.
- **New icon** (v2.25): a Q ring, tail and handset engraved into a mint glow. All three adaptive layers are present (background, foreground, monochrome), and the Android 13 themed icon falls back to a clean Q silhouette.
- **Three timing modes** (v2.26): the timing card is split into Now / In a bit / Set time. Now rings immediately with no duration to pick; In a bit is a single row of times from 10 seconds to 30 minutes that you drag sideways; Set time opens the custom panel.
- **Dual-platform releases with automatic source selection** (v2.27 / v3.0): source and releases are mirrored to [GitHub](https://github.com/TieProMax/QCall) and [Gitee](https://gitee.com/TieProMax/qcall) with identical version numbers and APKs. Update checks query both platforms in parallel and take whichever answers first, so a slow mirror never costs the user a timeout. Before downloading, QCall pulls a short sample (about 384KB) from each route, measures the real throughput and downloads from the faster one, falling back to the other route automatically if it drops mid-transfer. The dialog shows which route is in use.
- **Settings rebuilt** (v3.0): grouped as Calling / After answering / Messages / Language & appearance / About, one card per group with hairline dividers and the current value on the right (in-app full screen, silent, 45s, on...). One tap per row, no drill-down.
- **Manual light/dark choice** (v3.0): follow system, day or night, plus a moon button next to the title that flips instantly without a restart.
- **Centred primary action** (v3.0): the "Schedule call" label and the line under it (ring countdown or the scheduled time) are centred in the button, with the phone icon floating at the left.
- **Compact contact card + pin icon** (v3.0.1): the dashboard contact card shrank from 162dp to 76dp and the round avatar is gone, so the timing question and the primary button fit on the first screen. The ambiguous star became a pushpin — outline = not pinned, filled = pinned to the dashboard.
- **Two repository buttons** (v3.0.1): the repository row under Settings → About is now two equal-width buttons, GitHub and Gitee, instead of a row that only opened GitHub.
- **Two build flavours** (v3.0.1): the same source produces a `direct` build (in-app updates) and a `store` build (no networking), both signed with the same key.
- **Four-item navigation + direct audio entry** (v3.1.0, corrected in v3.1.1): the bottom navigation is now Calls / Alarms / SMS / Settings with the icon above the label; the top-right gear is removed so Settings has a single entry point. Tapping the audio card opens the "audio after answer" picker directly, without digging through Settings. v3.1.1 makes this a pop-up on the dashboard itself, so Settings is never opened at all.
- **Automatic install handoff** (v3.1.2): after an in-app update is downloaded and signature-verified, the system installer opens automatically. If "install unknown apps" permission is not yet granted, it first opens the permission page and resumes the install on return. Android's security model still requires you to confirm "Install" in the system dialog — fully silent installs are not possible.
- **Keypad IVR / automation API / accessibility service removed** (v3.2.0): the answer-audio picker now offers only Silent / Audio file; the external broadcast trigger and the accessibility quick-trigger service are gone, and related wording no longer appears in the UI. The former "Automation" sub-page is gone and its two cards moved into the main settings list. Users who had selected keypad IVR fall back automatically after upgrading.
- **Quick triggers removed entirely, leftover wording cleaned up** (v3.3.0): the "Quick Trigger Defaults" and "Saved Presets" cards are gone from Settings; the notification tiles (five TileServices), the home-screen shortcut activity, the preset data model and all related strings are removed too, so long-pressing the icon no longer shows empty entries. Remaining IVR wording in onboarding and silent-mode notes now reads "custom audio" across all 36 languages, and 77 dead strings were dropped.
- **One-off alarm date and trigger/audio fixes** (v3.4.0):
    - `AlarmModeItem` / `AlarmModeDraft` gain `oneShotDate` (ISO string, empty means unset) with matching serialisation in `AlarmModeRepository`; `AlarmModeScheduler.computeNextTriggerAtMillis` computes a single trigger from `ZonedDateTime.of(LocalDate, LocalTime)` when the field is set and returns 0 once it is past.
    - `AlarmModeScreen` adds a `DatePickerDialog` row to the schedule card and hides the weekday selector while a date is set; the list summary uses `alarm_one_shot_on`. Expired one-shot alarms are switched off in `syncAlarmModeState` so the list never shows "next ring: yesterday 08:00".
    - `persistAlarmModeItem` now computes the next trigger first to reject a past time, then cancels and schedules, restoring the previous schedule through `restorePreviousSchedule` if scheduling fails. Editing an alarm with `enabled = false` only writes data and registers nothing.
    - New `CallFailureNotifier` (channel `call_failed_v1`, id 8802): `FakeCallAlarmReceiver`, `AlarmModeAlarmReceiver` and `FakeCallSchedulerService` now act on the result of `CallTriggerRouter.trigger`, post a notification and record `call_failure_pending_at` in preferences, which `FakeCallViewModel` reads on start and shows as `status_last_call_failed` — the main flow does not request `POST_NOTIFICATIONS`, so a notification alone can silently fail.
    - The duplicate branch in `InAppCallService` returned before the one-off audio settings were consumed, so a second call's dedicated clip leaked into the next normal call; that branch now calls `RuntimeAudioOverride.discardPending()`.
    - `AnswerPlaybackResolver.resolve` played any non-empty URI regardless of mode; an explicit non-`AUDIO_FILE` mode now resolves to `Silent`, and only a blank mode infers from the URI. A clip is validated with `openAssetFileDescriptor` both on startup (IO thread) and when picked, falling back to `SILENT` plus `status_audio_missing` when the file is gone.
    - `InAppCallService.start` passed a fixed 0 (no limit) for `IncomingCallSource.ALARM`; it now reads `alarm_ring_timeout_seconds`, defaulting to 0. The system call-account path was already correct.
    - 36 language packs gain 12 new keys; the missing `contact_tag_pinned` / `contact_tag_recent` in 34 languages and the 25 keys missing from `values-hu-rHU` were filled in, so all packs now match at 375. Note that the apostrophe in the English `Call didn't appear` must be escaped as `\'`, otherwise aapt fails with `Can not extract resource`.

- **One-off alarm date** (v3.4.0): the schedule card gains a "Specific date" row that opens the system date picker, so an alarm can ring once on, say, 20 December at 08:00. Picking a date hides the weekday selector (the two are mutually exclusive) and the list shows "Only 2026-12-20". A date and time already in the past is rejected on save instead of storing an alarm that never rings; the alarm disables itself after firing, and a missed one (phone off) is settled the next time the app opens. Weekly repeat and countdown are unchanged.
- **Trigger failures are reported, five behavioural bugs fixed** (v3.4.0): a scheduled call that never appeared now posts a notification and is also surfaced on the dashboard the next time the app opens; a failed alarm edit no longer cancels the previous schedule; editing an alarm that is switched off no longer silently registers a system alarm; a second call blocked by an ongoing one no longer leaves its one-off audio behind to bleed into the next call; selecting "silent after answer" no longer plays a leftover clip; a clip whose file has been deleted now falls back to silent with a prompt to pick again; and in-app alarms honour the "alarm ring duration" setting again.
- **Full contact names** (v3.1.0): the remove and pin buttons moved to their own row at the top of the contact card, leaving the whole width below for the name across up to two lines — long names are no longer cut off with an ellipsis.

## Screenshots

Interface rendered from the design source (373x832); v3.1.0 uses four-item bottom navigation and a rearranged contact card so names show in full:

| Dashboard | Incoming call | Messages |
| --- | --- | --- |
| ![Dashboard](Screenshots/ui-home.png) | ![Incoming call](Screenshots/ui-incoming.png) | ![Messages](Screenshots/ui-sms.png) |

Older device screenshots and the demo video are in [Screenshots/](Screenshots/).

## Download and setup

1. Download the latest APK from [GitHub Releases](https://github.com/TieProMax/QCall/releases/latest) or [Gitee Releases](https://gitee.com/TieProMax/qcall/releases) (faster in mainland China). These are the direct builds with in-app updates; marketplace builds have no in-app updates and upgrade through the store instead. Both use the same signing key and can overwrite each other.
2. Install on Android 6.0 or newer.
3. Follow the in-app setup guide, grant the required permissions and enable the app's calling account in system settings.
4. Create a call preset and test it on your device.

Compatibility varies by device and Android version. Some devices may require additional setup described in the app.

**Virtual SMS:** writing simulated messages into the system Messages database requires QCall to be the default SMS app. Saving a message from the SMS tab opens the system confirmation dialog; one tap is enough. Alternatively choose QCall under Settings → Default apps → SMS. While QCall holds the role it relays real incoming texts (notification plus inbox delivery) — **switch the role back to your original Messages app before uninstalling, or texts will not arrive**. Known limits: MMS received during that period is only announced, its content is not saved; editing or deleting an existing system record only works while QCall still holds the role.

## QCall changes

- Full localization of all 434 strings, expanded to 35 interface languages.
- Fixes for short-delay calls (2–50 seconds) not ringing, using an in-app timer.
- Recovery of missed scheduled calls within five minutes when reopening the app, with a notification.
- Fixes for startup crashes caused by damaged IVR configurations.
- Private-number compatibility and TTS initialization stability fixes.
- QCall branding and update checks pointing to this repository.
- **Virtual SMS module** (v2.11): simulated conversations, custom timestamps, writing into the system Messages database as unread, per-message edit/delete and whole-conversation delete.
- **Default SMS app eligibility fixed** (v2.14): AOSP requires four components for the SMS role; the build was missing the `RESPOND_VIA_MESSAGE` service, so QCall never appeared under Default apps → SMS and the role request dialog was dismissed immediately. With it declared, one tap on the system dialog grants the role.
- **UI simplification** (v2.19): removed the status card that duplicated the time card, merged the countdown into the primary button, dropped the duplicated write-to-system switch, and collapsed the calling-service group in Settings (auto-expanded while the provider is disabled or permissions are missing).
- **In-app full-screen call** (v2.20): new `InAppCallService` and `InAppCallActivity` handle ringing, vibration, ring timeout, answer audio and a full-screen notification without a Telecom account. Every trigger now goes through `CallTriggerRouter`, which picks the path from the saved preference. The screen copies no vendor UI; it follows the rules they all share (blurred wallpaper, dimmed, white text, large round buttons) with proportional layout, safe-area insets, system font scale and dark mode.
- **Call screen buttons and lock-screen fixes** (v2.21): the three in-call buttons now share the row by weight and their diameter is capped by the available slot, so the hang-up button is larger instead of being squeezed into a sliver; answering always stops the ringtone and releases every ringtone instance, so a duplicate start can no longer restart ringing; the call screen no longer dismisses the keyguard on its own and only unlocks after the user answers.
- **Call mode on the setup screen** (v2.22): the first-run guide now asks for the call display mode. Choosing the in-app screen drops the calling-account requirement and hides the related ADB help; the primary action on the dashboard is no longer disabled when the account is off; battery-optimization and exact-alarm status are re-read every time the app returns to the foreground, so the warning disappears once the system setting is changed.
- **In-app screen by default** (v2.23): a fresh install now starts on the in-app full-screen call screen, so calls work before the calling account is enabled. Switching to the system phone app registers the account and jumps straight to the system calling-accounts page; scheduling no longer hard-requires an enabled account, which used to block alarms and timers while the in-app screen was selected.
- **Visual rework** (v2.24): wallpaper-based dynamic colour is off by default so the mint brand colour is identical on every device. New `appBackdrop` draws a very low-contrast four-corner glow; it is attached to the outermost box, so scrolling never repaints it. Corner radii were unified to 28 / 22 / 18 / 14 and the section-card title dropped from 30sp to 18sp. New `GlassCard` uses a 1dp highlight edge plus a soft same-colour shadow instead of a real blur (Compose needs API 31 for blur while this project supports API 23). The primary button and bottom navigation gained shadows, and the disabled primary button fades to 0.45 so it no longer looks tappable. Six Scaffold backgrounds were made transparent so the backdrop shows through. The dark in-call screen is intentionally unchanged.
- **Redesigned screens, new icon, in-app updates** (v2.25):
    - The caller card is now the hero card: mint gradient surface, 60dp avatar block, and a live preview of what the incoming-call screen will show, followed by a pill segmented control (manual number / pick contact) and filled text fields.
    - Time presets changed from a horizontally scrolling segmented row to a three-column grid of pills, so all six options are visible without swiping.
    - Fixed three leftovers from v2.24: the dashboard and Settings each painted an opaque `surfaceContainerLowest` layer that covered the whole `appBackdrop` glow; `GlassCard` was only used on some cards while the rest stayed flat white; and the dashboard `LazyColumn` added 120dp of bottom padding on top of the Scaffold inset that already accounted for the primary button, leaving a large empty band.
    - Card elevation raised from 2dp to 8dp and radii moved onto the 28 / 22 / 18 / 14 tokens.
    - New launcher icon: a Q ring, tail and handset engraved into a mint glow. Because the engravings sit inside the glow, painting them in the background colour reads as a cut-out without needing `evenOdd` or `clip-path`. All three adaptive layers are provided (dark background with residual glow / glow foreground / monochrome Q), and every legacy density PNG was redrawn, replacing the old iOS-blue icon.
    - In-app updates: `UpdateInstaller` downloads with progress, verifies package name and signing certificate, launches the system installer through FileProvider and routes to the "install unknown apps" permission page when needed. `UpdateDownloadDialog` drives download / install / retry as a state machine and always keeps an "Open download page" fallback; the startup banner opens the same dialog.
- **Timing interaction and trigger entry points** (v2.26):
    - The timing card was rebuilt around three modes (Now / In a bit / Set time). Previously "immediately" and "1 minute" sat in the same pill row, which read as "pick one or nothing happens". Now mode "Now" carries a single line of explanation and only "In a bit" shows the time row.
    - Presets are one horizontally scrolling row instead of wrapping onto two or three lines, extended to 10s / 30s / 1m / 2m / 5m / 10m / 15m / 30m.
    - The segmented control (manual number / pick contact, Now / In a bit / Set time) moved from a white pill to a solid brand-colour pill with a matching glow: the track is nearly white, so a white pill was only separated by a faint shadow and the selection was hard to see in light mode.
    - New `QuickTriggerCard` exposes the notification tile and the home-screen shortcut. The tile uses Android 13+ `requestAddTileService` for one-tap adding and only records success from the callback, so the status is never a fake "Added"; Android 12 and below has no public API, so it explains the manual path instead.
- **Dual-source updates and dual-platform release** (v2.27):
    - `UpdateChecker` now queries Gitee first and falls back to GitHub: an explicit "up to date" or "update available" from Gitee is used directly, while rate limiting, timeouts or network failures trigger the GitHub fallback. Both platforms publish the same version string, so the two sources never disagree;
    - Release parsing stays in one code path, filling Gitee's missing `html_url`/`size` with fallback values. `ReleaseInfo`/`UpdateCheckResult` are unchanged, and download, signature verification and install logic are untouched;
    - The release script injects the version automatically (`双平台发布/注入版本信息.ps1`): changing the version in the config aligns `versionName` and bumps `versionCode` only when the version actually changes, avoiding false update prompts;
    - Source and releases are mirrored to GitHub and Gitee via `双平台发布/一键发布.bat`; the token-bearing `配置.bat` is gitignored so it never leaks.

**Note on the in-app mode:** Android 14 and later block full-screen notifications for ordinary apps by default. After switching modes, Settings shows an "Allow full-screen notifications" entry; without it the call arrives as a heads-up banner instead of covering the lock screen. This mode also leaves no entry in the system call log.

## Responsible use

For lawful personal reminders, demonstrations, testing and entertainment only. Do not use simulated calls or messages for impersonation, fabricating someone else's communication records, fraud or harassment. Follow applicable laws.

## License and credits

QCall is a modified version of [DDOneApps/Phony](https://github.com/DDOneApps/Phony). Original copyright remains with the original authors. Thanks also to [NLL Apps](https://github.com/NLLAPPS) for implementation inspiration.

The project is licensed under GNU GPL v3.0; see [LICENSE](LICENSE). Original copyright notices and licensing are retained. The application ID remains `com.upnp.fakeCall` for compatibility with calling accounts, shortcuts and automation.

Report bugs or suggest features via [GitHub Issues](https://github.com/TieProMax/QCall/issues) or [Gitee Issues](https://gitee.com/TieProMax/qcall/issues). Both are monitored.
