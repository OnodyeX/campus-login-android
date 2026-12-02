# 校园网登录 · Android 版

手机上的 Dr.COM 校园网登录小工具。不弹浏览器，连上校园 Wi-Fi 点一下就能认证。

[![Release](https://img.shields.io/github/v/release/OnodyeX/campus-login-android)](https://github.com/OnodyeX/campus-login-android/releases/latest)
[![License](https://img.shields.io/github/license/OnodyeX/campus-login-android)](LICENSE)

## 下载

**[CampusLogin-1.1.apk](https://github.com/OnodyeX/campus-login-android/releases/latest)**（约 650 KB，Android 7.0+）

> APK 用的是自签名证书（Android 应用都这样），安装时会提示「未知来源/未知开发者」，
> 允许安装即可；与桌面版共用同一套 Dr.COM 认证接口。

## 界面

![截图](预览.png)

## 功能

- 一键登录 / 注销，状态显示在线账号、本次流量、在线时长（20 秒自动刷新）
- 运营商后缀可选：校园用户 / `@dx` / `@lt` / `@yd`
- 记住密码：密码用 **Android Keystore 的 AES-256-GCM** 加密后存本机，明文不落盘
- **打开 App 自动登录**：勾上以后，点开图标就开始认证，成功后自动关掉，不在后台常驻
- **下拉快捷开关磁贴**「校园网登录」：把磁贴加到快捷设置里，下拉通知栏点一下就登录（同样登录完自动退出）
- 只连校园网网关，不依赖任何第三方服务

## 关于「自动登录」和后台

Android 上想让 App **在后台自己发现「连上校园 Wi-Fi 了」然后登录**，必须有一个常驻组件：
前台服务（会一直挂一条通知）或无障碍/辅助功能，否则系统不允许后台随时监听网络变化。

所以这里的做法是折中的：

- **不常驻**：App 登录成功就 `finish()`，不占内存、不挂通知；
- **打开即登录**：勾上「打开 App 自动登录」，点图标 → 自动认证 → 自动退出；
- **快捷磁贴**：把「校园网登录」加到下拉快捷设置，点一下走同样的流程。

如果你能接受一条常驻通知，我可以再加一个「前台服务自动重连」的可选开关，
做到真正连上 Wi-Fi 就自动登录；但默认不开，保持现在这种「用完即走」的形态。

## 安装

1. 下载 `CampusLogin-1.1.apk` 传到手机；
2. 点开安装，允许「安装未知来源应用」；
3. 连上校园 Wi-Fi，打开 App，填账号密码点「登录」；
4. 想一键登录：勾上「打开 App 自动登录」+「登录成功后自动退出」，
   或者在快捷设置里加「校园网登录」磁贴。

USB 调试也可以直接装：

```bat
adb install -r CampusLogin-1.1.apk
```

## 构建

需要 JDK 17+ 与 Android SDK（compileSdk 37）。签名需要 `keystore.properties`（不进仓库）：

```properties
storeFile=D:/SB/0002/signing-android/campus-login.jks
storePassword=****
keyAlias=campuslogin
keyPassword=****
```

```bash
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

没有 `keystore.properties` 时只会打 debug 包。

- 语言：Java（不依赖 AndroidX / Kotlin）
- minSdk 24（Android 7.0），targetSdk 34，compileSdk 37
- 已允许明文 HTTP（`usesCleartextTraffic`），因为校园门户 `http://10.200.251.3` 是明文

## 签名信息

- 证书：`CN=OnodyeX, OU=CampusLogin, O=OnodyeX, C=CN`
- SHA-256：`7D:9C:20:94:40:5E:5A:01:81:97:D2:C0:E3:B3:2F:E8:98:82:A6:64:9F:9F:19:7B:E8:53:96:56:05:C3:8B:B2`
- 校验：`apksigner verify --print-certs CampusLogin-1.0.apk`

## 已知限制

- 手机系统不允许普通应用改 MAC（Android 10+ 强制随机化），所以没有改 MAC 功能；
- 目前是手动登录，还没做「连上 Wi-Fi 自动登录」和通知栏提示；
- 连不上时先确认手机连的是校园 Wi-Fi、能打开 `http://10.200.251.3/a79.htm`。

## 许可证

[MIT](LICENSE)

## 免责声明

本项目只是把校园网门户本来就在用的认证接口（Dr.COM ePortal）封装成手机 App，
与 Dr.COM、学校网络中心无任何关系；仅供本人在自己设备上连接校园网使用，
请遵守学校的网络管理规定。
