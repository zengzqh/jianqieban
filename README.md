# ClipBall — 悬浮剪切板

Android 悬浮剪切板应用源码（Kotlin），支持剪贴板历史、收藏和 WebDAV 同步。仓库还保留原 ZIP 中的 Web UI 源码。

## 获取 APK

推送到任意分支后，GitHub Actions 会自动构建 Debug 和 Release APK。构建成功后，在仓库的 **Actions → Build APK → 对应运行 → Artifacts** 下载 `ClipBall-apk`，其中包含：

- `ClipBall-debug.apk`：用于测试安装
- `ClipBall-release.apk`：Release 构建，使用 Debug 签名，方便直接安装；正式发布前请改用自己的签名密钥

也可以在 **Actions → Build APK → Run workflow** 手动构建。发布 `v*` 标签时，工作流还会把 APK 附加到 GitHub Release。

## 本地构建

需要 JDK 17、Android SDK 34 和 Gradle 8.7：

```bash
gradle assembleDebug
gradle assembleRelease
```

APK 输出路径：`app/build/outputs/apk/{debug,release}/`。

## 首次使用

1. 打开应用，授予悬浮窗权限并开启悬浮球。
2. 在其它应用复制文字，点击悬浮球查看剪贴板内容。
3. 如需云端同步，在应用内配置 WebDAV 地址、账号和密码。
