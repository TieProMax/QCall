# QCall

<div align="center">

**开源安卓模拟来电 · 虚拟短信工具**

简体中文 · [English](README.en.md)

[![GitHub 下载](https://img.shields.io/badge/GitHub-下载-brightgreen?style=for-the-badge)](https://github.com/TieProMax/QCall/releases/latest)
[![Gitee 下载](https://img.shields.io/badge/Gitee-下载-orange?style=for-the-badge)](https://gitee.com/TieProMax/qcall/releases)
[![GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue?style=for-the-badge)](LICENSE)

</div>

---

## 简介

QCall 是一款开源的安卓模拟来电应用。它直接接入安卓系统的通话框架（Telecom Framework），通过系统电话应用显示模拟来电界面，不会实际拨打电话。支持定时来电、自定义来电人、接通后播放音频、虚拟短信等。

从 v2.20 起提供**两种来电显示方式**，首次设置的引导页里就能选，之后也可以随时在「设置 → 通话服务 → 来电显示方式」里改：

- **应用内全屏界面**（默认）：QCall 自己画一个全屏来电界面（壁纸模糊 + 压暗 + 白色大字），不注册通话账户，所以系统不让启用通话账户的机器也能用。界面的尺寸、字号、深浅色都按当前手机自适应。装上就能用，不需要先去系统里启用通话账户。
- **系统通话界面**：接入 Telecom 通话账户，接听、拒接、通话记录都和真来电一致。切到这个方式时会自动注册账户并跳到系统的通话账户页，在那里把 QCall 打开即可。

从 v2.11 起加入**虚拟短信**功能：可以在 App 内自建模拟短信会话，自定义收/发方向、自定义时间，并写入系统「信息」数据库，让系统短信应用里出现一条对应记录。设为默认短信应用后，QCall 也能接管收到的真实短信（转发通知并正常入库）。

QCall 是 [DDOneApps/Phony](https://github.com/DDOneApps/Phony) 的二次开发版本，主要做了：完整中文化、修复短延迟来电不响的问题、修复若干稳定性隐患、新增虚拟短信模块、界面支持 35 种语言、App 更名为 QCall。

从 v3.0.1 起提供两个安装包：**直发版**（从 GitHub / Gitee 下载，保留应用内自助更新）和**商店版**（上架华为等应用市场，去掉联网更新与外链，按「单机应用」申报）。两边的来电、短信功能完全一样，区别只在升级方式：直发版在 App 里更新，商店版走应用市场。

v3.1.0 把界面统一到设计稿：底部导航改为四项带文字（来电 / 闹钟 / 短信 / 设置），主页去掉右上角齿轮，联系人卡重排让长名字完整显示，主页音频卡点击直接弹出「接通后音频」选择框。v3.1.2 起，应用内更新下载校验通过后直接弹出系统安装界面，不用再手动点「安装」（系统安全要求，最后一步仍需在系统界面确认）。

> **重要**：本项目仅用于个人娱乐、脱身、闹钟提醒、功能演示等合法用途。请勿用于冒充真实号码、伪造他人通信记录、电信诈骗或骚扰他人，由此产生的一切后果由使用者自行承担。

## 功能特点

- **两种来电显示方式**：应用内全屏界面（默认，不注册通话账户，装上即用）或系统通话界面（接入 Telecom 通话账户，接听、拒接、通话记录和真来电一致）。
- **四种来电时机**：立刻响铃、等一会（10 秒到 30 分钟）、指定具体时刻、按每周某几天重复。
- **闹钟模式**：可当闹钟用，支持贪睡、响铃时长，也能指定某一天只响一次。
- **自定义来电人**：自填姓名号码、从系统通讯录选人，或显示为隐私号码（无来电显示）。
- **接通后音频**：接听后播放自己准备的录音，也可以选静音。
- **虚拟短信**：自建收/发方向的模拟短信，自定义时间并写入系统「信息」，默认未读；设为默认短信应用后还能接管收到的真实短信。
- **35 种语言界面**，跟随系统语言切换；深浅色可跟随系统或手动指定。
- **应用内更新**（直发版）：下载后自动校验包名与签名，通过即拉起系统安装器；两个下载源并行测速，自动走快的那条线路。
- **开源免费**：GPL v3，无广告、无内购、无账号，源码在 GitHub 与 Gitee 同步。

## 版本更新

最新版本在最前。

- **v3.4.0**：闹钟可按指定日期只响一次；定时来电没能弹出时会补提示；修掉改闹钟失败连带取消旧闹钟、两通来电撞车后串音、静音档仍播旧录音等 5 处缺陷。
- **v3.3.0**：设置页删掉「快捷触发默认值」与「已保存的预设」，通知栏磁贴和桌面快捷方式一并移除；清理全部 IVR 字样。
- **v3.2.0**：移除按键 IVR、自动化 API、无障碍服务，接通后音频只留「静音 / 音频文件」两档。
- **v3.1.2**：更新下载校验通过后自动弹安装器，不用再手动点「安装」。
- **v3.1.1**：主页音频入口改为就地弹窗，不再跳设置页。
- **v3.1.0**：底部导航改四项（来电 / 闹钟 / 短信 / 设置），联系人名字完整显示。
- **v3.0.1**：首页联系人卡压缩、置顶改图钉；关于页加 GitHub / Gitee 双按钮；拆分直发版与商店版。
- **v3.0**：设置页按五组重排，深浅色可手动指定，主按钮文案居中。

更早的 v2.x 变更（界面重做、应用内全屏来电、虚拟短信、双平台发布等）见下方「二次开发说明」。

## 界面参考

下面三张是渲染界面（尺寸 373×832）；v3.1.0 的界面为四项底部导航、联系人卡重排让名字完整显示：

| 主页 | 来电 | 信息 |
| --- | --- | --- |
| ![主页](Screenshots/ui-home.png) | ![来电](Screenshots/ui-incoming.png) | ![信息](Screenshots/ui-sms.png) |

早期版本的真机截图与演示视频在 [Screenshots/](Screenshots/)。

## 安装

从 [GitHub Releases](https://github.com/TieProMax/QCall/releases) 或 [Gitee Releases](https://gitee.com/TieProMax/qcall/releases) 下载最新的 `QCall-*.apk`，安装到安卓 6.0 及以上设备。国内用户建议走 Gitee，下载更快。这里下载的是**直发版**（带应用内更新）；应用市场里装到的是**商店版**（不带应用内更新，升级走市场）。两个版本签名相同，可以直接互相覆盖。

首次使用需要授予电话、联系人、麦克风、通知等权限，并在系统的「通话账户」里启用本应用。引导页会一步步提示。部分国产手机（一加、OPPO、realme、三星）可能需要用 ADB 命令启用，引导页里也有说明。

**关于「应用内全屏界面」**：安卓 14 起，系统默认不允许普通应用弹全屏通知。选用这个模式后，设置页会出现「允许全屏通知」的入口，点进去打开开关即可；不打开的话，来电只会显示成横幅通知，锁屏上不会自动铺满屏幕。另外这个模式不注册通话账户，所以系统通话记录里不会留下这通电话。

**关于虚拟短信**：要让模拟短信真正写进系统「信息」，需要把 QCall 设为默认短信应用。在 App 的短信页点右下角「+」保存时会弹出系统的确认框，点一次即可；也可以在系统的「默认应用 → 短信」里选择 QCall。设好之后，QCall 会接管收到的真实短信（转发通知并正常入库）；**不用了请先在系统里改回「信息」再卸载，否则短信会收不到**。

已知限制：接管期间收到的彩信只能提示、内容无法保存；修改或删除系统「信息」里已知的记录，仅在 QCall 当前仍是默认短信应用时生效。

## 二次开发说明

本项目基于 **DDOneApps/Phony**（原项目作者：DDOneApps）修改，主要改动：

1. 完整中文化（434 条文案），并按国人使用习惯润色；界面扩展到 35 种语言；
2. 修复短时间（2–50 秒）延迟来电大部分时间不响的问题——改用 App 内计时器，不再依赖会被系统限频的精确闹钟；
3. 修复闹钟哑火后打开 App 静默丢来电的问题（5 分钟内自动补拨并提示）；
4. 修复损坏的 IVR 配置导致 App 启动闪退的问题；
5. 隐私号码来电的兼容性处理、TTS 初始化空安全等稳定性修复；
6. App 更名为 QCall，版本更新检查指向本仓库；
7. **新增虚拟短信模块**（v2.11）：自建模拟短信、自定义时间、写入系统「信息」、默认未读、单条改/删、会话整体删除；
8. **修正默认短信应用资格**（v2.14）：AOSP 的角色配置要求短信应用具备四个必需组件，原实现缺少「拒接来电回短信」服务（`RESPOND_VIA_MESSAGE`），导致本应用既不进入「默认应用 → 短信」候选列表、请求确认框也会被系统立即关闭。补齐后点一次系统确认框即可设为默认短信应用；
9. **界面精简**（v2.19）：去掉与时间卡片重复的状态卡片、合并底部倒计时、移除短信页重复开关，设置页「通话服务」收进可折叠分组（服务未启用或权限不全时自动展开）；
10. **新增应用内全屏来电**（v2.20）：新增 `InAppCallService` + `InAppCallActivity`，不注册 Telecom 通话账户，自己处理响铃、震动、超时、接听后的语音与全屏通知；所有来电触发点收敛到 `CallTriggerRouter`，按设置里的「来电显示方式」分流。界面不照搬任何厂商，而是遵循各家共同规律（壁纸模糊 + 压暗 + 白字 + 大圆按钮），配合比例布局、安全区、系统字号与深浅色自适应。
11. **来电界面按钮与锁屏修复**（v2.21）：通话中的三颗按钮改为按槽位平分宽度、直径随槽位压缩，挂断按钮加大且不再被挤成一条竖线；接听动作无条件先停铃并释放所有响铃实例，重复投递来电不再重启铃声；来电界面不再自动解锁，改为按下接听后解锁。
12. **引导页支持选择来电方式**（v2.22）：首次设置的引导页新增「来电显示方式」，选应用内界面就不再要求启用通话账户，相关的 ADB 帮助也会收起；主界面不再因为账户未启用而禁用「立即来电」；电池优化与精确闹钟的状态改为每次回到前台重新读取，设置完不会还挂着警告。
13. **默认改用应用内界面**（v2.23）：新安装默认走应用内全屏界面，装完就能触发，不必先过系统通话账户这一关；主动切到「系统通话界面」时会先注册账户并直接跳到系统的通话账户页让用户启用，同时修掉了调度入口硬性要求账户导致应用内模式新建闹钟、定时被拦下的问题。
14. **界面视觉重构**（v2.24）：关掉 Android 12+ 的壁纸取色（`dynamicColor` 默认改为 false），主色固定薄荷绿，同一版 App 在所有手机上观感一致；新增 `appBackdrop` 柔光底场，四角极低对比的彩色光晕让白色卡片浮起来，底场挂在最外层、不参与滚动帧所以不影响性能；圆角统一为 28 / 22 / 18 / 14 同心体系，分组卡标题从 30sp 收到 18sp；新增 `GlassCard` 用 1dp 亮棱加同色轻影模拟玻璃厚度（Compose 的模糊要 API 31+，本项目最低支持 API 23，所以不用真实模糊）；主按钮和底部导航补同色投影，主按钮禁用态透明度压到 0.45 以免看起来还能点；六处 Scaffold 底色改透明让底场透出。来电全屏界面保持深色不做改动。
15. **界面按新方案重做 + 新图标 + 应用内更新**（v2.25）：
    - 主页来电人卡改成主视觉卡：薄荷渐变底、60dp 头像块，卡顶直接预览「这通电话打进来会显示成什么」，下面接药丸式分段器（手动号码 / 选联系人），输入框改成填充式；
    - 时间预设从横向滚动的分段按钮改成三列胶囊网格，六个选项一屏排完，不再需要横滑才发现后面还有；
    - 修掉 v2.24 遗留的三处问题：主页与设置页各自铺了一层不透明的 `surfaceContainerLowest`，把 `appBackdrop` 的柔光整块盖住；`GlassCard` 只用在部分卡片上，其余卡片仍是平的白面；主页 `LazyColumn` 的底部内边距在 Scaffold 已含主按钮高度的情况下又加了 120dp，留出一大片空白；
    - `CardDefaults` 卡片阴影从 2dp 提到 8dp，圆角统一走 28 / 22 / 18 / 14 令牌；
    - 新应用图标：薄荷光斑内暗刻 Q 环、尾巴与听筒，暗刻落在光斑内部所以填背景色即等于镂空，不需要 evenOdd 或 clip-path；自适应图标三层（背景墨色 + 残光 / 前景光斑 / 单色 Q 环），旧版各密度 PNG 一并重绘，替换掉原来的 iOS 蓝图标；
    - 应用内更新：`UpdateInstaller` 负责下载（带进度）、校验包名与签名、经 FileProvider 拉起系统安装器、跳转「安装未知应用」授权页；`UpdateDownloadDialog` 把下载 / 安装 / 重试做成状态机，并始终保留「前往官网下载」备选通道，启动横幅也接同一个弹窗。
16. **时间交互与触达入口**（v2.26）：
    - 时间卡重做：语义拆成三档（现在 / 等一会 / 指定时间）。原先「立刻」与「1 分钟」并排在同一排胶囊里，最容易误读成「还得选一个才生效」；现在「现在」档只留一句说明，「等一会」才是一排时间。
    - 时间预设改单排横向滚动（`horizontalScroll`），不再折成两三行；选项扩到 10 秒 / 30 秒 / 1 分钟 / 2 分钟 / 5 分钟 / 10 分钟 / 15 分钟 / 30 分钟。
    - 分段器（手动号码 / 选联系人、现在 / 等一会 / 指定时间）的选中态从白色药丸改成实色主色 + 同色柔光：底槽本身接近白色，白药丸只靠一圈淡影区分，浅色模式下几乎看不出选中。
    - 新增 `QuickTriggerCard`：通知栏磁贴与桌面快捷方式两个入口。磁贴用 Android 13+ 的 `requestAddTileService` 一键请求添加，回调只在成功时记本地，状态不做假的「已添加」；Android 12 及以下没有公开接口，改为提示手动路径。
17. **双源更新 + 双平台发布**（v2.27）：
    - `UpdateChecker` 改为 Gitee 优先、GitHub 兜底：Gitee 明确返回「已是最新」或「有新版」就直接采用，限流/超时/网络失败才回退 GitHub，两者版本号字符串一致，结果不会互相矛盾；
    - Release 解析逻辑共用一份，仅用兜底值补 Gitee 缺失的 `html_url`/`size` 字段，`ReleaseInfo`/`UpdateCheckResult` 数据结构不变，下载、验签、安装逻辑一行未动；
    - 源码与 Release 同步发到 GitHub 与 Gitee，两边版本号与安装包完全一致；检查更新改为两平台并行请求、下载前各取约 384KB 实测速度走快的那条；
    - 发版用的脚本（含私人令牌配置）只放本机，整个 `双平台发布/` 目录已加入 `.gitignore`，仓库与远端都不含这些文件。

18. **界面微调 + 双渠道打包**（v3.0.1）：
    - 首页联系人卡从 162dp 压到 76dp，删掉 58dp 圆形头像与首字母函数，文字改左对齐并给右上角按钮留出安全距离；
    - 置顶图标从五角星换成图钉（`Icons.Filled.PushPin` / `Icons.Outlined.PushPin`），功能仍是「钉在首页 + 有置顶时近期联系人只留一个」；
    - 设置页仓库行拆成 GitHub / Gitee 两个 `FilledTonalButton`，品牌名硬编码不占翻译词条；
    - 新增 `direct` / `store` 两个 productFlavor：直发版保留更新检查，商店版去掉联网更新并加首启隐私确认，两者共用 `com.upnp.fakeCall` 包名与签名。

19. **界面重做 + 音频入口直达**（v3.1.0）：
    - `HomeModeNavigationBar` 从三项横排改为四项竖排（图标在上、文字在下），新增「设置」档，选中条按四等分位移；设置文字复用已有的 `settings_title`，不为第四项新增翻译；
    - 主页顶部齿轮去掉，设置统一从底部导航进入；导航栏高度 46dp→56dp，同步调整 `homeModeBarInset()` 与主页底部留白，避免遮住主按钮；
    - 联系人卡 `ContactChip` 外层由 Box 叠加改为 Column 上下排布：关闭/置顶按钮独占顶部一行右对齐，名字 `fillMaxWidth` + 最多两行，解决窄屏下长名字被省略号截断；新增 `contact_tag_pinned`/`contact_tag_recent` 两词条（仅中英文，其余语种靠 Android 资源回退）；
    - 音频卡点击路由 `settings?focus=audio`，`SettingsScreen` 接 `focusSection` 参数，进入即弹出「接通后音频」选择框（`showAnswerAudioDialog`），不用用户再翻设置项。
20. **更新安装自动接力**（v3.1.2）：
    - `UpdateDownloadDialog` 下载+签名校验通过后直接调用 `tryInstall(file, auto=true)` 拉起系统安装器；未授予 `REQUEST_INSTALL_PACKAGES` 对应权限时跳授权页并置 `pendingAutoInstall`；
    - 用 `LifecycleEventEffect(ON_RESUME)` 监听从授权页返回，若 `pendingAutoInstall` 为真则自动接力弹安装器；系统安装器返回（取消/装完）不置标记，避免重复弹；
    - 安装仍需用户在系统界面点一次「安装」——Android 8.0 起的签名/权限边界，普通应用无法静默安装。
21. **移除按键 IVR / 自动化 API / 无障碍服务**（v3.2.0）：
    - 删除 `ivr/` 包（`IvrConfigStore` / `IvrModels` / `IvrStateMachine`）、`IvrKeyPressBroadcastSettings`、`AnswerAudioMode.CUSTOM_IVR`；`AnswerAudioMode` 只剩 `SILENT` / `AUDIO_FILE`，旧偏好里存过 `CUSTOM_IVR` 的由 `valueOf` 失败回退处理；
    - 删除 `ExternalTriggerReceiver`（`com.upnp.fakeCall.TRIGGER` 外部广播）及其 Manifest 声明、设置页说明行；
    - 删除 `QuickTriggerAccessibilityService`、`accessibility_service_config.xml` 及设置页无障碍入口；磁贴（`QuickTriggerTileServices`）与桌面快捷方式（`ShortcutTriggerActivity`）保留，「默认预设」文案去掉无障碍字样；
    - 设置页 `SettingsSubmenu.AUTOMATION` / `MAILBOX` 两个子页取消，「快捷触发默认值」与「保存的预设」两张卡并入主列表；
    - 36 语种清理死词条约 1684 处，三条带无障碍字样的活词条在默认英文与中文写新文案、其余语种删除回退英文。

22. **移除快捷触发整套 + 清理遗留描述**（v3.3.0）：
    - 设置页删掉「快捷触发默认值」「已保存的预设」两张卡（`PreferenceCard` × 2），`SettingsScreen` 少 242 行；`FakeCallUiState` 里六个快捷触发字段与对应的 10 个 ViewModel 方法一并删除；
    - 删除 `QuickTriggerTileServices.kt`（5 个 `TileService`）与 `ShortcutTriggerActivity.kt`，Manifest 里 5 段 `<service>` 与快捷方式 `<activity>` 同步移除；`Theme.Phony.ShortcutTrigger` 只剩短信默认应用页在用，改名为 `Theme.Phony.Transparent`；
    - `QuickTriggerManager.kt` 精简为只做「运行时音频覆盖」的 `RuntimeAudioOverride`（87 → 38 行），预设解析、磁贴刷新、动态快捷方式全部去掉；
    - 引导页 `feature_audio_ivr_*` 键改名为 `feature_audio_clip_*`，文案从「音频 + IVR 路由」改为「接通后播放自定义音频」；`audio_preview_silent_helper` 去掉 IVR 字样，含译文语种（zh / de / es / el / id / kk / ru / tr / uk）同步改写；
    - 36 语种各删 77 条失效字符串（快捷触发、磁贴、旧自动化分组、废弃设置项），默认包 440 → 363 条。

23. **闹钟指定日期 + 触发与音频链路修复**（v3.4.0）：
    - `AlarmModeItem` / `AlarmModeDraft` 新增 `oneShotDate`（ISO 字符串，空表示不指定），`AlarmModeRepository` 同步序列化；`AlarmModeScheduler.computeNextTriggerAtMillis` 当 `oneShotDate` 非空时按 `ZonedDateTime.of(LocalDate, LocalTime)` 算一次，已过期返回 0；
    - `AlarmModeScreen` 日程卡加 `DatePickerDialog` 一行，选了日期就隐藏星期选择（与 `repeatDays` 互斥），列表摘要用 `alarm_one_shot_on`（仅 %1$s）；过期的闹钟在 `syncAlarmModeState` 里收尾为 `enabled = false`；
    - `persistAlarmModeItem` 改为先 `computeNextTriggerAtMillis` 拦「时间已过去」、再 `cancel` + `schedule`，失败走 `restorePreviousSchedule` 把旧调度装回去；编辑 `enabled = false` 的闹钟只写数据不调度；
    - 新增 `CallFailureNotifier`（channel `call_failed_v1`，id 8802）：三个后台触发点 `FakeCallAlarmReceiver` / `AlarmModeAlarmReceiver` / `FakeCallSchedulerService` 在 `CallTriggerRouter.trigger` 返回失败时通知，并写 prefs 标记 `call_failure_pending_at`，`FakeCallViewModel` 启动时读出 `status_last_call_failed` 提示（主流程不申请 `POST_NOTIFICATIONS`，只靠通知会漏）；
    - `InAppCallService` 的 duplicate 分支在 `consume` 之前就 return，导致第二通的一次性语音残留 → 该分支改调 `RuntimeAudioOverride.discardPending()`；
    - `AnswerPlaybackResolver.resolve` 的 else 分支只看 URI 非空 → 改为明确非 `AUDIO_FILE` 一律 `Silent`，空 mode 才按 URI 推断；录音失效在 init 的 IO 线程与选择时各用 `openAssetFileDescriptor` 校验一次，失效降级 `SILENT` + `status_audio_missing`；
    - `InAppCallService.start` 对 `IncomingCallSource.ALARM` 固定传 0（不限时）→ 改读 `alarm_ring_timeout_seconds`，默认仍为 0；
    - 36 语种新增 12 条键；顺带补 34 语种缺的 `contact_tag_pinned/recent` 与 `values-hu-rHU` 缺的 25 条，现全部 375 条一致。注意英文 `Call didn\'t appear` 的单引号必须写成 `\'`，否则 aapt 报 `Can not extract resource`。

**包名保持 `com.upnp.fakeCall` 不变**——通话账户、ADB 命令和快捷方式都绑定在包名上，改动会导致这些功能失效。


## 许可证

本项目遵循 **GNU General Public License v3.0**，完整条款见 [LICENSE](LICENSE)。

原项目版权归 DDOneApps 所有。本 fork 保留原作者版权声明与许可证文件，并按要求注明修改。


## 致谢

- 感谢 [DDOneApps](https://github.com/DDOneApps) 开源 Phony，本项目基于其代码二次开发。
- 感谢 [NLL Apps](https://github.com/NLLAPPS) 对项目实现思路的启发。

## 问题反馈

遇到问题或有功能建议，任选一个平台提出：[GitHub Issues](https://github.com/TieProMax/QCall/issues) 或 [Gitee Issues](https://gitee.com/TieProMax/qcall/issues)。两边的反馈都会看。
