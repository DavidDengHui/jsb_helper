# 记事本助手 · Android 原生版（jsb_helper）

由 iOS 原生版「记事本助手」**2.9.73** 移植的 Android 原生客户端。全 Java + AndroidX/Material 3 原生控件，无 WebView、无第三方 UI 库；界面采用 **HyperOS / MIUI 风格**视觉语言（大圆角分组卡片、浅灰背景、蓝色胶囊按钮、彩色圆角图标块、磨砂数据小块、圆角底部导航）；R8 压缩后约 1.7 MB。

- 包名：`com.ddh.jsbHelper`
- 版本：`2.9.73`（`versionCode 2973`）
- 系统：Android 8.0+（minSdk 26），targetSdk 34，compileSdk 35
- 下载：[Releases · jsb_helper](https://github.com/DavidDengHui/jsb_helper/releases)
- iOS 最新源码同步：[DavidDengHui/jsb_native](https://github.com/DavidDengHui/jsb_native)

## 2.9.73 对齐内容

| 模块 | 实现 |
| --- | --- |
| 界面风格 | HyperOS / MIUI 风格重设计：28sp 大标题、22–26dp 大圆角卡片、彩色圆角**矢量图标**分组列表、42dp 矮版胶囊搜索栏、浅蓝选中胶囊与磨砂统计小块、圆角底部导航；全部由原生控件与矢量资源实现，不引入第三方 UI 库 |
| 我的与设置 | 「我的」只保留头像、账号信息、账号簿、消息通知、我的反馈与设置入口；点击「设置」进入独立二级页面，按账号 / 通知 / 外观与安全 / 协议与清单 / 更新与维护 / 账号与安全分组 |
| 检查更新 | 面板与 iOS 2.9.73 对齐（版本更新、检查失败、修改更新源、重试），并增加**本软件专有渠道**：读取更新源 `platforms.androidHelper`，显示本软件最新版本与更新结果，安装包面板提供「本软件专有渠道 / 记事本安卓 / 鸿蒙 / 苹果版」及更新源修改；GitHub 安装包下载统一走 `gh-proxy.org` 加速反代 |
| 列表分页 | 消息通知、我的反馈、队内排行、积分流水使用原生 RecyclerView 触底分页：上拉加载更多 / 正在加载 / 没有更多了 / 失败点按重试；按主键去重、下拉刷新重置页码、切号丢弃旧响应 |
| 头条 | 今日积分 + 今日发布头条（分享/评论/点赞）信息卡；已过期筛选（本地归档 + 积分流水反查，按流水还原类型与媒体）并支持触底继续翻积分流水；新头条提醒；归档任务可继续查看、分享与上传 |
| 分享 | 「完成分享」先查积分流水已得渠道（微信 560 / 微博 561 / 其他渠道 565），中央面板中已得分渠道禁用；可单渠道补分或全部完成，只补缺失渠道、不重复打；一键分享先全量静默检测再逐篇补齐 |
| 通知与文档 | 正文 HTML 原生渲染含 `<img>` 图片块：占位加载、失败重试、点击全屏缩放；图片按 jsDelivr → gitmirror → 直连 → gh-proxy 多线路自动回退；更新源公告含界面截图；到期提醒 + 新头条提醒双开关，显示真实系统通知授权状态并引导开启 |
| 权限管理 | 按本应用实际声明与使用逐项自检：通知、指纹/面容/锁屏、系统照片选择器、网络访问、剪贴板；支持就地申请与跳转系统设置，并说明不申请短信、通讯录、定位、相机、麦克风、存储、设备动作、应用列表等权限 |
| 登录 | 短信 / 密码登录，图形验证码；忘记密码支持短信验证码重置与本机账号强制重置（8 位以上且含大小写字母与数字） |
| 账号簿 | 用户行点击打开账号详情面板：头像、姓名、工号复制、收录时间、队内排名与积分合计、删除 |
| 面板与配色 | 关闭动态取色，固定使用 Material 3 蓝白官方色板（深色模式自动切换），弹窗、BottomSheet、加载面板层级统一清晰 |
| 安全 | Keystore AES-GCM 保存密码；登录链路不带 Cookie；`-2` 仅失效当前 token 时登出；会话指纹防切号竞态；owner 反查防串号 |

## 界面

| 头条 | 统计 | 我的 |
| --- | --- | --- |
| ![头条](screenshots/tasks.png) | ![统计](screenshots/stats.png) | ![我的](screenshots/me.png) |

| 设置（二级页） | 安装包与更新 | 权限自检 | 完成分享 |
| --- | --- | --- | --- |
| ![设置](screenshots/settings.png) | ![更新](screenshots/update.png) | ![权限](screenshots/permissions.png) | ![分享](screenshots/share.png) |

| 头条详情 | 已过期筛选 | 消息通知 |
| --- | --- | --- |
| ![详情](screenshots/detail.png) | ![筛选](screenshots/filter.png) | ![消息](screenshots/notices.png) |

> 截图来自测试账号在 Android 14 模拟器上的真实登录环境（账号信息已脱敏显示）。

## 构建

环境：JDK 17、Android SDK Platform 35、Build Tools 35.0.0。

```bash
./gradlew :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

Gradle Wrapper 固定 8.9，使用腾讯云镜像并带官方 SHA-256 校验。签名读取根目录 `keystore.properties`（已 gitignore）；未配置时产出未签名包。

## 工程结构

```
app/src/main/java/com/ddh/jsbHelper/
  App.java / Prefs.java / Api.java / Util.java / Ui.java / ImageLoader.java
  LoginActivity.java / ForgotPasswordActivity.java
  MainActivity.java / TasksFragment.java / TaskAdapter.java
  FilterSheet.java / FixHistorySheet.java / TaskDetailSheet.java
  UploadActivity.java / ImageViewerActivity.java / ZoomImageView.java
  StatsFragment.java / FormActivity.java
  MeFragment.java / SettingsActivity.java / PermissionsActivity.java
  UpdateSheet.java / AccountsActivity.java / AccountBookActivity.java / AccountDetailSheet.java
  LockActivity.java / DocActivity.java
  FeedbackEditActivity.java / FeedbackDetailActivity.java
  ReminderReceiver.java / Demo.java
```

`Demo.java` 仅在 `BuildConfig.DEBUG` 且 Intent 显式携带 `demo=true` 时可启用，正式包在 R8 阶段裁剪，不包含任何演示绕过，也不包含测试账号或密码。
