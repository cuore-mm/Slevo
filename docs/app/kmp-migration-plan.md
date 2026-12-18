# SlevoのKMP移行とiOS対応計画

Android版を継続してリリースしながら、Kotlin Multiplatform（KMP）で掲示板の読み書きとデータ管理を共通化する。
共通基盤を整えた後は、データ取得からCompose Multiplatform（CMP）の画面までを機能単位で移す。OS固有の操作は必要に応じてUIKitやSwiftUIで実装する。

## 現在地

[検証結果と残課題](kmp-verification-results.md)を参照。
フェーズ2は最初に板グリッドとスレッド行だけを共有し、iOS検証版がヘッダー、検索、並べ替え、画面遷移を独自に持った。Android版とUIがずれたため、[フェーズ2の改訂計画](kmp-phase2-implementation-plan.md)で4画面を画面単位に共有する形へ作り直す。
再実装を終えるまで、フェーズ2は完了として扱わない。本番の仕様と実装の基準は既存のAndroid版とする。検証アプリで動いた技術とテストを活用し、各機能は互換性を確認してから共有実装に切り替える。

## 検証用アプリの配置

検証用アプリはこのリポジトリに置く。現在は `:app`、`:shared` と `iosApp/` があり、`composeApp/` は移行後の構成案。

| パス | 役割 | 導入時期 |
|---|---|---|
| `app/` | 既存Androidアプリ。機能ごとに共有実装へ切り替える | 既存 |
| `shared/` | `commonMain` に通信・解析・保存処理、`commonTest` に互換性テストを置く。OS固有の実装は `androidMain` と `iosMain` に置く | フェーズ0 |
| `iosApp/` | XcodeプロジェクトとiOSの起動処理。検証後も製品版の起動部分として使う | フェーズ0 |
| `composeApp/` | 両OSで使う画面、配色、リソースをまとめるKMPモジュール | フェーズ2 |

検証中は `shared/` の `iosMain` に最小限のCMP画面を置き、`iosApp/` から呼び出す。
Android版との比較に使う入力データと検証対象の実装を同じ変更で管理できる。
フェーズ1で `:app` を `:shared` に接続する。AndroidのビルドにXcodeを要求しない。

## フェーズ0：追加の技術検証

追加検証はフェーズ1と並行して進める。証明書エラーを優先し、残りは対象機能の切り替えまでに確認する。

| 項目 | 採用判断に必要な確認 |
|---|---|
| 証明書エラー `-1202` | ATSによる平文HTTPの制限と分けて調査する。アプリとテストの実行環境で、証明書チェーン、ホスト名、プロキシ、信頼ストアを比較する。証明書検証を無効化せず、実サーバーでiOSからの差分取得を確認する |
| DI | Metroを第一候補とする。Kotlinコンパイラとの互換性、ViewModelの生成、スコープの寿命を小規模に検証する。要件を満たさなければKoinや手動DIを比較する |
| ナビゲーション | Navigation 2を比較の基準とし、Navigation 3を小規模に試す。タブ別の履歴と状態復元、戻るジェスチャー、共有要素トランジションを比較し、画面移行前に決める。Navigation 3への移行はKMP化の必須条件にしない |
| Material 3 Expressive | 現行のツールバーやタイトルカードをCMPで試し、使用中のAPIと表示・操作の差を確認する |
| 画像 | ZoomImageを第一候補として、Zoomableと比較する。iOS実機で長大画像の部分デコード、Coilキャッシュ、ページ切り替えとズーム・戻る操作の競合を確認する。GIFはImageIOとSkiaの逐次デコードを比較し、少数フレームの保持で表示時間とメモリ使用量を確認する |
| iOS実機 | 長いスレッド、連続画像表示、キーボード、タッチ操作を画面移行の初期から確認する |

### 対象機能を共有実装に切り替える条件

