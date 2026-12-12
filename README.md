<p align="center"><img src="./docs/images/tongjitap-icon.png" width="100" alt="循济图标"></p>
<h1 align="center">循济 TongjiTap</h1>
<p align="center">在指定应用里连点，定时开关 Wi-Fi，随手调节音乐倍速。</p>

<p align="center"><a href="./README.md">简体中文</a> | <a href="./README.en.md">English</a> | <a href="./README.ja.md">日本語</a> | <a href="./README.de.md">Deutsch</a></p>

<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download.svg" width="224" height="60" alt="下载安卓版"></a></p>
<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-qr.png" width="225" height="225" alt="扫码下载最新版循济 Android APK"></a></p>
<p align="center">Android 8.0 及以上，扫码下载最新版 1.2.0 ｜ <a href="https://tap.hachile.org/">官网</a></p>

## 怎么用

<table>
<tr><th>连点</th><th>Wi-Fi</th><th>随步</th><th>更多</th></tr>
<tr>
<td><img src="./docs/images/tap-1.2.0.png" width="220" alt="选择应用，设置点击步骤"></td>
<td><img src="./docs/images/wifi-1.2.0.png" width="220" alt="设置 Wi-Fi 倒计时"></td>
<td><img src="./docs/images/stride-1.2.0.png" width="220" alt="随步播放器和调速盘"></td>
<td><img src="./docs/images/more-1.2.0.png" width="220" alt="版本、更新与偏好设置"></td>
</tr>
</table>

### 连点

1. 从手机上已安装的应用中选择一个目标。微信、企业微信和系统应用不支持连点。
2. 导入这台手机的完整截图，在图上选点。也可以手动输入坐标，或用悬浮窗选点。再设置每一步按多久、等多久，以及整组重复几次。
3. 按提示开启无障碍服务，打开悬浮面板。切回目标应用，确认位置后点「开始」。你可以随时停止，离开目标应用也会自动停止。

### Wi-Fi

选好开启或关闭，设置 1 到 120 分钟的倒计时。计时结束后不会重复执行。系统省电设置可能会延迟触发。

- Android 8 和 9 到时自动切换 Wi-Fi。
- Android 10 及以上请允许通知。到时点开通知，在系统设置里确认切换。

### 随步

点「添加音乐」导入本地音频或粘贴网易云音乐公开歌单链接。手边没有音乐时，可以先点「试听示例节拍」。按住调速盘滑动就能改变速度。点加减按钮，每次微调 0.05 倍。需要变速不变调时，打开「变速时保持原音调」。

随步基于 [StrideTune](https://github.com/GPDdev/StrideTune)，支持后台播放。在线歌曲能否播放取决于平台授权。

### 更多

切换语言和明暗主题，查看更新记录，或手动检查更新。打开「自动更新提醒」后，循济会在启动时向 GitHub 检查新版本，由你决定是否下载。

## 隐私与反馈

设置和曲库保存在手机上。连点只处理你选的截图，不保存副本、不上传，也不会实时截屏或识别屏幕颜色。在线播放会连接音乐平台。

QQ 交流群 **934139029**。遇到问题可以[提交 Issue](https://github.com/GPDdev/TongjiTap/issues)，请附上机型、Android 版本和复现步骤。[开发者主页](https://home.hachile.org)

<details>
<summary>从源码构建</summary>

安装 JDK 17 或 21 和 Android SDK 36，在仓库根目录运行 `sh gradlew :app:assembleDebug`。Windows 使用 `.\gradlew.bat :app:assembleDebug`。调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。

</details>

源码采用 [Apache License 2.0](./LICENSE)。参见 [NOTICE](./NOTICE) 和[第三方声明](./THIRD_PARTY_NOTICES.md)。
