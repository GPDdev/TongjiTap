<p align="center"><img src="./docs/images/tongjitap-icon.png" width="100" alt="TongjiTap icon"></p>
<h1 align="center">TongjiTap 循济</h1>
<p align="center">Repeat taps in a chosen app, set a Wi-Fi timer, and adjust music playback speed.</p>

<p align="center"><a href="./README.md">简体中文</a> | <a href="./README.en.md">English</a> | <a href="./README.ja.md">日本語</a> | <a href="./README.de.md">Deutsch</a></p>

<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-en.svg" width="224" height="60" alt="Download Android APK"></a></p>
<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-qr.png" width="225" height="225" alt="Scan to download the latest TongjiTap Android APK"></a></p>
<p align="center">Android 8.0 or later. Scan to download version 1.2.0. ｜ <a href="https://tap.hachile.org/">Website</a></p>

## Getting started

<table>
<tr><th>Tap</th><th>Wi-Fi</th><th>Stride</th><th>More</th></tr>
<tr>
<td><img src="./docs/images/tap-1.2.0.png" width="220" alt="Target app and tap sequence"></td>
<td><img src="./docs/images/wifi-1.2.0.png" width="220" alt="Wi-Fi countdown"></td>
<td><img src="./docs/images/stride-1.2.0.png" width="220" alt="Stride player and speed controls"></td>
<td><img src="./docs/images/more-1.2.0.png" width="220" alt="Version, updates, and preferences"></td>
</tr>
</table>

### Tap

1. Pick an installed app. WeChat, WeCom, and system apps are excluded.
2. Choose tap points on an uncropped screenshot from this phone, enter coordinates, or mark points with the floating controls. Set the hold time and pause for each step, then choose how many times to repeat the sequence.
3. Enable the accessibility service when prompted and open the floating controls. Switch to the chosen app, check the positions, and tap **Start**. You can stop at any time. Leaving the app also stops the sequence.

### Wi-Fi

Choose whether to turn Wi-Fi on or off and set a one-time timer for 1 to 120 minutes. Battery saving settings may delay it.

- On Android 8 and 9, Wi-Fi switches automatically when the timer ends.
- On Android 10 and later, allow notifications. When the timer ends, tap the notification and confirm the change in system settings.

### Stride

Tap **Add music** to import local audio or paste a public NetEase Cloud Music playlist link. To try the controls right away, tap **Play a sample beat**. Press and drag the speed control, or use the plus and minus buttons to adjust by 0.05× at a time. Turn on **Preserve pitch when changing speed** to keep voices and instruments in key.

Stride is based on [StrideTune](https://github.com/GPDdev/StrideTune) and supports background playback. Some tracks may be unavailable for streaming.

### More

Change the language or theme, read the changelog, or check for updates. With **Automatic update reminders** enabled, TongjiTap checks GitHub at launch. You choose whether to download the update.

## Privacy and feedback

Settings and the library stay on your phone. TongjiTap processes the screenshot you select on your phone, without saving a copy or uploading it. It doesn’t capture the live screen or scan for colors. Streaming connects to the music provider.

Join QQ group **934139029** or [open an issue](https://github.com/GPDdev/TongjiTap/issues) with your phone model, Android version, and steps to reproduce the problem. [Developer’s website](https://home.hachile.org)

<details>
<summary>Build from source</summary>

With JDK 17 or 21 and Android SDK 36 installed, run `sh gradlew :app:assembleDebug` from the repository root. On Windows, run `.\gradlew.bat :app:assembleDebug`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.

</details>

Source code is available under the [Apache License 2.0](./LICENSE). See [NOTICE](./NOTICE) and [third-party notices](./THIRD_PARTY_NOTICES.md).
