# RAF Capsule OS

<p align="center">
  <strong>🌐 言語:</strong>
  <a href="README.md">English</a> •
  <a href="README-in.md">Bahasa Indonesia</a> •
  <a href="README-ja.md"><strong>日本語</strong></a> •
  <a href="README-ko.md">한국어</a> •
  <a href="README-zh.md">简体中文</a> •
  <a href="README-es.md">Español</a>
</p>

<p align="center">
  <strong>Android 13–17向けダイナミックカメラカットアウト・カプセル＆インタラクティブオーバーレイ</strong><br/>
  Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • AGSLシェーダー • Shizuku • Clean Architecture
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="Version v1.10.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/Languages-14%20言語-9C27B0" alt="14 Languages" />
</p>

**RAF Capsule OS** は、スマートフォンのフロントカメラ周囲を **縦画面・横画面の両方** で滑らかに動作するインタラクティブなカプセルUIへと進化させます。VSYNC同期のスプリング物理演算、AGSLニューロングローシェーダー、繊細な連続ハプティクス、純粋なKotlinステートコーディネーターを搭載しています。

---

## ビジュアルショーケース

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="メディアプレーヤー" width="100%" /><br/>
      <strong>メディアプレーヤー＆リアルタイム時計</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/media-lyrics.gif" alt="同期歌詞" width="100%" /><br/>
      <strong>リアルタイム同期歌詞（LRC）</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="独立ステータスバブル" width="100%" /><br/>
      <strong>独立ステータスバブル＆リキッドモーフ</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/now-brief.gif" alt="Now Brief" width="100%" /><br/>
      <strong>Now Brief クイックハブ</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="音量ミキサー" width="50%" /><br/>
      <strong>刷新されたM3 Expressive音量ミキサー</strong>
    </td>
  </tr>
</table>

### 横画面モード機能

| 機能 | 横画面での動作 |
|---|---|
| **サイドベゼル縦型ピル** | 回転したカメラ位置に追従し、縦向きのコンパクトピルとして表示 |
| **縦型ステータスバブル** | 縦ドットインジケーターと縦スワイプ切替に対応した独立バブル |
| **フルハイト展開カード** | 均等パディング・横方向ブラーグラデーション・ライト用正方形例外に対応 |
| **横画面専用ジェスチャー** | 横スワイプで開閉、縦スワイプでカードやメディアセッションを切替 |
| **カメラ横ライブバー** | アプリアイコン＋名前、秒表示付き時計、カレンダー起動付き日付を表示 |

---

## 主な機能

- **3段階ダイナミックカプセル（縦・横両対応）**: カメラ周囲のバッテリーリング、コンパクトピル（縦画面は横長・横画面は縦長）、角丸半径をカスタマイズ可能なフロストブラー展開カード（`0–56 dp` / 自動検出）。
- **完全横画面モード**: 回転したカメラ位置に追従し、縦型ピル、縦型ステータスバブル＆縦ドットインジケーター、フルハイトカード、横スワイプ開閉・縦スワイプ切替に対応。
- **カメラ横ライブバー**: 展開カード上部でアプリアイコン＋名前、秒表示付き時計、カレンダーアプリを起動できる日付表示を無駄なく配置。
- **独立ステータスバブル**: ライト、テザリング、ライブアクティビティ、機内モード、サイレント、バッテリーセーバー、VPN、マナー/バイブ、データセーバーの9種に対応。
- **アイドル操作改善・ショートカット直接遷移・アルバム発光・アニメーションスタジオ（v1.8.0）**: アイドル時のカメラリングをタップすると **Now Brief** が即座に開き、長押しまたはスワイプで **バッテリー** → **アプリショートカット** の順に水平カルーセルが表示され設定時間後に自動で閉じます。未登録時のショートカットカードには設定画面へ直接移動する **アプリを追加** ボタンを追加。アルバム発光は角丸シルエットに正確にフィットし、放射状リップルを削除、再生/一時停止クッキーボタンは再生状態のみで形状変更（ビートは回転速度のみ制御）。新しい **アニメーションスタジオ** 画面で4スタイル、穏やかな速度、ドット密度、内外強度、オーラ広がり、表示/終了時間、**表示テスト** / **終了テスト** を調整できます。
- **スムーズなAGSLシェーダー＆オーディオ同期（v1.7.1）**: Android純正 `Visualizer` (`audioSessionId = 0`)、3バンドFFT、フレーム0から滑らかに流れるドットニューロンとカラーリボン、展開メディアプレーヤーのビート連動シルクウェーブ＆放射状ショックウェーブ、IGNディザリングを搭載。
- **シンプルな設定構成**: グロープリセット、ビート感度、タップ同期キャリブレーター、Bluetooth機器別プロファイル、スマートドライブモードを削除（v1.6/v1.7のJSONバックアップは引き続きインポート可能）。
- **メディア＆Now Brief改善**: 大きくなった **`38 dp` シークバー**、ライブ残り時間表示付き**スリープタイマー**（`オフ → 15分 → 30分 → 60分 → オフ`）、Now Brief音量スライダー上の**アプリショートカット**ボタン＆**フル音量ミキサー**展開ボタン、アプリ別通知ルール、Android SAF **JSONバックアップ・復元**。
- **マルチアセット・ライブ相場ティッカー（既定オフ・最大10銘柄）**: カテゴリタブ（`すべて` / `貴金属` / `暗号資産` / `米国株` / `指数・為替`）、既定リストに**金 (`GC=F`)・銀 (`SI=F`)**を収録、追加前のライブ検証、左右バランスの取れた水平ピル、State 3の**端から端までスクロール可能なチップ**、省電力制御（`ConnectivityManager` オフライン検知、WS ping `45秒`、Yahoo更新 `30秒`、UI更新 `500ms`、QS/ロック/全画面での即時切断、非表示 `30秒` 自動切断）。
- **共有要素遷移・純正M3触覚・`?`ヘルプ**: Pro機能画面に `sharedBounds` 遷移を導入。純正 Material 3 Expressive の外観のまま、押下/解放ハプティクス（`VirtualKey`/`GestureEnd`）とスイッチ触覚（`ToggleOn`/`ToggleOff`）、全メニューのTopAppBarに **`?` ヘルプガイド**を搭載。
- **スワイプ式アプリショートカット**: カメラピルをスライド（またはNow Briefボタンをタップ）して最大 **2行・10アプリ** のクイック起動グリッドを表示。
- **アプリ内自動アップデート（GitHub Releases）**: オーバーレイサービス内でダウンロードし、アプリを閉じても **Live Activity プログレスバー** で継続。HTTPS許可リスト、ダウングレード防止、**SHA-256検証**、**APK署名証明書ピンニング** に対応し、限定 `FileProvider` 経由でインストールします。
- **メディアプレーヤー＆新音量ミキサー**: マルチセッション切替、LRC同期歌詞、オーディオ出力切替、ワンタップミュート＆パーセント表示付きフロスト音量ミキサー。
- **フルスクリーン権限ハブ＋Shizuku＋Xiaomi HyperOS対応**: PC不要の **Shizuku** ワンタップ権限付与、ADB手順コピー、Xiaomi/Redmi/POCO端末専用のクラッシュ保護とバックグラウンド許可ショートカット。

