# 植屿（ZhiYu）

100% 单机离线的治愈系 Android 屏幕陪伴与植物养成应用，基于 **Kotlin + Jetpack Compose + Material 3 + Room** 原生构建。

- **精准口径**：仅统计手机解锁亮屏且处于前台的应用运行时长，自动过滤桌面与系统应用。
- **非惩罚五维生长**：学习与效率（青叶枝）、社交通讯（暖花簇）、影音娱乐（霞露果）、游戏（奇藤芽）、新闻阅读与工具（磐根脉），永不枯萎、永不扣分。
- **纯本地隐私安全**：不声明联网权限，不上传任何使用记录。

## GitHub Actions 自动打包 APK

本项目已配置 `.github/workflows/build-apk.yml`（因本项目为纯原生 Android 工程而非 Capacitor/Web 项目，已按避坑指南精简掉 Node.js 与 `npx cap sync` 步骤，并保留了所有核心避坑策略）：

- 统一使用 **JDK 21 (`temurin`)**。
- 直接复用 `ubuntu-latest` 预装 `$ANDROID_HOME`，静默接受 SDK 许可协议，不引入第三方 `setup-android` Action。
- 构建前自动从 `debug.keystore.base64` 还原被 `.gitignore` 忽略的 `debug.keystore`（含 `keytool` 兜底）。
- 执行 `chmod +x ./gradlew && ./gradlew :app:assembleDebug --stacktrace` 输出产物。

### 下载与安装

1. 打开 GitHub 仓库 → **Actions** → 选中 **Build Android APK**。
2. 推送代码到 `main` / `master` 分支，或手动点击 **Run workflow** 触发构建。
3. 构建完成后在底部 **Artifacts** 区域下载 **`zhiyu-debug-apk`**，解压即可获得 `app-debug.apk`。
