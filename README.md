# QCall

<div align="center">

基于 [DDOneApps/Phony](https://github.com/DDOneApps/Phony) 二次开发的安卓模拟来电应用（中文汉化 + 稳定性修复版）。

A fork of [DDOneApps/Phony](https://github.com/DDOneApps/Phony) — Chinese-localized and stability-fixed.

[![License: GPL v3](https://img.shields.io/badge/license-GPL%20v3-red?style=for-the-badge)](LICENSE)

</div>

---

## 简介 / Overview

**中文**

QCall 是一款开源的安卓模拟来电应用。它直接接入安卓系统的通话框架（Telecom Framework），用真实的电话 App 弹出来电界面——不是简单画一个假界面。支持定时来电、自定义来电人、接通后播放音频、IVR 按键菜单、通话录音、快捷触发等。

QCall 是 [DDOneApps/Phony](https://github.com/DDOneApps/Phony) 的二次开发版本，主要做了：完整中文汉化（419 条文案）、修复短延迟来电不响的问题、修复若干稳定性隐患、App 更名为 QCall。

> **重要**：本项目仅用于个人娱乐、脱身、闹钟提醒等合法用途。请勿用于冒充真实号码、电信诈骗或骚扰他人，由此产生的一切后果由使用者自行承担。

**English**

QCall is an open-source Android app for simulating incoming calls. It integrates directly with the Android Telecom Framework, so the call comes through your real Phone app — it is not a mock UI. Features include scheduled calls, custom caller identity, audio on answer, IVR keypad menus, call recording, and quick triggers.

QCall is a fork of [DDOneApps/Phony](https://github.com/DDOneApps/Phony), with full Chinese localization (419 strings), a fix for short-delay calls not ringing, several stability fixes, and a rename to QCall.

> **Important**: This project is intended only for lawful personal use such as entertainment, getting out of a situation, or alarm reminders. Do not use it to impersonate real numbers, commit fraud, or harass others. You are solely responsible for any consequences.

## 功能 / Features

- **真实来电**：通过安卓 TelecomManager 注册通话账户，用系统原生拨号器显示来电。
- **定时来电**：立即触发，或设置精确时间自动来电。
- **自定义来电人**：设置来电显示的名称和号码，也支持"隐私号码/无来电显示"。
- **音频播放**：接通后播放你指定的音频文件。
- **IVR 按键菜单**：给数字键分配音频，做多层菜单；也支持把一堆 MP3 丢进文件夹自动生成菜单。
- **通话录音**：录制模拟通话中的麦克风音频。
- **闹钟模式**：把模拟来电当闹钟用，支持贪睡。
- **快捷触发**：保存预设，通过桌面图标、快捷磁贴、无障碍按钮一键触发。
- **自动化接口**：Tasker / MacroDroid / ADB 通过广播触发来电。

## 安装 / Installation

从 [Releases](https://github.com/TieProMax/QCall/releases) 下载最新的 `QCall-*.apk`，安装到安卓 6.0 及以上设备。

首次使用需要授予电话、联系人、麦克风、通知等权限，并在系统的「通话账户」里启用本应用。引导页会一步步提示。部分国产手机（一加、OPPO、realme、三星）可能需要用 ADB 命令启用，引导页里也有说明。

Download the latest `QCall-*.apk` from [Releases](https://github.com/TieProMax/QCall/releases) and install on Android 6.0+. Grant the requested permissions and enable the calling account in system settings on first launch.

## 自动化接口 / Automation API

广播 Action：`com.upnp.fakeCall.TRIGGER`（为兼容原项目保留，包名未改）

可选 extras：
- `caller_name` (String) — 来电人名称
- `caller_number` (String) — 来电号码
- `delay` (Int) — 延迟秒数

ADB 示例：

```bash
adb shell am broadcast -a com.upnp.fakeCall.TRIGGER -p com.upnp.fakeCall --es caller_name "Boss" --es caller_number "123456" --ei delay 30
```

## 二次开发说明 / Fork Notes

本项目基于 **DDOneApps/Phony**（原项目作者：DDOneApps）修改，主要改动：

1. 完整中文汉化（419 条文案），并按国人使用习惯润色；
2. 修复短时间（2–50 秒）延迟来电大部分时间不响的问题——改用 App 内计时器，不再依赖会被系统限频的精确闹钟；
3. 修复闹钟哑火后打开 App 静默丢来电的问题（5 分钟内自动补拨并提示）；
4. 修复损坏的 IVR 配置导致 App 启动闪退的问题；
5. 隐私号码来电的兼容性处理、TTS 初始化空安全等稳定性修复；
6. App 更名为 QCall，版本更新检查指向本仓库。

**包名保持 `com.upnp.fakeCall` 不变**——通话账户、ADB 命令和快捷方式都绑定在包名上，改动会导致这些功能失效。

Modified from **DDOneApps/Phony** (original author: DDOneApps). The application ID remains `com.upnp.fakeCall` for compatibility with calling-account registration, ADB commands, and shortcuts.

## 许可证 / License

本项目遵循 **GNU General Public License v3.0**，完整条款见 [LICENSE](LICENSE)。

原项目版权归 DDOneApps 所有。本 fork 保留原作者版权声明与许可证文件，并按要求注明修改。

This project is licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE). Original copyright belongs to DDOneApps; this fork preserves the original copyright notice and license file, with modifications documented as required.

## 致谢 / Acknowledgments

- 感谢 [DDOneApps](https://github.com/DDOneApps) 开源 Phony，本项目基于其代码二次开发。
- 感谢 [NLL Apps](https://github.com/NLLAPPS) 对项目实现思路的启发。

## 问题反馈 / Issues

遇到问题或有功能建议，请在 [GitHub Issues](https://github.com/TieProMax/QCall/issues) 提出。