- **v1.10.0 新機能 — 更新バブル・テーマアイコン・スライダー同期・ショートカット＆カスタムビュー改善**: 利用可能なアプリ更新を独立ステータスバブルに表示（**アップデートを取得** / **あとで** カード付き、初期設定オン）。アルバムアートを除きカプセル内の全アプリアイコンを Material You カラーで着色する **テーマアイコン**（初期設定オフ）を追加。音量・明るさ・ライト・メディアシークバー・Now Brief のスライダーの巻き戻りを解消。カテゴリ消失・ドラッグ影形状・アイコン背景除去・上揃え・タブの1:1ドラッグ追従、カスタムビューの全入力欄クリア（`X`）ボタン＆入力順乱れ修正、カレンダー日付のアプリ言語連動、Pro横画面の上余白調整を実施。
- **v1.9.0 新機能 — 単一ハプティクス・複数カテゴリ＆並び替えショートカット・24時間通知履歴・カスタムビュー・HyperOS/中国OEM互換性**: ボタン/スイッチの二重振動解消と再生クッキーボタン回転時のクリップ修正。最大 **8カテゴリ×10アプリ** の長押しドラッグ並び替えと、複数カテゴリ時の YouTube 風リキッドタブ（`HorizontalPager`）を追加。端末内保存・検索対応の **24時間通知履歴**、アイコン/文字/バナー/最大3アクションボタン対応の **カスタムビュー**、中国ROM向け直接 `WindowManager.addView` ホストと実行時互換性チェック、非表示時にWebSocketを切断する **相場ティッカー横長表示スケジュール**（`常時`/`10秒`/`15秒`/`30秒`/`1分`）、ローディング表示、プレビュー高さ拡大、Pro画面の横向き2カラム、統一スクロール上部シャドウ、ホーム設定カードの右矢印ナビ化に対応。

**主要スタック (v1.9.0)**: Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

---

## インストールと権限設定

1. [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest) から最新の `app-release.apk` をダウンロードしてインストールします（`adb install -r app-release.apk` 推奨）。
2. アプリ内の **権限とセットアップ** 画面から「ユーザー補助」と「通知アクセス」を許可します。
3. 追加の任意権限: **`REQUEST_INSTALL_PACKAGES`**（アプリ内アップデートのシステムインストーラー起動時のみ使用・限定 `FileProvider` 経由）。
4. システムの重複ヘッドアップ通知を非表示にする `WRITE_SECURE_SETTINGS` およびビート連動ビジュアライザー用 `RECORD_AUDIO` の付与：
   - **Shizuku（PC不要）**: [Shizuku](https://shizuku.rikka.app/) をワイヤレスデバッグで起動し、アプリ内で **Shizukuで付与** をタップ。
   - **ADB**:
     ```bash
     adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
     adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
     adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
     adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
     ```

---

### アンインストール前のAndroid設定リセット（ADB）

RAF Capsule OSは動作中、システムの標準フローティング通知ポップアップ（`heads_up_notifications_enabled = 0`）を抑制してカプセル内に通知を表示します。アプリをアンインストールする前（または削除後にシステム通知ポップアップが表示されなくなった場合）は、以下のADBコマンドでAndroidの設定をデフォルトに戻してください：

```bash
# システム標準のヘッドアップ通知ポップアップを再有効化
adb shell settings put global heads_up_notifications_enabled 1

# （任意）ステータスバーアイコン非表示設定を変更していた場合にリセット
adb shell settings delete secure icon_blacklist
```

*(ヒント：アンインストール前にアプリ内で「システムのヘッドアップ通知を非表示」をオフにするか、ユーザー補助サービスを一時停止・無効化することでも自動的に復元されます。)*
