<p align="center"><img src="./docs/images/tongjitap-icon.png" width="100" alt="TongjiTap のアイコン"></p>
<h1 align="center">循济 TongjiTap</h1>
<p align="center">指定したアプリの連続タップ、Wi-Fi タイマー、音楽の再生速度調整ができます。</p>

<p align="center"><a href="./README.md">简体中文</a> | <a href="./README.en.md">English</a> | <a href="./README.ja.md">日本語</a> | <a href="./README.de.md">Deutsch</a></p>

<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-ja.svg" width="264" height="60" alt="Android 版の APK をダウンロード"></a></p>
<p align="center"><a href="https://github.com/GPDdev/TongjiTap/releases/latest/download/tongjitap.apk"><img src="./docs/images/download-qr.png" width="225" height="225" alt="QR コードから最新版の TongjiTap Android APK をダウンロード"></a></p>
<p align="center">Android 8.0 以降対応。QR コードから最新版 1.2.0 をダウンロードできます。 ｜ <a href="https://tap.hachile.org/">公式サイト</a></p>

## 使い方

<table>
<tr><th>タップ</th><th>Wi-Fi</th><th>Stride</th><th>その他</th></tr>
<tr>
<td><img src="./docs/images/tap-1.2.0.png" width="220" alt="対象アプリとタップ手順の設定"></td>
<td><img src="./docs/images/wifi-1.2.0.png" width="220" alt="Wi-Fi タイマー"></td>
<td><img src="./docs/images/stride-1.2.0.png" width="220" alt="Stride のプレーヤーと速度調整"></td>
<td><img src="./docs/images/more-1.2.0.png" width="220" alt="バージョン、更新、環境設定"></td>
</tr>
</table>

### タップ

1. インストール済みのアプリから対象を選びます。WeChat、WeCom、システムアプリは対象外です。
2. この端末で撮った画面全体のスクリーンショットを読み込み、タップする位置を指定します。座標を直接入力したり、フローティングパネルで位置を指定したりすることもできます。各ステップで押し続ける時間と次の操作までの待ち時間を決め、全体の繰り返し回数を設定します。
3. 案内に従ってユーザー補助サービスを有効にし、フローティングパネルを開きます。対象のアプリに切り替え、位置を確認して「開始」をタップします。いつでも停止でき、対象のアプリを離れると自動で止まります。

### Wi-Fi

オンとオフのどちらに切り替えるかを選び、1～120 分のタイマーを設定します。タイマーは 1 回限りです。省電力設定によっては動作が遅れることがあります。

- Android 8 と 9 では、時間になると Wi-Fi が自動で切り替わります。
- Android 10 以降では、通知を許可してください。時間になったら通知をタップし、システム設定で切り替えます。

### Stride

「音楽を追加」から端末内の音声ファイルを選ぶか、網易雲音楽の公開プレイリストのリンクを貼り付けます。曲がなくても「サンプルのリズムを聴く」で操作を試せます。速度調整エリアを押したまま指を滑らせるか、プラスとマイナスのボタンで 0.05 倍ずつ調整します。音の高さを変えたくない場合は「速度変更時に音程を保つ」をオンにします。

Stride は [StrideTune](https://github.com/GPDdev/StrideTune) をベースにしており、バックグラウンド再生に対応しています。配信元の都合で再生できない曲もあります。

### その他

表示言語やテーマの変更、更新履歴の閲覧、アップデートの確認ができます。「更新の自動通知」をオンにすると、起動時に GitHub で新しいバージョンを確認します。ダウンロードするかどうかはその都度選べます。

## プライバシーとお問い合わせ

設定とライブラリは端末に保存されます。選んだスクリーンショットは端末内で処理し、コピーの保存やアップロードは行いません。画面のリアルタイム撮影や色の検出も行いません。ストリーミング再生時は音楽配信サービスに接続します。

QQ グループ **934139029**。不具合は、端末名、Android のバージョン、再現手順を添えて [Issue](https://github.com/GPDdev/TongjiTap/issues) でお知らせください。[開発者のサイト](https://home.hachile.org)

<details>
<summary>ソースからビルドする</summary>

JDK 17 または 21 と Android SDK 36 をインストールし、リポジトリのルートで `sh gradlew :app:assembleDebug` を実行します。Windows では `.\gradlew.bat :app:assembleDebug` を使います。デバッグ用 APK は `app/build/outputs/apk/debug/app-debug.apk` に生成されます。

</details>

ソースコードのライセンスは [Apache License 2.0](./LICENSE) です。[NOTICE](./NOTICE) と[サードパーティに関する表記](./THIRD_PARTY_NOTICES.md)もご覧ください。
