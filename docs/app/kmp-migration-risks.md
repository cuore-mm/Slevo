# SlevoのKMP・iOS移行で障壁となる要素

[KMP移行計画](kmp-migration-plan.md)に対応する技術調査メモ。調査時点は `04abe23e`。
依存関係は [バージョンカタログ](../../gradle/libs.versions.toml)と [Androidアプリのビルド設定](../../app/build.gradle.kts)を参照。
以下はソースと依存関係から判断したリスク。iOSで確認した範囲は[フェーズ0の検証結果](kmp-verification-results.md)、レビュー後の優先順位と採用判断は[移行計画](kmp-migration-plan.md)を参照。

## 最初に検証する掲示板固有の処理

| 障壁 | 現在の実装 | iOSで確認すること |
|---|---|---|
| Shift_JISの読み込み | `BoardRemoteDataSourceImpl` と `DatRemoteDataSourceImpl` がJavaの `Charset` で変換する | FoundationやCore Foundationの変換結果をAndroid版と比較する。CP932との差が出やすい波ダッシュ、丸数字、異体字、不正なバイト列を含める |
| レス投稿・スレ立て | `PostRemoteDataSourceImpl` と `ThreadCreateRemoteDataSourceImpl` がShift_JISの `FormBody` を2段階で送る | 初回と確認後のフォームをバイト単位で比較する。空白、記号、絵文字、数値文字参照、変換不能文字を含める |
| DATの差分更新 | キャッシュのバイト数から1を引いた位置を `Range` に指定する | 圧縮や自動デコードで位置がずれないか確認する。200、206、304、416の各応答後に全文取得と比較し、レスの重複や欠落を検出する |
| Cookieの永続化 | `PersistentCookieJar` のほか、Repository、DataStore、バックアップも `okhttp3.Cookie` に依存する | Domain、Path、HostOnly、Secure、有効期限を保持する。再起動後と復元後に送信対象を比較し、OS側のCookie管理との二重送信を確認する |
| HTML解析 | `PostParser` と `BbsMenuDataSourceImpl` がJsoupを使用する | 壊れたタグ、`<br>`、空白、文字参照、リンク、板URLの解析結果をAndroid版と比較する |
| 投稿時刻の精度 | `FiveChPostReceiptParser` と `OwnPostDateParser` が `BigDecimal` を使用する | 秒の小数部と丸め境界で自分の投稿を正しく判定できるか確認する。整数演算かKMP対応の十進数実装を検討する |

## ライブラリの移行可否

### 現行の実装をそのまま `commonMain` に移せないもの

Android専用の依存は `androidMain` や `app/` に残せる。共有コードの引数や戻り値に専用の型が現れる場合は、先にその型を切り離す。

