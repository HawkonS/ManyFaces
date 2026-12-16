# 千面（ManyFaces）

<p align="center">
  <img src="./docs/logo.svg" height="112" alt="千面图标" />
</p>

<p align="center">
  给每条通知换一张脸的本地 Android 工具
</p>

<p align="center">
  中文 ·
  <a href="./README_EN.md">English</a>
</p>

<p align="center">
  <a href="https://github.com/HawkonS/ManyFaces/actions/workflows/checks.yml"><img src="https://img.shields.io/github/actions/workflow/status/HawkonS/ManyFaces/checks.yml?branch=main&amp;label=Checks" alt="Checks" /></a>
  <a href="https://github.com/HawkonS/ManyFaces/actions/workflows/codeql.yml"><img src="https://img.shields.io/github/actions/workflow/status/HawkonS/ManyFaces/codeql.yml?branch=main&amp;label=CodeQL" alt="CodeQL" /></a>
  <a href="./LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-4F46E5.svg" alt="License: Apache-2.0" /></a>
</p>

## 简介

有些通知不希望露出原应用的名称或图标，但又希望保留正文和点击跳转。

千面通过 Android 的 `NotificationListenerService` 读取你授权的来源通知，按规则撤回原通知，再使用自定义名称、LOGO、提示音和振动重新发出。每条规则独立配置，所有规则共用一个静默展示渠道；声音和振动由应用按规则直接播放。

交付形态是一个面向 Android 8.0+ 的原生客户端，使用 Kotlin/Java、Jetpack Compose 和 Material3；规则与图片只保存在本机，不需要账号或服务器。

## 功能

- **通知别名**：选择来源 App，设置显示名称、LOGO、标题和正文后重新发出通知
- **来源名清理**：将标题与正文中的来源 App 名称替换为显示名称，并过滤摘要通知
- **逐条提醒**：每条规则可选提示音、静音与振动，由应用在转发时直接播放
- **转发记录**：按时间或来源折叠分组，列出每次实际转发的通知，显示规则 LOGO、名称和正文，仅保存在本机，可一键清空；按来源时组头显示来源 App 图标和规则 LOGO，点前者直接打开来源 App，点组头其他位置展开，点记录也可打开来源 App
- **统一展示渠道**：所有规则共用「千面通知」渠道，新增规则不必重复配置系统渠道
- **同源分组**：同一来源的多条通知折叠为一组，展开后逐条查看
- **消息过滤**：可以只转发消息类通知，其他通知保持原样
- **点击跳转与自动清理**：点击任一千面通知时先清掉该来源的转发通知，再尽量打开原跳转目标；从桌面直接打开来源 App 后，也会清掉该来源的千面通知（需开启「使用情况访问」）
- **在线更新**：从 GitHub Releases 检查、下载并校验新版本 APK
- **本地存储**：规则、LOGO、通知数据和转发记录留在本机；记录里的来源 App 包名只用于点击跳转，只有检查更新时访问 GitHub

## 快速开始

环境要求：一台 Android 8.0+ 手机。自行构建还需要 JDK 17、Android SDK Platform 35 和 Build-Tools 35.0.0。

1. 从 [Releases](https://github.com/HawkonS/ManyFaces/releases/latest) 下载并安装 APK。
2. 打开千面，在「使用前准备」中开启通知使用权、发送通知、使用情况访问和获取应用列表。
3. 在「设置 → 使用前准备 → 渠道设置」中为「千面通知」打开**悬浮通知**，并把**在锁定屏幕上**设为**显示通知及其内容**。
4. 在规则页添加规则，选择来源 App，设置显示名称、LOGO、提示音和振动。
5. 点规则上的「发送测试」，或等待一条真实消息。

系统「通知 → 锁屏通知」需要选择「显示默认对话和已设为静音的对话」。如果通知被收进「更多通知」，长按任意一条千面通知，点「不收纳」的圆形图标并确认。

## 常见问题

**找不到应用列表？**

到「应用信息 → 千面 → 权限管理 → 获取应用列表」设为始终允许，再返回选择页。HyperOS 的这项权限和 Android 的权限是两层开关。

**从桌面直接打开来源 App 后，千面通知会自动消失吗？**

会。先在「设置 → 使用前准备 → 使用情况访问」允许千面。千面通过系统的使用情况事件判断来源 App 回到前台，并清掉对应来源的千面通知；未开启时，只有点击千面通知才会清理。

**点击转发记录会去哪里？**

会打开这条记录对应的来源 App。新记录会保存来源 App 的包名用于跳转，只保存在本机；旧记录会按显示名称匹配当前规则。来源 App 已卸载或旧记录无法唯一匹配时，会提示找不到来源 App。

**为什么系统渠道显示声音「无」、振动关？**

这是正常的。渠道只负责展示，提示音和振动由 App 按规则自行播放；不需要也不要在系统渠道里打开声音或振动，否则系统会再响一次。

**锁屏不显示或没有悬浮通知？**

为「千面通知」渠道打开悬浮通知和锁屏显示，并确认系统锁屏通知设置为显示内容。卸载重装或清除数据后需要重新设置一次，覆盖安装会保留。

**检查更新显示「暂无正式发布版本」？**

需要仓库已经发布带 APK 的 GitHub Release；私有仓库的匿名 GitHub API 不可见，在线更新在公开仓库下才能工作。

**新增规则后还要重新设置系统吗？**

不用。所有规则共用「千面通知」渠道，新增规则和修改提示音、振动都共用它；只有全新安装后的系统渠道设置需要做一次。

## 开发

环境要求：macOS 或 Linux、Git、JDK 17、Android SDK Platform 35 和 Build-Tools 35.0.0。把 `sdk.dir` 写入 `local.properties`，或设置 `ANDROID_HOME`。

```bash
./gradlew --no-daemon --no-configuration-cache assembleDebug
./gradlew --no-daemon --no-configuration-cache lintDebug assembleDebug
git config core.hooksPath .githooks
```

正式版使用根目录的 `keystore.properties` 和本地 keystore 签名；这两项都已被 `.gitignore` 忽略，不要提交。贡献前请阅读 [CONTRIBUTING.md](./CONTRIBUTING.md)。

## 安全说明

- 通知内容只在本机读取；只有检查更新时访问 GitHub API 和下载发布 APK，不上传通知、规则、转发记录或 LOGO
- 不修改来源 App，不 root、不 Hook；`NotificationListenerService` 会接收系统通知，但只转发匹配到规则且可清除、带文字的通知
- 需要 `QUERY_ALL_PACKAGES` 和 `GET_INSTALLED_APPS` 用于应用选择，`INTERNET` 用于在线更新，`REQUEST_INSTALL_PACKAGES` 用于安装更新，`VIBRATE` 用于规则振动
- `keystore.properties`、`keystore/`、`local.properties` 和构建产物不得入库；签名密钥一旦泄露应立即轮换
- 仅用于学习、研究和合法授权场景，不用于欺骗或侵犯他人隐私，也不承诺绕过系统限制
- 依赖的 AndroidX、Jetpack Compose、Material Components 和 Kotlin 组件遵循各自的许可证；本项目使用 [Apache License 2.0](./LICENSE)

## License

Copyright 2026 HawkonS.

本项目依据 [Apache License 2.0](./LICENSE) 发布。
