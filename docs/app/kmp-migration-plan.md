# SlevoのKMP移行とiOS対応計画

Android版を継続してリリースしながら、Kotlin Multiplatform（KMP）で掲示板の読み書きとデータ管理を共通化する。
その後、Compose Multiplatform（CMP）で画面を共通化する。最初の判断材料は、iOSで現行Android版と同じ内容を読み書きできるかどうかとする。

## 現在地

[フェーズ0の検証結果と残課題](kmp-verification-results.md)を踏まえ、フェーズ1のAndroid側の依存整理に着手できる。
本番の仕様と実装の基準は既存のAndroid版とする。機能ごとに互換性を確認してから共有実装に切り替える。

## 検証用アプリの配置

検証用アプリはこのリポジトリに置く。現在は `:app`、`:shared` と `iosApp/` があり、`composeApp/` は移行後の構成案。

| パス | 役割 | 導入時期 |
|---|---|---|
| `app/` | 既存Androidアプリ。機能ごとに共有実装へ切り替える | 既存 |
| `shared/` | `commonMain` に通信・解析・保存処理、`commonTest` に互換性テストを置く。OS固有の実装は `androidMain` と `iosMain` に置く | フェーズ0 |
| `iosApp/` | XcodeプロジェクトとiOSの起動処理。検証後も製品版の起動部分として使う | フェーズ0 |
| `composeApp/` | 両OSで使う画面、テーマ、ナビゲーション、リソースをまとめるKMPモジュール | フェーズ3 |

検証中は `shared/` の `iosMain` に最小限のCMP画面を置き、`iosApp/` から呼び出す。
Android版との比較に使う入力データと検証対象の実装を同じ変更で管理できる。
既存の `:app` は検証が済むまで `:shared` に依存させず、AndroidのビルドにXcodeを要求しない。

## フェーズ0：iOSで掲示板の読み書きを検証する

最初の到達点は、iOSシミュレーターで指定したスレッドのレス一覧を読めること。
板選択や設定画面を作る前に、以下の順で検証する。

1. KMPとCMPを導入し、iOSシミュレーターで画面を開く。実機用とシミュレーター用のターゲットを設定する。
2. KtorのDarwinエンジンでDATをバイト列として取得する。Shift_JISでデコードし、レスを `LazyColumn` に表示する。
3. 同じDATを現行Android版でも解析し、レス番号、本文、改行、リンクを比較する。
4. 差分更新と投稿確認を検証する。投稿先にはテスト用サーバーを使い、送信内容を記録する。
5. 板一覧、スレ一覧、画像表示、お気に入りの保存、設定の再読み込みまで検証範囲を広げる。

### 本格移行に進む条件

| 検証項目 | 合格条件 |
|---|---|
| 文字コード | 波ダッシュ、丸数字、異体字、絵文字を含む入力で、Shift_JISとCP932の差を把握し、表示と投稿時の変換結果がAndroid版と一致する |
| DAT差分取得 | `DatRemoteDataSourceImpl` と同じバイト位置から `Range` を要求する。200、206、304、416の各応答後に全文取得と同じレスが揃う |
| 投稿・スレ立て | 初回と確認後のフォームをバイト単位で比較し、文字コード、パーセントエンコード、Cookieの送信条件が一致する |
| HTML解析 | `PostParser` と `BbsMenuDataSourceImpl` の入力例で、不完全なタグ、文字参照、改行、板URLを同じように処理できる |
| ビルド | iOSアプリを起動でき、既存Android版のビルドと単体テストも通る |

差異が残った場合は再現できる入力をテストに追加し、ライブラリ変更かOS別実装で解決してから対象機能を切り替える。
検証データには実際のCookieや個人の投稿情報を含めない。

## フェーズ1：Android版の依存関係を整理する

検証で使った共有実装を機能単位でAndroid版に接続する。以下の移行先は候補で、両OSのテスト結果を基に選ぶ。

| 現在の依存 | 移行方針 | 確認する挙動 |
|---|---|---|
| `java.nio.charset.Charset` | 文字コード変換のインターフェースを定義し、AndroidはCharset、iOSはCore Foundationなどで実装する | 変換不能文字と投稿フォーム |
| OkHttp、HttpLoggingInterceptor | Ktor Clientを使い、AndroidはOkHttp、iOSはDarwinを選ぶ | 圧縮、リダイレクト、差分取得 |
| `okhttp3.Cookie`、`PersistentCookieJar` | 通信ライブラリから独立した保存モデルを作る | Domain、Path、期限、Secure、HostOnly、再起動後の送信 |
| Jsoup | Ksoupを既存の解析例で評価する | レス本文と板一覧 |
| Moshi | `kotlinx.serialization` に移す | 既存JSONのキー、既定値、欠損値、バックアップ互換性 |
| Hilt、`javax.inject` | 共有コードはコンストラクタで依存を受け取る。Koin、Metro、手動DIを比較する | ViewModelの寿命、DBや通信クライアントの共有範囲 |
| Java標準API | ファイルはOkio、日時は `kotlin.time` と `kotlinx-datetime`、URLはKtorを候補とする | 投稿時刻の丸め、正規表現、URLの再エンコード |