| 検証項目 | 合格条件 |
|---|---|
| 文字コード | 波ダッシュ、丸数字、異体字、絵文字を含む入力で、Shift_JISとCP932の差を把握し、表示と投稿時の変換結果がAndroid版と一致する |
| DAT差分取得 | `DatRemoteDataSourceImpl` と同じバイト位置から `Range` を要求する。200、206、304、416の各応答後に全文取得と同じレスが揃う |
| 投稿・スレ立て | 初回と確認後のフォームをバイト単位で比較し、文字コード、パーセントエンコード、Cookieの送信条件が一致する |
| HTML解析 | `PostParser` と `BbsMenuDataSourceImpl` の入力例で、不完全なタグ、文字参照、改行、板URLを同じように処理できる |
| ビルド | iOSアプリを起動でき、既存Android版のビルドと単体テストも通る |

差異が残った場合は再現できる入力をテストに追加し、ライブラリ変更かOS別実装で解決してから対象機能を切り替える。
検証データには実際のCookieや個人の投稿情報を含めない。

## フェーズ1：共通基盤を整える

`com.android.kotlin.multiplatform.library` で `:shared` にAndroidターゲットを追加し、`app/` のAndroidアプリを分離した構成を維持する。
最初の変更では `:app` から `:shared` を参照させ、既存Android版のデバッグビルドと単体テストをXcodeに依存せず通す。iOSは `:shared` のフレームワークを含めて `iosApp/` をビルドし、シミュレーターで起動する。機能の切り替えはこの確認の後に進める。
Kotlin、CMP、KSP、AGP、Xcodeの組み合わせをローカルで確認する。iOSのビルドとシミュレーターテストは手元のMacで実行する。

文字変換、DAT、HTML、投稿、Cookieの互換性テストには、匿名化した入力例か合成データを使う。実際の掲示板や個人データに依存せず、Android版と比較できるようにする。
以下の移行は各機能に必要な範囲から進める。

| 現在の依存 | 移行方針 | 確認する挙動 |
|---|---|---|
| `java.nio.charset.Charset` | 文字コード変換のインターフェースを定義し、AndroidはCharset、iOSはCore Foundationなどで実装する | 変換不能文字と投稿フォーム |
| OkHttp、HttpLoggingInterceptor | Ktor Clientを使い、AndroidはOkHttp、iOSはDarwinを選ぶ。Ktor 3.3.1のOkHttpエンジンはOkHttp 5.1.0に依存するため、Androidの現行4.12.0からの更新と既存クライアントを使う経路を、通信の切り替え前に検証する | 圧縮、リダイレクト、差分取得、InterceptorとCookieの挙動 |
| `okhttp3.Cookie`、`PersistentCookieJar` | 共通の保存モデルと管理方針を定義し、送信と永続化を分離する | Domain、Path、期限、Secure、HostOnly、再起動後の送信、個別削除とバックアップ |
| Jsoup | Ksoupを既存の解析例で評価する | レス本文と板一覧 |
| Moshi | `kotlinx.serialization` に移す | 既存JSONのキー、既定値、欠損値、バックアップ互換性 |
| Hilt、`javax.inject` | 共有コードはコンストラクタで依存を受け取る。移行初期はAndroid側にHiltを残す | ViewModelの寿命、DBや通信クライアントの共有範囲 |
| Java標準API | ファイルはOkio、日時は `kotlin.time` と `kotlinx-datetime`、URLはKtorを候補とする | 投稿時刻の丸め、正規表現、URLの再エンコード |

`FiveChPostReceiptParser` と `OwnPostDateParser` は `BigDecimal` の丸め結果をテストに残す。
既存のAndroid実装は、対応する共有実装に呼び出し元を切り替えた段階で削除する。

完了条件：既存Android版とiOS検証版がビルドでき、最初に移す板・スレ一覧に必要な共有コードと比較テストが両ターゲットで通る。

## フェーズ2：板ブラウジング画面を画面単位で移す

[フェーズ2の改訂計画](kmp-phase2-implementation-plan.md)に従い、部品だけの共有から画面全体の共有へ改める。

1. サービス一覧、カテゴリ一覧、板一覧、スレ一覧の4画面を `composeApp/commonMain` の画面全体のComposableとして共有する。ヘッダー、ツールバー、検索バー、並べ替えシート、一覧、空・エラー・読み込み中も画面に含める。
2. 画面のUiStateと状態遷移を共通化する。データ取得、画面遷移、既存のタブ・ジェスチャー・スクロールバーはOS側に残す。
3. Androidは既存のHilt、Room、Navigation 2、NG・既読処理を共有画面へ接続する。iOSは固定の `5ch.io` から実際の板メニューと `subject.txt` を取得し、メモリ上の画面履歴で共有画面を使う。

