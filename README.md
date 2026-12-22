# 记事本助手 · Android 原生版（jsb_helper）

由 iOS 原生版「记事本助手」（Objective-C，`ios-native/src/main.m`）完整移植的 **Android 原生客户端**。不依赖 WebView，不使用第三方 UI 框架，界面全部由 Android 官方 **Material 3** 控件与动态配色体系构建。

- 包名：`com.ddh.jsbHelper`
- 版本：`2.9.51`（`versionCode 2951`）
- 最低系统：Android 8.0（API 26），targetSdk 34，compileSdk 35
- 体积：正式包约 **1.7 MB**（R8 压缩 + 资源裁剪）
- 下载：[Releases · jsb_helper](https://github.com/DavidDengHui/jsb_helper/releases)

## 功能

| 模块 | 功能 |
| --- | --- |
| 登录 | 短信验证码 / 密码登录；RSA-1024 PKCS#1 加密手机号与密码；图形验证码自动签名加载；已登录账号快捷进入；60 秒发码倒计时 |
| 头条 | 列表、本地缓存首屏（24h、按账号隔离）、搜索防抖、全部/评论/点赞/分享分段、下拉刷新、空态与加载失败提示 |
| 筛选 | 进行中/今天/近3天/近7天/近30天/自定义日期 + 标签云多选；历史补录入口 |
| 详情 | 状态、互动类型逐项完成情况、打开即记已读、上传截图、完成分享（三 UA 访问 shareUrl）、阅读原文、单条头条数据 |
| 录入 | 系统照片选择器多选（最多 9 张）、JPEG 82 压缩、multipart 上传、增/改/删操作合并 multiSubmit、长按切换评论/点赞、大图缩放预览 |
| 统计 | 累计积分与 9 项排名、头条完成率（原生进度条）、未完成数、今日战报、积分流水、队内积分排行、单条头条数据 |
| 我的 | 头像/昵称、账号信息复制、账号簿、消息通知（服务端公告 + 更新源 `news` 本地公告）、我的反馈、到期提醒开关 |
| 设置 | 修改昵称、修改手机号、修改密码（原密码 / 短信验证码 / 强制改密）、深浅色（跟随系统/浅色/深色）、解锁保护（指纹/面容/锁屏密码）、协议与隐私清单、更新源、检查更新、权限管理、清除缓存、切换账号、退出登录 |
| 账号 | 多账号独立存储、token 验证后切换、新增登录、长按删除非当前账号；密码使用 Android Keystore（AES-GCM）加密保存 |
| 提醒 | 头条截止前 1 小时本地通知（AlarmManager + NotificationChannel），底栏角标显示 1 小时内到期数量 |
| 安全 | 登录链路不带 Cookie、`code=-2` 仅失效当前 token 时登出、会话指纹防切号竞态、owner 反查防串号、自绘控件为零 |

## 界面

全部页面跟随系统深浅色，支持 Material You 动态取色；图标与颜色以 iOS 版的系统语义色为基准映射到 Material 3 色板。

| 头条 | 统计 | 我的 |
| --- | --- | --- |
| ![头条](screenshots/tasks.png) | ![统计](screenshots/stats.png) | ![我的](screenshots/me.png) |

| 详情 | 筛选 | 上传截图 | 登录 |
| --- | --- | --- | --- |
| ![详情](screenshots/task-detail.png) | ![筛选](screenshots/filter.png) | ![上传](screenshots/upload.png) | ![登录](screenshots/login.png) |

> `screenshots/` 中的主界面为 **仅调试包可用** 的演示数据截图；正式包 `BuildConfig.DEBUG=false`，演示入口与数据在 R8 阶段被裁剪，只请求线上真实接口。

## 构建

环境：JDK 17、Android SDK Platform 35、Build Tools 35.0.0。

Gradle Wrapper 固定使用 8.9，并配置了腾讯云镜像与官方 SHA-256 校验和；如使用官方源，把 `gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl` 改回 `https://services.gradle.org/distributions/gradle-8.9-bin.zip` 即可。

```bash
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

签名配置读取项目根目录的 `keystore.properties`（已加入 `.gitignore`）：

```properties
storeFile=keystore/jsb-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

未配置时 `assembleRelease` 产出未签名包；本地调试可直接 `./gradlew :app:assembleDebug` 或 `adb install -r app/build/outputs/apk/debug/app-debug.apk`。

## 工程结构

```
app/src/main/java/com/ddh/jsbHelper/
  App.java                  Application：主题、通知渠道、登录/退出广播、到期提醒调度
  Prefs.java                会话/多账号/Keystore 密码/缓存/账号簿/偏好
  Api.java                  网络层：JSON、form、multipart、RSA、verify、更新源并发竞速
  Util.java                 任务类型、标题、出处、来源、HTML、签名 URL 等纯规则
  Ui.java                   Material 3 控件组合工具与加载弹窗
  ImageLoader.java          内存 LruCache 图片加载
  LoginActivity.java        登录页（短信 / 密码 / 已登录账号）
  MainActivity.java         三 Tab 容器、解锁保护、保活、登录态广播
  TasksFragment.java        头条列表、搜索、刷新、一键分享
  TaskAdapter.java          头条卡片
  TaskDetailSheet.java      详情 BottomSheet
  FilterSheet.java          筛选 BottomSheet
  FixHistorySheet.java      历史补录 BottomSheet
  UploadActivity.java       上传截图与提交
  ImageViewerActivity.java  全屏图片缩放预览
  StatsFragment.java        统计页
  FormActivity.java         排行 / 流水 / 单条数据 / 消息 / 反馈列表
  MeFragment.java           我的与设置
  AccountsActivity.java     切换账号
  AccountBookActivity.java  账号簿
  LockActivity.java         解锁保护（BiometricPrompt）
  DocActivity.java          动作文档/HTML 原生渲染
  FeedbackEditActivity.java 新建反馈
  FeedbackDetailActivity.java 反馈详情与取消
  ReminderReceiver.java     到期提醒通知接收器
  Demo.java                 仅调试包可用的界面演示数据
  ZoomImageView.java        原生 ImageView 缩放扩展
```

## 与 iOS 版的平台对应

| iOS 能力 | Android 实现 |
| --- | --- |
| UIKit / insetGrouped / PageSheet | AndroidX AppCompat + Material 3（BottomSheetDialogFragment、MaterialCardView、Chip、TextInputLayout 等） |
| Keychain | Android Keystore AES-256-GCM + 私有 SharedPreferences |
| Face ID / Touch ID（LAContext） | AndroidX BiometricPrompt（指纹 / 面容 / 锁屏密码） |
| UNUserNotificationCenter 本地通知 | AlarmManager + NotificationChannel + Notification（POST_NOTIFICATIONS） |
| PHPicker | Android Photo Picker（PickMultipleVisualMedia） |
| SideStore / AltStore 安装 IPA | 浏览器打开 `source.json` 登记的安装包地址；更新源多线路并发竞速保持一致 |
| WKWebView 协议文档 | 原生 TextView + Html.fromHtml，无 WebView |
| 自更新 IPA | Android 版通过 GitHub Release 分发 APK；App 内检查更新展示更新源登记的版本与下载入口 |

## 说明

- 不包含任何测试账号或密码；登录所需图形验证码由服务端实时下发。
- 更新源默认 `https://raw.githubusercontent.com/DavidDengHui/jsb_update/main/source.json`，可在「我的 → 更新源」修改。
- 原始 iOS 版源码位于 `DavidDengHui/jsb_repo` 的 `ios-native/`；本仓库是 Android 移植实现。