`FiveChPostReceiptParser` と `OwnPostDateParser` は `BigDecimal` の丸め結果をテストに残す。
既存のAndroid実装は、対応する共有実装に呼び出し元を切り替えた段階で削除する。

完了条件：Android版で閲覧・更新・投稿の互換性テストが通り、共有コードからAndroid専用の型を参照しない。

## フェーズ2：データ管理を共通化する

1. Model、Parser、DataSource、Repositoryを順に `shared/` へ移す。読み書きのテストは `kotlin.test` で両OSから実行する。
2. [Room KMP](https://developer.android.com/kotlin/multiplatform/room) のターゲット別KSP設定とDB生成処理を追加する。`BundledSQLiteDriver` を候補とする。
3. `AppDatabase` のMigrationとCallbackを `SupportSQLiteDatabase` から `SQLiteConnection` 向けに移す。現行のスキーマはバージョン12で、1から12までの更新経路を確認する。
4. Preferences DataStoreの保存先をOSごとに指定する。Androidでは既存ファイル名と設定キーを維持する。
5. バックアップのJSON形式、検証、復元手順を共通化する。ZIP処理、DBの書き出し、ファイル選択、起動時の復元はOS依存箇所を分離する。

完了条件：既存Android版から更新しても履歴、お気に入り、タブ、設定、Cookieが残る。
旧バックアップの復元と失敗時の復旧を検証する。AndroidとiOS間の相互復元は、両方向の検証結果を基に対応範囲を決める。

## フェーズ3：画面をCompose Multiplatformへ移す

1. ViewModelとUiStateを共通化し、画面遷移とタブ復元に必要な状態を整理する。
2. Androidの `R` 参照を[Compose Multiplatform Resources](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-multiplatform-resources.html)へ移す。AboutLibrariesの生成JSONも両OSから読み込めるようにする。
3. Material 3 Expressive、Navigation、Haze、Reorderable、スクロールバーの対応状況を採用バージョンで確認する。
4. 板一覧、スレ一覧、[レス一覧](thread-response-list.md)、投稿、設定の順に画面を移す。製品版のレス一覧が動いた時点で検証画面を削除する。
5. Coil 3の通信をKtorに切り替える。GIF再生とTelephotoのズーム機能はiOS対応版か代替実装を検証する。

完了条件：両OSで板選択から投稿まで操作できる。タブを切り替えてもスクロール位置が戻り、画像操作とiOSの戻るジェスチャーが競合しない。

## フェーズ4：iOS固有の機能を実装する

| 機能 | iOS側の候補と確認事項 |
|---|---|
| 投稿結果、外部ブラウザ | WKWebView、SFSafariViewControllerで文字コードとリンク遷移を確認する |
| 外部URLの受け取り | [既存のURL処理](url-handling.md)を再利用する。第三者ドメインのUniversal Linksには運営側の協力が必要なため、共有メニューやURL貼り付けも検証する |
| 画像とファイル | PhotosPicker、PhotoKit、UIDocumentPicker、共有シート、UIPasteboardで選択・保存・共有を実装する |
| 音声検索、通知 | Speech、UserNotificationsの権限拒否時も通常の閲覧を継続できるようにする。バックグラウンド更新の頻度は実機で確認する |
| ネットワーク | App Transport Security（ATS）で接続できないHTTP掲示板や画像を調べ、対応範囲を決める |

完了条件：iOS実機で各操作と権限拒否時の挙動を確認し、Android版との機能差を記録する。

## フェーズ5：リリースを検証する

審査に影響する仕様はフェーズ0から調べる。特に[App Store審査ガイドライン1.2](https://developer.apple.com/app-store/review/guidelines/#user-generated-content)に照らし、匿名投稿、成人向け掲示板、フィルタリング、通報、ブロック、問い合わせ先の扱いを決める。

- Androidの既存テストは継続し、RobolectricとEspressoはAndroid固有の挙動に使う。共有処理はFakeやMokkeryで検証する。
- macOSのCIでiOS向けのコンパイル、シミュレーターテスト、Xcodeビルドを実行する。署名と画像アップロード用の設定を配布環境に用意する。
- 実機で長いスレッドのスクロール、連続画像表示、メモリ使用量、バックグラウンドからの復帰を確認する。
- TestFlightで閲覧、投稿、保存、復元を検証し、年齢レーティングとプライバシー申告を確認する。

完了条件：Androidの更新テストとiOSの配布ビルドで主要操作が通り、審査対象の機能とストア申告が一致する。