完了条件：AndroidとiOSが同じ画面Composableを使い、サービス一覧からスレ一覧まで開いて戻る操作ができ、検索・並べ替え・更新・エラー表示が同じように動く。Androidの既存閲覧機能に回帰がない。

## フェーズ3：既存データを保って永続化を移す

1. Driverを設定していない[Roomの互換モード](https://developer.android.com/kotlin/multiplatform/room)を使い、Android上で `AppDatabase` のMigrationとCallbackを `SupportSQLiteDatabase` から `SQLiteConnection` 向けに段階的に移す。
2. DBバージョン1〜12の更新経路と新規作成を確認する。WALチェックポイント、旧バックアップ、復元途中の強制終了、既読位置とタブの復元を検証する。
3. `BundledSQLiteDriver` を候補とし、Androidで切り替え後も同じ検証を通す。Roomの定義を共有し、OS別のDB生成処理とターゲット別のKSPを設定する。
4. Preferences DataStoreの保存先をOSごとに指定する。Androidでは既存ファイル名と設定キーを維持する。Cookieの保存と復元は共通の管理方針に揃える。
5. バックアップのJSON形式と復元手順を維持する。ZIP処理、DBの書き出し、ファイル選択と起動時の復元はOS固有の箇所を分離する。

完了条件：既存Android版から更新しても履歴、お気に入り、タブ、設定、Cookieが残る。
旧バックアップの復元と失敗時の復旧を検証する。AndroidとiOS間の相互復元は、両方向の検証結果を基に対応範囲を決める。

## フェーズ4：残りの機能を順に移す

[レス一覧](thread-response-list.md)、NG・置換処理、タブ管理、履歴・お気に入り、投稿・スレ立て、画像ビューア、設定、バックアップ・復元の順を目安に、処理と画面を移す。
機能ごとにAndroid版との互換性を確認し、正式な実装に切り替えた段階で検証専用画面を削除する。画面で使うHaze、Reorderable、スクロールバー、AboutLibrariesのリソースは対象機能の移行時に確認する。

画像表示はCoil 3のKtor連携を使う。GIFはAndroidのCoil GIFを維持し、iOSでは画面外での再生を止め、少数フレームだけを保持する方式を検証して採用する。

完了条件：両OSで板選択から投稿まで操作できる。タブを切り替えてもスクロール位置が戻り、画像操作とiOSの戻るジェスチャーが競合しない。

## フェーズ5：iOS固有の機能を実装する

| 機能 | iOS側の候補と確認事項 |
|---|---|
| 投稿結果、外部ブラウザ | WKWebView、SFSafariViewControllerで文字コードとリンク遷移を確認する |
| 外部URLの受け取り | [既存のURL処理](url-handling.md)を再利用する。第三者ドメインのUniversal Linksには運営側の協力が必要なため、共有メニューやURL貼り付けも検証する |
| 画像とファイル | PhotosPicker、PhotoKit、UIDocumentPicker、共有シート、UIPasteboardで選択・保存・共有を実装する |
| 音声検索、通知 | Speech、UserNotificationsの権限拒否時も通常の閲覧を継続できるようにする。バックグラウンド更新の頻度は実機で確認する |
| ネットワーク | App Transport Security（ATS）で接続できないHTTP掲示板や画像を調べ、対応範囲を決める |

完了条件：iOS実機で各操作と権限拒否時の挙動を確認し、Android版との機能差を記録する。

## フェーズ6：実機とAndroid更新時の動作を検証する

- Androidの既存テストは継続し、RobolectricとEspressoはAndroid固有の挙動に使う。共有処理はFakeやMokkeryで検証する。
- 手元のMacでiOSのビルドとシミュレーターテストを再確認する。実機検証用の署名と画像アップロード用の設定を用意する。
- 実機で長いスレッドのスクロール、連続画像表示、メモリ使用量、バックグラウンドからの復帰を確認する。
- iOS実機で閲覧、投稿、保存、復元を検証する。

完了条件：Androidの更新テストが通り、iOS実機で主要操作を確認できる。
