# 校园网登录 · Android 版

手机上的 Dr.COM 校园网登录小工具。不弹浏览器，连上校园 Wi-Fi 点一下就能认证。

[![Release](https://img.shields.io/github/v/release/OnodyeX/campus-login-android)](https://github.com/OnodyeX/campus-login-android/releases/latest)
[![License](https://img.shields.io/github/license/OnodyeX/campus-login-android)](LICENSE)

## 下载

**[CampusLogin-1.2.apk](https://github.com/OnodyeX/campus-login-android/releases/latest)**（约 650 KB，Android 7.0+）

> APK 用的是自签名证书（Android 应用都这样），安装时会提示「未知来源/未知开发者」，
> 允许安装即可；与桌面版共用同一套 Dr.COM 认证接口。

## 界面

![截图](预览.png)

## 功能

- 一键登录 / 注销，状态显示在线账号、本次流量、在线时长（20 秒自动刷新）
- **流量同时开着也能登录**：认证请求强制绑定 Wi-Fi 发送（见下方说明）
- 界面直接显示当前走的是 Wi-Fi 还是流量，没连 Wi-Fi 会明确提示而不是让你以为密码错了
- 运营商后缀可选：校园用户 / `@dx` / `@lt` / `@yd`
- 记住密码：密码用 **Android Keystore 的 AES-256-GCM** 加密后存本机，明文不落盘
- **打开 App 自动登录**：勾上以后，点开图标就开始认证，成功后自动关掉，不在后台常驻
- **下拉快捷开关磁贴**「校园网登录」：把磁贴加到快捷设置里，下拉通知栏点一下就登录（同样登录完自动退出）
- 只连校园网网关，不依赖任何第三方服务

## 为什么「Wi-Fi 和流量同时开着」也能登录

校园门户是内网地址（`10.200.251.3`）。没登录校园网时，Wi-Fi 在系统眼里是「没有互联网」的，
Android 会把**默认网络算成流量**；没绑定网络的请求会被系统从流量发出去，内网地址当然到不了 ——
这就是 v1.1 之前「明明连着校园 Wi-Fi，打开却提示连不上」的原因。

v1.2 的做法：先找出「已经连上、并且拿到 IPv4 地址」的 Wi-Fi 网络，再用
`Network.openConnection()` 把每次认证请求**绑到这块 Wi-Fi 网卡**上发出去。
不管系统默认网络是流量还是 Wi-Fi，请求都从 Wi-Fi 走，所以不用手动关流量。

另外：

- 刚连上 Wi-Fi、地址还没下发时会等最多 6 秒再放弃，不会一点开就报错；
- 状态查询失败会自动重试一次；
- 登录成功后会催系统重新检测一次 Wi-Fi 连通性，让手机尽快把默认网络从流量切回 Wi-Fi。

> 如果手机连 Wi-Fi 后系统直接把 Wi-Fi 关掉（部分手机的「WLAN 助理 / 智能网络切换 / 自动切换移动数据」会这样），
> App 里会显示「未连接 Wi-Fi」。这种要在系统设置里关掉那个开关，App 管不到。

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

1. 下载 `CampusLogin-1.2.apk` 传到手机；
2. 点开安装，允许「安装未知来源应用」；
3. 连上校园 Wi-Fi，打开 App，填账号密码点「登录」；
4. 想一键登录：勾上「打开 App 自动登录」+「登录成功后自动退出」，
   或者在快捷设置里加「校园网登录」磁贴。

从 1.1 升到 1.2 直接覆盖安装即可，账号密码都还在（同一个签名证书）。

USB 调试也可以直接装：

```bat
adb install -r CampusLogin-1.2.apk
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
- 校验：`apksigner verify --print-certs CampusLogin-1.2.apk`

## 已知限制

- 手机系统不允许普通应用改 MAC（Android 10+ 强制随机化），所以没有改 MAC 功能；
- 目前是手动登录（点图标 / 点磁贴），还没做「连上 Wi-Fi 就自己在后台登录」和通知栏提示；
- 连不上时先看界面上的「网络：」那行：
  - 显示「Wi-Fi」→ 网关不通，确认浏览器能打开 `http://10.200.251.3/a79.htm`；
  - 显示「移动数据（没有连 Wi-Fi）」→ 先连校园 Wi-Fi。

## 许可证

[MIT](LICENSE)

## 免责声明

本项目只是把校园网门户本来就在用的认证接口（Dr.COM ePortal）封装成手机 App，
与 Dr.COM、学校网络中心无任何关系；仅供本人在自己设备上连接校园网使用，
请遵守学校的网络管理规定。
