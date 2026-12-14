# Brainrot Brake 🧠🛑

**A Pebble app that brakes your short-video habit.** ScrollPad helps you scroll; Brainrot Brake is its opposite — for people who want to scroll *less*.

> ⚠️ **Android companion required.** This is a Pebble watch app (Time 2 / Round 2) plus an Android companion app. iOS is not supported (iOS cannot detect other apps' foreground time). **No MacroDroid or other automation app needed** — the companion does everything.

## How it works

1. The Android companion watches (via Accessibility) when Douyin, Kuaishou, TikTok, Instagram, YouTube or Facebook is in the foreground, and counts your continuous session + swipes.
2. Scroll continuously past your threshold (default **10 min**, manually editable) → your Pebble **buzzes hard and repeatedly** and the watch app auto-launches. Phone popups are easy to ignore; a buzzing wrist is not.
3. Use up your daily budget (default **30 min**, manually editable) → a friction overlay blocks the app. Want 5 more minutes? Open the watch app and **long-press SELECT for 3 seconds** — using your other hand is the point. Tapping "ignore" on the phone is too easy.
4. The watch app shows today's minutes, budget bar, swipe count and session time — check progress without unlocking your phone (unlocking is how you end up back in TikTok).

Extras: firmware vibration patterns (short / long / double pulse, selectable in the companion), bibi beep (watch speaker when the app is open, phone speaker fallback, toggleable), English-first UI with selectable 中文， tap the companion's notification to silently launch the watch app. Everything is processed **locally on your phone** — nothing is uploaded.

## Setup

1. Download `brainrot-brake-v0.1.6.pbw` and `brainrot-brake-v0.1.6.apk` from [Releases](https://github.com/ctrl-githero/pebble-brainrot-brake/releases).
2. Install the `.pbw` on your Pebble (Time 2 / Round 2) via the Pebble app.
3. Install the companion APK on your Android phone.
4. Open the companion and follow the 5-step setup wizard: allow restricted settings → enable the Accessibility service → battery exemption → notifications (allow mirroring to Pebble) → Honor/Huawei startup management (turn OFF "Auto-manage", turn ON auto-start / linked start / background activity). Also lock the companion in Recents so the system doesn't kill it.
5. Set your threshold and daily budget (type the numbers), pick a vibration pattern, and tap **SAVE**.
6. Quick test: set threshold 1 / budget 2, SAVE, scroll Douyin/TikTok for a minute — watch should buzz and auto-launch; at 2 minutes the friction overlay appears; long-press SELECT on the watch for +5 min.

## Notes

- Covered apps: Douyin, Kuaishou, TikTok, Instagram (Reels), YouTube (Shorts), Facebook (Reels). Xiaohongshu / Bilibili / WeChat Channels are intentionally not covered.
- Leaving the app for over a minute resets the continuous session. Saving settings resets today's unlocked extra minutes.
- Source: `watch/` is the Pebble C app + pkjs; `android/` is the companion (Java, Accessibility service + localhost server on port 18766 + PebbleKit2 `startAppOnTheWatch`).

## Credits

- Inspired by the r/pebble community telling me ScrollPad was "ultimate brain rot" — fair enough, here's the brake.
- PebbleKit2 for watch-app launching; prior art: [Pebble Mouse](https://github.com/TheBart91) by TheBart91 (companion + pkjs loopback pattern, via ScrollPad).

Enjoying Brainrot Brake? [Buy me a coffee](https://ko-fi.com/caliperman) ☕

---

# Brainrot Brake（中文）

**一款帮你刹住短视频的 Pebble 应用。** ScrollPad 帮你刷，Brainrot Brake 正相反——给想少刷的人。

> ⚠️ **需要 Android 伴侣应用。** 这是 Pebble 手表应用（Time 2 / Round 2）+ Android 伴侣。iOS 不支持（无法检测其他应用前台时长）。**不需要 MacroDroid 或任何自动化软件**——伴侣全部搞定。

## 怎么工作

1. Android 伴侣通过无障碍服务检测抖音、快手、TikTok、Instagram、YouTube、Facebook 前台连续时长和滑动次数。
2. 连续刷满阈值（默认 **10 分钟**，可手动输入）→ 手表**强震重复提醒**并自动打开手表应用。手机弹窗容易无视，手腕震动难无视。
3. 每日预算用完（默认 **30 分钟**，可手动输入）→ 摩擦层拦截。想再刷 5 分钟？打开手表应用**长按选择键 3 秒**——双手参与才是摩擦，手机上点"忽略"太容易。
4. 手表上看今日分钟、预算条、滑动数、连续时长，不用解锁手机（解锁就容易顺手点开抖音）。

其他：固件震动模式可选（短震/长震/双震）、哔哔声（手表应用开着时手表发声，后台手机发声兜底，可关）、英文为主可切中文、点伴侣通知静默拉起手表应用。全部**本地处理，不上传**。

## 安装设置

1. 从 [Releases](https://github.com/ctrl-githero/pebble-brainrot-brake/releases) 下载 `brainrot-brake-v0.1.6.pbw` 和 `brainrot-brake-v0.1.6.apk`。
2. 用 Pebble 应用把 `.pbw` 装到手表（Time 2 / Round 2）。
3. 手机安装伴侣 APK。
4. 打开伴侣按 5 步向导设置：允许受限设置 → 开无障碍 → 电池豁免 → 通知（允许镜像到 Pebble）→ 荣耀/华为启动管理（关"自动管理"，开自启动/关联启动/后台活动）。并在最近任务里锁定伴侣防杀后台。
5. 输入阈值和每日预算、选震动模式，点 **SAVE** 保存。
6. 快速测试：阈值改 1、预算改 2，SAVE，刷抖音 1 分钟看强震+手表自启动，2 分钟看摩擦层，手表长按选择键解锁 +5 分钟。

## 说明

- 适配：抖音、快手、TikTok、Instagram Reels、YouTube Shorts、Facebook Reels。小红书/B站/视频号有意不适配。
- 切出应用超过 1 分钟重置连续会话；保存设置清零当日已解锁的额外分钟。
- 源码：`watch/` 为 Pebble C 应用 + pkjs；`android/` 为伴侣（Java，无障碍 + 本地 18766 端口 + PebbleKit2 startApp）。

## 致谢

- 灵感来自 r/pebble 社区说 ScrollPad 是 "ultimate brain rot"——说得对，所以做了刹车。
- PebbleKit2 提供手表应用拉起；参考 [Pebble Mouse](https://github.com/TheBart91)（TheBart91）的伴侣 + pkjs 回环路线（经 ScrollPad）。

觉得好用？[请我喝杯咖啡](https://ko-fi.com/caliperman) ☕

## User guide / 使用说明

📄 [Brainrot Brake Guide (EN + 中文， PDF)](docs/Brainrot-Brake-Guide.pdf)