| 依存 | 影響範囲 | 移行候補・注意点 |
|---|---|---|
| Hilt 2.59.1、Hilt Navigation Compose 1.2.0、`javax.inject` | Application、DIモジュール、ViewModel、Repository、DataSource | 手動DI、Koin、Kotlin Inject、Metro。画面ごとのViewModelの寿命とDBの共有範囲を確認する |
| OkHttp 4.12.0、HttpLoggingInterceptor | HTTP、フォーム、Cookie、ログ | Ktor ClientとLogging。AndroidはOkHttp、iOSはDarwinでリダイレクトや圧縮の差を検証する |
| Moshi 1.15.2、Kotlinアダプター、コード生成 | API応答、保存データ、バックアップ | `kotlinx.serialization`。欠損キー、明示的な `null`、既定値、列挙値の互換性を確認する |
| Jsoup 1.17.2 | レス本文、板メニュー | Ksoupを既存のHTML入力で評価する |
| Activity Compose、Core KTX、AndroidX Browser | 画面起動、権限、外部アプリ連携 | OS別に実装し、結果を共有画面へ渡す |
| Coil 3.3.0のOkHttp連携とGIFデコーダー | 画像取得、アニメーション再生 | CoilのKtor連携とiOS対応デコーダーを個別に検証する |
| Telephoto `zoomable-image-coil3` 0.18.0 | ピンチ、ダブルタップ、画像ページ切り替え | [現行版の公開メタデータ](https://repo.maven.apache.org/maven2/me/saket/telephoto/zoomable-image-coil3/0.18.0/zoomable-image-coil3-0.18.0.module)にはAndroid向けのみ。巨大画像の部分デコードとCoil連携を持つZoomImageを第一候補としてZoomableと比較する |

### KMP対応と現行コードの互換性を分けて確認するもの

| 依存 | 障壁・確認事項 |
|---|---|
| Compose BOM 2026.02.00、Material 3 1.5.0-alpha14 | CMPで利用できるバージョンと合わせる。特に `ExperimentalMaterial3ExpressiveApi`、ツールバー、ツールチップ、アイコンを確認する |
| Navigation Compose 2.8.9、Lifecycle 2.6.1 | KMP対応の依存に更新する。戻る操作、タブ別の履歴、画面復元、ViewModel取得を確認する |
| Room 2.7.0 | Room自体はKMP対応。DB生成、Driver、Migration、Callback、KSPの設定は移行が必要 |
| Preferences DataStore 1.2.1 | OSごとに保存先を決める。Androidの既存ファイル名と設定キーを維持する |
| Coil Compose 3.3.0 | 画像表示に加え、サムネイル生成で使うAndroid Graphicsと画像保存処理を分離する |
| LazyColumnScrollbar 2.2.0 | 現行版のiOS対応は未確認。`SlevoScrollbarSettings` の操作感を再現できる版か自作実装を検討する |
| Haze、Reorderable | 実機でぼかし描画、ドラッグ、スクロールとの競合を確認する |
| AboutLibraries 13.2.1 | `R.raw.aboutlibraries` に固定した生成先と読み込み方法を変更する |

Coroutines、Flow、`kotlinx.serialization`、Kermitは共有コードでも利用できる。Android固有のDispatcher設定やログ出力先は呼び出し側で確認する。

## JVM・Android固有API

| 現在のAPI | 影響と移行候補 |
|---|---|
| `java.io.File`、ストリーム、`java.util.zip` | Okioやkotlinx-ioでファイル操作を共通化する。ZIPの作成・展開には別途対応ライブラリかOS別実装が必要 |
| `java.time`、`java.text`、`Locale` | `kotlin.time`、kotlinx-datetime、OS別の書式設定を使い分ける。タイムゾーンと日本語の日付表示を確認する |
| `java.net`、`android.net.Uri` | HTTPのURLと端末内のファイル参照を区別する。KtorのURL処理で既存のエスケープを二重変換しないか確認する |
| `java.util.regex.Pattern` | Kotlinの `Regex` でリンク抽出やNG判定の差を確認する |
| `java.security.MessageDigest` | 復元結果の識別に使うハッシュの入力と出力形式を維持する |
| `R.string`、drawable、raw | Compose Multiplatform Resourcesへ移す。文字列の書式、ベクター画像、生成リソースを確認する |
| `BuildConfig.IMGBB_API_KEY` | iOSのビルド設定からも画像投稿用の値を渡す。実際のキーはリポジトリに含めない |

## 既存データを失うリスク

- **Roomの更新**：`AppDatabase` はバージョン12。1から12までのMigrationと `DatabaseCallback` を `SQLiteConnection` 向けに移す際は、既存DBの更新と新規作成を別々に検証する。
- **バックアップの作成と検証**：`DatabaseBackupExporter` と `BackupDatabaseValidator` はAndroidのSQLite APIに依存する。書き込み中のエクスポートでも一貫したDBを取り出せるか確認する。
- **復元途中の中断**：`PendingRestoreMigrationWrapper` と `PendingRestoreDataStoreWriter` はDBと設定を別々に扱う。復元中にアプリを終了し、再起動後に履歴、設定、タブ、Cookieが矛盾しないか確認する。
- **旧形式との互換性**：通常のDB更新とバックアップ復元では対応範囲が異なる。現行の復元対象はDBバージョン2以降。旧Android版のZIPを使い、OS間の相互復元とは別に検証する。

## iOSで同じ操作を提供する際の制約

| 機能 | 障壁と対応候補 |
|---|---|
| [外部URLからの起動](url-handling.md) | AndroidのIntent Filterと異なり、Universal Linksには対象ドメインの協力が必要。第三者の掲示板URLにはShare ExtensionやURL貼り付けを検討する |
| HTTPの掲示板と画像 | App Transport Security（ATS）が平文HTTPや古いTLSの接続を制限する。ユーザー追加の掲示板も含めて対応範囲を決める |
| 証明書の信頼性 | iOSの自動テストで実サーバーへの差分取得時に `-1202` が発生した。ATSの例外設定とは別に、証明書チェーンと実行環境の信頼設定を調べる |
| 投稿結果とブラウザ | `ResponseWebViewDialog` の代替はWKWebView、Custom Tabsの代替はSFSafariViewController。文字コードとリンク遷移を確認する |
| [レス一覧](thread-response-list.md)と画像ビューア | 画面端の戻る操作と横スワイプ、ズーム、タブ操作が競合し得る。キーボード表示時の投稿欄も実機で確認する |
| 画像選択、保存、共有、コピー | MediaStore、FileProvider、IntentをPhotosPicker、PhotoKit、共有シート、UIPasteboardに置き換える |
| ファイル選択 | AndroidのStorage Access Frameworkと `ContentResolver` に代わり、UIDocumentPickerとFileManagerでバックアップを扱う |
| 音声検索、振動、アプリ設定 | Speech、UIKitの触覚フィードバック、設定画面への遷移をOS別に実装する。権限拒否時の操作を確認する |
| 返信通知と自動更新 | UserNotificationsの通知許可とバックグラウンドでのレス取得は別の制約を受ける。一定間隔での取得を前提にしない |
| App Store審査 | [ガイドライン1.2](https://developer.apple.com/app-store/review/guidelines/#user-generated-content)に照らし、匿名投稿、成人向け掲示板、フィルタリング、通報、ブロック、問い合わせ先、年齢レーティングを早期に検討する |

## ビルドとテストの障壁

- **プロジェクト構成**：現状は `:app` のみ。AGP 9.0.1、Kotlin 2.2.10、CMP、KSP、Xcodeの対応範囲を確認し、KMPライブラリをAndroidアプリから分離する。
- **テスト環境**：JUnit 4、MockK、Robolectric、Espressoの既存テストだけではKotlin/Nativeでの差を検出できない。共通の入力例を `kotlin.test` で両OSに実行し、Android固有のテストも維持する。
- **配布環境**：APK向けの署名・成果物生成とは別に、macOSのCI、シミュレーター、実機署名、TestFlight配布を用意する。長いスレッドや連続画像表示のメモリ使用量は実機で確認する。
