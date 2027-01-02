# QuietApp

指定したアプリを起動している間だけ、Android 端末のサイレントモード（DND / 通知の抑制）を自動で ON にし、他のアプリやホーム画面へ切り替えたら自動で解除するアプリです。

外部通信や画面内容の読み取りは一切行わず、すべて端末内で完結します。

## 主な機能

- **アプリ別の自動 DND 切替**
  - 対象アプリを ON/OFF で簡単に選択（検索・フィルター・システムアプリ表示に対応）
  - アプリごとに個別の DND モード（優先通知のみ / アラームのみ / 完全サイレント）やメモを設定可能
- **自動解除と安全ガード**
  - 対象アプリ以外が前面になったとき、または画面オフ時に自動解除
  - アプリ終了後の解除猶予（すぐ解除 / 3秒 / 10秒 / 30秒）を設定可能
  - 手動で DND を ON にしている場合は上書きせず維持
  - 通知シェードやキーボードなどの一時的な表示を無視するオプション
- **クイック設定タイル**
  - 通知シェードのクイック設定タイルから自動監視を一時停止 / 再開
- **切替履歴**
  - いつ・どのアプリで DND が切り替わったかを端末内（Room）に記録し、いつでも消去可能

## 必要な設定（初回セットアップ）

QuietApp を安定して動作させるため、ホーム画面の案内または「履歴・設定」から以下の設定を行ってください。

1. **サイレントモードへのアクセス（必須）**
   DND の自動 ON/OFF に使用します。
2. **使用状況へのアクセス（必須）**
   前面で起動中のアプリを判定するために使用します。
3. **バッテリー最適化を「制限なし」（必須）**
   省電力機能によってバックグラウンド監視や自動解除が停止しないようにするため、QuietApp を「制限なし」に設定してください。
4. **通知の表示（任意）**
   許可すると監視状態や「一時停止」ボタンを通知ドロワーに表示します。ステータスバーの監視アイコンを出したくない場合は、通知を許可せずに利用できます（監視自体は動作します）。

## プライバシーと使用権限

- **インターネット権限（`INTERNET`）は使用していません。** 外部へのデータ送信・広告・解析 SDK は一切含まれていません。
- ユーザー補助サービス（`AccessibilityService`）や `QUERY_ALL_PACKAGES` は使用していません。
- 使用する主な権限:
  - `ACCESS_NOTIFICATION_POLICY` — DND 状態の制御
  - `PACKAGE_USAGE_STATS` — 前面アプリの判定（`UsageStatsManager`）
  - `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` — ユーザー有効時の継続監視
  - `RECEIVE_BOOT_COMPLETED` — 端末再起動後の監視再開
  - `POST_NOTIFICATIONS` — 監視状態の通知表示（任意）

## 動作環境

- Android 7.0（API 24）以上（`targetSdk 37`）
- Android 15（API 35）以上では `AutomaticZenRule` を使用し、以前のバージョンでは `NotificationManager.setInterruptionFilter()` で動作します。

## 技術構成

- Kotlin / Jetpack Compose / Material 3
- Room（アプリ別ルール・切替履歴）
- DataStore Preferences（全体設定・DND セッション状態）
- Coil（アプリアイコン・背景アートワーク表示）
- Kotlin Coroutines / Flow / ViewModel

## ディレクトリ構成

```text
app/src/main/java/com/example/
├── MainActivity.kt               # エントリーポイント・ナビゲーション
├── QuietAppApplication.kt        # AppContainer 初期化
├── data/                         # Room / DataStore / リポジトリ
├── service/
│   ├── DndMonitorService.kt      # 常駐監視サービス
│   ├── ForegroundAppDetector.kt  # UsageEvents ベースの前面アプリ判定
│   ├── ZenRuleManager.kt         # DND ON/OFF（AutomaticZenRule / 従来API）
│   ├── DndMonitorTileService.kt  # クイック設定タイル
│   ├── BootReceiver.kt           # 再起動・更新時の自動再開
│   ├── MonitorRuntimeState.kt    # 実行時状態の共有
│   └── PermissionHelper.kt       # 権限確認・設定画面遷移
└── ui/
    ├── MainViewModel.kt          # 画面状態管理
    ├── components/               # 共通 UI コンポーネント
    ├── screens/                  # ホーム / アプリ / 履歴・設定
    └── theme/                    # Material 3 テーマ・タイポグラフィ
```

## ビルド方法

1. このリポジトリをクローンまたはダウンロードして **Android Studio** で開きます。
2. Gradle の同期完了後、以下からビルド・インストールできます。
   - 接続中の実機へ直接実行: **Run** ボタン
   - 配布用 APK 作成: **Build → Generate Signed App Bundle / APK → APK**

> **補足**: リリース署名の認証情報や API キーはリポジトリに含まれていません。`.env` やキーストアファイル（`*.jks`）は各自で管理してください。なお、ルートにある `debug.keystore.base64` はテストビルド用の共通デバッグ鍵です。

## 基本情報

- アプリ名: **QuietApp**
- パッケージ名（`applicationId`）: `com.aistudio.quietapp.kvrzmp`
- 現在のバージョン: `0.0.3`（`versionCode: 11`）
