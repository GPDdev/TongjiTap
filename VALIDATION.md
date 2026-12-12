# 循济 1.2.0 验证记录

2026-12-13，Android 正式版。包名 `org.hachile.tongjitap`，版本码 8。

| 检查 | 结果 |
| --- | --- |
| 单元测试和静态检查 | 27 项通过，Release Lint 无错误和警告 |
| APK | 签名证书与 1.0.1 一致，通过 16 KB 对齐检查 |
| 旧版升级 | Android 8、16 模拟器均从 1.0.1 覆盖安装。UID 保持不变，Android 16 沿用配置中的 13 次循环 |
| 连点器 | 在独立计数器应用中用悬浮窗选点，按 13 次循环执行。再次运行后回到桌面，面板显示已停止 |
| Wi-Fi | Android 8 实测定时关闭、打开和取消。Android 16 实测倒计时到期后发出通知，点开进入系统网络面板 |
| 随步 | Android 16 播放示例节拍，系统媒体会话报告 1.05 倍，调速和暂停可用 |
| 设备回归 | 在隔离的 Android 8 调试环境检查应用筛选、旧配置读取和正式版更新条件 |

## 复查

使用 JDK 17 与 Android SDK 36。以下命令供已配置开发环境的维护者使用。

```powershell
./scripts/gradle.ps1 :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
./scripts/gradle.ps1 :app:assembleDebug :app:assembleDebugAndroidTest :fixture:assembleDebug
```

正式包用 `scripts/smoke-release.py` 在项目模拟器上安装检查。上线后加 `--verify-live` 查询 GitHub 最新版本。调试测试用 `scripts/check-device.py --serial <项目模拟器序列号>`，请使用独立调试设备。

测试使用 AOSP 模拟器，未在实体手机上验证厂商省电策略、外部音乐服务和蓝牙耳机。
