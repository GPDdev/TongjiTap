<p align="center"><img src="./docs/images/tongjitap-icon.png" width="100" alt="TongjiTap-App-Symbol"></p>
<h1 align="center">循济 TongjiTap</h1>
<p align="center">Wiederhole Tippfolgen in einer App, stelle einen WLAN-Timer ein und ändere das Musiktempo.</p>

<p align="center"><a href="./README.md">简体中文</a> | <a href="./README.en.md">English</a> | <a href="./README.ja.md">日本語</a> | <a href="./README.de.md">Deutsch</a></p>

<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-de.svg" width="264" height="60" alt="Android-APK herunterladen"></a></p>
<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-qr.png" width="225" height="225" alt="QR-Code zum Download der neuesten TongjiTap-APK für Android"></a></p>
<p align="center">Ab Android 8.0. QR-Code scannen und Version 1.2.0 herunterladen. ｜ <a href="https://tap.hachile.org/">Website</a></p>

## Erste Schritte

<table>
<tr><th>Tippen</th><th>Wi-Fi</th><th>Stride</th><th>Mehr</th></tr>
<tr>
<td><img src="./docs/images/tap-1.2.0.png" width="220" alt="App auswählen und Tippfolge festlegen"></td>
<td><img src="./docs/images/wifi-1.2.0.png" width="220" alt="WLAN-Timer"></td>
<td><img src="./docs/images/stride-1.2.0.png" width="220" alt="Stride mit Wiedergabe und Temporegler"></td>
<td><img src="./docs/images/more-1.2.0.png" width="220" alt="Version, Updates und Einstellungen"></td>
</tr>
</table>

### Tippen

1. Wähle eine installierte App aus. WeChat, WeCom und System-Apps sind ausgeschlossen.
2. Markiere die Positionen auf einem vollständigen Screenshot von diesem Gerät. Alternativ kannst du die Koordinaten eingeben oder die Positionen im schwebenden Bedienfeld auswählen. Lege für jeden Schritt fest, wie lange die App die Stelle gedrückt hält und wie lange sie anschließend wartet. Wähle dann die Anzahl der Wiederholungen.
3. Aktiviere bei Aufforderung den Bedienungshilfedienst und öffne das schwebende Bedienfeld. Wechsle zur gewählten App, prüfe die Positionen und tippe auf **Starten**. Du kannst die Folge jederzeit stoppen. Sie endet auch, sobald du die App verlässt.

### Wi-Fi

Wähle, ob sich das WLAN ein- oder ausschalten soll. Stelle den Timer einmalig auf 1 bis 120 Minuten. Der Energiesparmodus kann die Ausführung verzögern.

- Unter Android 8 und 9 schaltet der Timer das WLAN automatisch um.
- Ab Android 10 musst du Benachrichtigungen erlauben. Tippe nach Ablauf des Timers auf die Benachrichtigung und bestätige die Änderung in den Systemeinstellungen.

### Stride

Tippe auf **Musik hinzufügen**, um lokale Audiodateien auszuwählen oder einen Link zu einer öffentlichen Playlist von NetEase Cloud Music einzufügen. Mit **Beispielrhythmus abspielen** kannst du den Regler sofort ausprobieren. Halte den Regler gedrückt und ziehe ihn oder ändere das Tempo mit Plus und Minus in Schritten von 0,05×. Aktiviere bei Bedarf **Tonhöhe beim Tempowechsel beibehalten**.

Stride basiert auf [StrideTune](https://github.com/GPDdev/StrideTune) und spielt Musik auch im Hintergrund ab. Manche Titel lassen sich beim Anbieter nicht streamen.

### Mehr

Hier kannst du die Sprache und das Farbschema ändern, den Versionsverlauf lesen oder nach Updates suchen. Wenn du **Automatische Updatehinweise** aktivierst, prüft TongjiTap beim Start auf GitHub, ob eine neue Version verfügbar ist. Du entscheidest, ob du sie herunterladen möchtest.

## Datenschutz und Kontakt

Einstellungen und Mediathek bleiben auf deinem Gerät. TongjiTap verarbeitet den gewählten Screenshot lokal, speichert keine Kopie und lädt das Bild nicht hoch. Die App erfasst den Bildschirm nicht live und erkennt keine Bildschirmfarben. Beim Streaming verbindet sie sich mit dem Musikanbieter.

QQ-Gruppe **934139029**. Melde Probleme bitte als [Issue](https://github.com/GPDdev/TongjiTap/issues) mit Gerätemodell, Android-Version und Schritten zum Nachstellen. [Website des Entwicklers](https://home.hachile.org)

<details>
<summary>Aus dem Quellcode bauen</summary>

Installiere JDK 17 oder 21 und das Android SDK 36. Führe im Stammverzeichnis des Repositorys `sh gradlew :app:assembleDebug` aus, unter Windows `.\gradlew.bat :app:assembleDebug`. Die Debug-APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`.

</details>

Der Quellcode steht unter der [Apache-Lizenz 2.0](./LICENSE). Siehe [NOTICE](./NOTICE) und [Hinweise zu Drittanbietern](./THIRD_PARTY_NOTICES.md).
