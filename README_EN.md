# ManyFaces

<p align="center">
  <img src="./docs/logo.svg" height="112" alt="ManyFaces icon" />
</p>

<p align="center">
  A local Android tool that gives every notification a new face
</p>

<p align="center">
  <a href="./README.md">中文</a> · English
</p>

<p align="center">
  <a href="https://github.com/HawkonS/ManyFaces/actions/workflows/checks.yml"><img src="https://img.shields.io/github/actions/workflow/status/HawkonS/ManyFaces/checks.yml?branch=main&amp;label=Checks" alt="Checks" /></a>
  <a href="https://github.com/HawkonS/ManyFaces/actions/workflows/codeql.yml"><img src="https://img.shields.io/github/actions/workflow/status/HawkonS/ManyFaces/codeql.yml?branch=main&amp;label=CodeQL" alt="CodeQL" /></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-4F46E5.svg" alt="License: Apache-2.0" /></a>
</p>

## Overview

Some notifications should not expose their source app's name or icon, while their text and tap action still matter.

ManyFaces uses Android's `NotificationListenerService` to read notifications you authorize, withdraw the originals, and re-post them with a custom name, logo, sound, and vibration. Each rule is independent. All rules share one silent display channel, while the app plays sounds and vibration directly for each rule.

It is a native Android 8.0+ client built with Kotlin/Java, Jetpack Compose, and Material3. Rules and images stay on the device; no account or server is required.

## Features

- **Notification alias**: Choose a source app and re-post its notifications with a custom name, logo, title, and body
- **Source-name cleanup**: Replace the source app name in titles and bodies with the display name and drop summary notifications
- **Per-rule alerts**: Choose a sound, silence, and vibration per rule; the app plays them when forwarding
- **Forwarding history**: Group forwarded notifications into collapsible groups by date or source, showing the rule logo, display name, and text; stored locally and can be cleared. In source groups, the header shows the source app icon and rule logo: tap the source app icon to open that app, tap elsewhere in the header to expand, or tap a record to open its source app
- **Shared display channel**: All rules use the 千面通知 channel, so new rules do not need another system channel setup
- **Per-source grouping**: Multiple notifications from the same source collapse into one group and expand into individual notifications
- **Message filter**: Forward only message-style notifications and leave the rest untouched
- **Tap-through and auto-clear**: Tapping a ManyFaces notification clears that source's forwarded notifications first, then opens the original target (or the source app if unavailable). Opening the source app directly from the launcher also clears its ManyFaces notifications (requires Usage access)
- **Online updates**: Check GitHub Releases, download an update, and verify it before installation
- **Local storage**: Rules, logos, notification data, and forwarding history stay on the device. The source app package stored with a record is used only to open it on tap; GitHub is contacted only for update checks

## Quick start

Requirements: an Android 8.0+ phone. Building from source also needs JDK 17, Android SDK Platform 35, and Build-Tools 35.0.0.

1. Download and install the APK from [Releases](https://github.com/HawkonS/ManyFaces/releases/latest).
2. Open ManyFaces and enable Notification access, Send notifications, Usage access, and Installed apps under 「使用前准备」.
3. In 「设置 → 使用前准备 → 渠道设置」, open Heads-up notifications and set Lock screen to Show notification content for 「千面通知」.
4. Add a rule on the rules page: choose the source app, display name, logo, sound, and vibration.
5. Tap 「发送测试」 on the rule or wait for a real notification.

Set System notification → Lock screen to show default and silent conversations. If a notification is grouped under 「更多通知」, long-press any ManyFaces notification, tap the 「不收纳」 icon, and confirm.

## FAQ

**Cannot find the app list?**

Go to App info → ManyFaces → Permissions → Installed apps, allow it, then return to the picker. On HyperOS this is a separate MIUI permission in addition to the Android permission.

**Do ManyFaces notifications clear after I open the source app directly from the launcher?**

Yes. Allow ManyFaces under Settings → Before you start → Usage access. ManyFaces uses the system's usage events to detect that the source app returned to the foreground and clears that source's ManyFaces notifications. Without this access, they are cleared only by tapping a ManyFaces notification.

**Where does tapping a forwarding record go?**

It opens the source app for that record. New records store the source app package locally for this purpose; older records fall back to matching the display name to the current rules. If the source app was uninstalled or an older record cannot be matched uniquely, ManyFaces shows that it cannot find the source app.

**Why does the system channel show sound None and vibration Off?**

That is expected. The channel only displays notifications; the app plays each rule's sound and vibration itself. Do not enable the channel's sound or vibration, or the system will play a second sound.

**No lock-screen or heads-up notification?**

Enable Heads-up notifications and Lock screen → Show notification content for 「千面通知」, and make sure the system lock-screen notification setting shows content. A clean install needs this setup once; an in-place update keeps it.

**Update check says no release is available?**

The repository needs a GitHub Release with an APK. The anonymous GitHub API cannot read a private repository's releases, so online updates work only after the repository is public and a Release exists.

**Do new rules need system settings again?**

No. All rules share the 「千面通知」 channel; adding rules or changing their sound and vibration uses the same channel. Only the channel settings after a fresh install need to be done once.

## Development

Requirements: macOS or Linux, Git, JDK 17, Android SDK Platform 35, and Build-Tools 35.0.0. Set `sdk.dir` in `local.properties` or point `ANDROID_HOME` at the SDK.

```bash
./gradlew --no-daemon --no-configuration-cache assembleDebug
./gradlew --no-daemon --no-configuration-cache lintDebug assembleDebug
git config core.hooksPath .githooks
```

Release builds use `keystore.properties` and a local keystore at the repository root; both are ignored by `.gitignore` and must not be committed. Read [CONTRIBUTING.md](./CONTRIBUTING.md) before contributing.

## Safety notes

- Notification content is read locally; only update checks contact the GitHub API and download release APKs. Notifications, rules, forwarding history, and logos are never uploaded
- Source apps are not modified, and the project does not use root or hooks. `NotificationListenerService` receives system notifications but forwards only clearable, text-bearing notifications that match a rule
- `QUERY_ALL_PACKAGES` and `GET_INSTALLED_APPS` are needed for the app picker, `INTERNET` for updates, `REQUEST_INSTALL_PACKAGES` for installing updates, and `VIBRATE` for rule vibration
- `keystore.properties`, `keystore/`, `local.properties`, and build outputs must not be committed; rotate a signing key immediately if it leaks
- Use the app only for learning, research, testing, and authorized scenarios; do not use it for deception or privacy violations, and do not assume it can bypass system restrictions
- AndroidX, Jetpack Compose, Material Components, and Kotlin components follow their respective licenses; this project uses the [Apache License 2.0](./LICENSE)

## License

Copyright 2026 HawkonS.

This project is available under the [Apache License 2.0](./LICENSE).
