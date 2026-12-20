# SlevoのKMP・iOS技術検証結果

2026年12月15日、`feature/migrate-kmp` の `5f5f7654` までを対象とした記録。
[移行計画](kmp-migration-plan.md)の初期技術検証で調べた[技術的な障壁](kmp-migration-risks.md)のうち、閲覧、投稿フォーム、保存、画像表示についてまとめる。

**共通基盤の技術検証は通過した。** iOSで実際の5chを閲覧でき、投稿フォームと保存処理も検証環境で動作した。
本番では既存Android版の仕様とコードを基準にする。検証用の簡易パーサー、画面、DBには、NG判定や既読管理、既存データの移行処理が含まれていない。

## 何をどこまで確認したか

Xcode 27.2、iOS 27.2のiPhone 18 Proシミュレーターを使用した。実機向けはKotlinコードのコンパイルまでで、実機上の動作は未確認。

| 対象 | 確認できたこと | 残る課題 |
|---|---|---|
| 板・スレッド・レス一覧 | 実際の `menu.5ch.io` のHTMLから板を抽出し、`subject.txt`、DATの順に取得して各画面を表示した | 他の掲示板、JSONメニュー、検索・戻る操作の手動確認 |
| Shift_JISとDAT解析 | 同じ33レスのDATで、Android版とiOS版のデコード全文、タイトル、名前一覧、本文一覧のハッシュとレス件数が一致した。連続する半角空白の扱いを修正した | CP932固有文字、不正バイト、BE情報、リンク抽出、NG判定を含む比較。今回の実データはリポジトリに含めていない |
| DAT差分 | 実サーバーではアプリで全文取得、curlで206を確認。保存した実DATをローカル配信し、iOSの206結合後のバイト列が全文と一致した。304、416、境界不一致はモックで確認した | iOS自動テストから実サーバーへの接続は証明書エラー `-1202`。実サーバーでのiOS差分取得は未確認 |
| 返信・スレ立て | ローカルサーバーで初回と確認後のフォームをAndroid版のOkHttp出力とバイト単位で照合した。Shift_JISの確認HTMLからhidden項目を抽出し、絵文字、改行、記号も確認した | 実掲示板への投稿は未実施。実際の応答の種類、エラー処理、重複するhidden項目の扱いを確認する |
| Cookie | 保存完了前に再起動すると再送に失敗した。共有ストアの書き出しを待つと、再起動後に対象Cookieだけが届いた。期限切れと別パスは除外された | 複数ドメイン、HostOnly、Secure、既存のCookie管理画面とバックアップ互換性 |
| お気に入り・設定 | 検証専用DBと設定ファイルを使い、アプリを3回起動。お気に入りの登録・復元・解除と `tree_sort` の変更を確認した | Android版のDBバージョン1〜12の更新経路、既存設定、旧バックアップの復元と中断時の復旧 |
| 静止画・GIF | ローカル配信のPNGを表示。2フレームのGIFは録画で赤と青の切り替えを確認し、別のテストで色、表示時間、展開上限を検証した | JPEG・WebP、長いGIF、大きな画像のメモリ使用量。検証版のGIFは入力4 MiB、200フレーム、合計4,194,304画素まで |
| ズーム | コードから倍率を100%から250%に変更し、画面上で拡大を確認した | ピンチ、ダブルタップ、ドラッグの手動操作と、画像ページ切り替え・戻る操作との競合 |

## 本番移行での扱い

バージョンは[検証モジュール](../../shared/build.gradle.kts)と[バージョンカタログ](../../gradle/libs.versions.toml)の検証時点の値。以下の採用候補は[移行計画のレビュー](https://chatgpt.com/s/t_6b20b03b18c481919e06a08e80039f59)を踏まえて整理した。

| 技術 | 判断 |
|---|---|
| Compose Multiplatform 1.9.1、Lifecycle 2.9.5 | Xcode連携と起動部分を再利用する。画面とViewModelはAndroid版から移す。Material 3 Expressiveとナビゲーションは別途検証する |
| Ktor 3.3.1、Darwin、Foundation | iOSの通信と文字変換の候補。Android側はOkHttpエンジンで比較し、既存の通信仕様を共有コードに移す |
| Ksoup 0.2.5 | 板メニューと投稿確認HTMLではJsoupの代替候補。Android版の `PostParser` が扱う成功・警告・エラーも移植する |
| Room 2.7.0、SQLite Bundled 2.5.0、Preferences DataStore 1.2.1 | 継続採用の候補。検証用の `ProbeDatabase` は分離し、既存Android版のスキーマと設定キーを維持する |
| Coil 3.3.0、Skia、Zoomable 2.9.0 | 静止画はCoilとKtorを使う。Telephotoの `zoomable-image-coil3` 0.18.0と0.19.0にはiOS向け配布がない。本番の第一候補は[ZoomImage](https://github.com/panpf/zoomimage)で、検証済みのZoomableと比較する。iOSのGIFは全フレーム保持から少数フレームを保持する方式に変更する |
| DI・ナビゲーション | Metroは未検証。ナビゲーションはiOSでNavigation 3 1.1.1を導入し、AndroidのNavigation 2を維持したまま採用できることを確認した（[Navigation 3の検証と導入](#navigation-3ios先行の検証と導入2026年12月19日)） |

## 共通基盤整備の結果

- `:shared` のAndroidターゲットを `:app` に接続し、Xcode本体を選択しなくてもAndroidのビルドと単体テストが通ることを確認した。iOSは手元のXcodeでビルドし、シミュレーターで起動できる。
- [共通の合成データ](../../shared/src/testFixtures/kotlin/slevo/BoardBrowsingFixture.kt)を使い、HTML・JSONの板メニューと `subject.txt` の結果をAndroid版の期待値と照合した。共有コードのHTTP 304と、iOSでのShift_JIS応答の変換もテストした。
- iOS検証アプリは共有の取得・解析処理を使う。Android版の本番処理は機能移植時に切り替える。Ktor 3.3.1のOkHttpエンジンはOkHttp 5.1.0を要求するため、既存の4.12.0を使うAndroid版への導入は依存関係を検証してから行う。

## 板ブラウジングの初回実装（再編前）

この節は、部品単位の共有で実装した段階の記録。Android版とUIがずれたため、この実装は[旧フェーズ2の計画](kmp-phase2-implementation-plan.md)として残し、新しい[全体計画](kmp-migration-plan.md)の段階1で画面単位の共通化へ作り直す。

- 共通の板グリッドとスレッド行、配色、文言を `composeApp/` に置いた。両OSで板メニューの解析と `subject.txt` の項目抽出も共有する。
- Androidエミュレーターで `5ch.io` のニュースカテゴリからニュース速報+を開いた。スレタイ、日時、勢い、レス数を表示し、戻る操作で元の板一覧に戻った。
- iOSシミュレーターでは、固定応答を使う `BoardBrowsingUiTest` で、サービスからカテゴリ、板、スレ一覧を開き、検索条件とスクロール位置を復元することを確認した。更新に失敗しても一覧を保持し、再試行で新しい内容を表示する。
- XcodeでビルドしたiOSアプリ本体でも、実際の5chから板メニューとニュース速報+の `subject.txt` を取得し、板一覧へ戻ることを確認した。手順は[iOS検証アプリ](../../iosApp/README.md)を参照。スタンドアロンのiOSテスト実行プロセスでは証明書エラー `-1202` が出たため、実サーバーはアプリ本体で検証した。

Androidのタブ、ViewModel、RoomのRepositoryと通信クライアントは既存のものを使った。この時点のiOSには、サービスの追加・管理、既読履歴、画面単位の共通化が残っている。次は新しい全体計画の段階0で足場を固定し、段階1「読む（閲覧）」で閲覧画面を実装し直す。

## 再検証の入口

[iOS検証アプリの手順](../../iosApp/README.md)に従ってDebug版をインストールする。
自動検証はリポジトリのルートから以下を順に実行する。投稿と保存のスクリプトは同じアプリを再起動するため、同時に実行しない。

```sh
mise exec -- ./gradlew :app:assembleDebug :app:testDebugUnitTest :shared:jvmTest :shared:iosSimulatorArm64Test :shared:compileKotlinIosArm64
python3 iosApp/verify_post.py
python3 iosApp/verify_storage.py
```

実際の5chの閲覧、保存したDATのAndroid版との比較、画像の録画とズーム確認は、このコマンド群には含まれない。

## Navigation 3（iOS先行）の検証と導入（2026年12月19日）

iOSの閲覧導線（サービス一覧、カテゴリ一覧、板一覧）をCompose MultiplatformのNavigation 3へ置き換え、AndroidはNavigation 2のままビルドとテストを維持できるか確認した。
検証後、同じ変更を `feature/migrate-kmp` へ導入した。Navigation 3の依存は `composeApp/iosMain` だけに置き、Androidの遷移基盤は変更していない。

### 変更したバージョン

| 対象 | 変更前 | 導入時 |
|---|---|---|
| Kotlin | 2.2.10 | 2.3.20 |
| Compose Multiplatformプラグイン | 1.9.3 | 1.10.3 |
| Navigation 3 UI（`iosMain`のみ） | なし | 1.1.1 |
| Compose UIテスト | 1.9.3 | 1.10.3 |
| AGP、Gradle、Android Navigation | 9.0.1、9.1.0、2.8.9 | 変更なし |

`verifyApp` のCompose・Lifecycle依存もプラグインと揃えた。Androidのランタイムクラスパスに `navigation3` が入らないことも確認した。

### 確認できたこと

- Androidの `assembleDebug` と既存単体テスト1059件が成功した。
- `shared` のJVMテスト15件・iOSシミュレーター18件、`composeApp` のJVMテスト19件・iOSシミュレーター21件、`verifyApp` のiOSシミュレーター3件が成功した。
- XcodeのDebugビルド（iOS 27.2、iPhone 18 Proシミュレーター）が成功し、実サーバーの板メニューを取得してサービス一覧を表示できた。
- iOSシミュレーターでサービス一覧からカテゴリ一覧、板一覧まで進み、画面左端からのスワイプで1画面前へ戻れた。短いスワイプでは戻らず、キャンセルとして扱われた。
- 板一覧からカテゴリ一覧へスワイプで戻ったとき、スクロール位置と表示中のカテゴリが復元された。
- 戻るボタンと再試行は既存のCompose UIテストで確認した。シミュレーターでは戻るボタンのアクセシビリティ操作による遷移と、バックグラウンド復帰後の画面保持を確認した。
- Androidエミュレーターで新しいDebug APKを起動し、サービス一覧、カテゴリ一覧、板一覧の移動と戻る操作にクラッシュがないことを確認した。

### 導入時の対応と注意点

- `navigation3-ui` 1.1.1のiOS向けKLIBはKotlin 2.3.20でビルドされており、Kotlin 2.2.20ではコンパイルできない。導入ではKotlin 2.3.20へ更新した。
- Kotlin 2.3.20では、`AppDatabase.kt` の `arrayOf` 2箇所で型が `Comparable<*>` と `Serializable` の交差型に推論されてコンパイルエラーになった。`arrayOf<Any?>` と明示して解消した。
- `kotlinx.serialization` 1.7.3では `subclassesOfSealed` が使えないため、`SavedStateConfiguration` にルート3件の `subclass` を明示登録した。ルート追加時も同じ登録が必要になる。
- `NavDisplay` のエントリ内で、サービス一覧の読み込み・エラー状態をローカルの `remember` 変数のまま参照すると、エラー表示や再試行後の更新が反映されなかった。`MutableStateFlow` を `collectAsState` で読む形へ変更すると更新された。カテゴリ・板と同じ状態管理の形に揃えている。
- Compose Multiplatform 1.10系では `compose.runtime` などのプラグイン依存エイリアスに非推奨警告が出る。ビルドは通るが、今後直接依存へ移す余地がある。

### 未検証の範囲

Navigation 3検証時点では、スレ一覧・スレ画面を含む深い画面履歴、タブ切替と復元、ディープリンク、プロセス終了後の復元、アダプティブな2ペイン表示、スクロールやピンチ操作と戻るジェスチャーの競合は対象外だった。単位3でスレ一覧までは確認したが、スレ画面、タブ切替と復元、ディープリンク、プロセス終了後の復元、アダプティブな2ペイン表示、スクロールやピンチ操作と戻るジェスチャーの競合は未確認。
Navigation 3はiOSだけに導入し、AndroidのNavigation 2とは共有していない。両OSで同じ戻るスタックや共有ViewModelを使う必要が出た段階で、Androidの移行を別単位として判断する。

## 段階1 単位3（スレ一覧）の実装結果（2026年12月20日）

共通の画面枠 `BbsScreenFrame` とボトムバー `BbsBottomBar`、タイトルカード `BbsBottomBarTitleCard`、板画面 `BoardScreen`、`BoardController` を `composeApp/commonMain` に実装した。板画面は `slevo.composeapp.board`、板一覧は `slevo.composeapp.boardlist` に配置した。`shared` にはスレ一覧のモデル・Repository契約・`subject.txt` 由来のメタ情報変換、検索と並べ替えの共通処理を追加した。

ボトムバーとタイトルカードは両OSで同じ部品を使う。iOSは戻る・タイトル・更新をカード内に置き、並び替えと検索を操作行へ、検索バーを検索時へ渡す。Androidは既存のタブ用タイトルカードの位置に同じカードを置き、ブックマークとツールチップ付きの更新、Pager操作用の修飾子、4つの操作（並び替え・検索・スレッド作成・その他）、画面種別ボタン、音声入力をアダプタとして渡す。

Androidは `BbsRouteScaffold` のタブ・Pager・スワイプ・共有遷移を残し、`BoardToolBar` と `ThreadToolBar` を共有ボトムバーと共有タイトルカードへの薄いアダプタにした。旧 `TabTitleCard` は削除した。既存のNG、既読・新着、ジェスチャー、スクロールバー、長押しシートはアダプタとして残し、旧 `BoardScreen` と旧 `SortBottomSheet` を共有画面へ置き換えて削除した。読み込み失敗は共有画面のエラー表示と再試行へ接続し、表示済み一覧を保持した更新失敗も共有画面で扱う。共有画面が外側ホストの余白を一覧の `contentPadding` として扱うため、一覧は上部の半透明ステータスバー保護背景の下までスクロールできるedge-to-edge表示を維持する。

iOSはNavigation 3のルートに `BoardRoute` を追加し、選択した板の実際の `subject.txt` をKtor Darwinと共有パーサーで取得する。検索バー、並べ替えボトムシート、更新、プル更新、エラーと再試行を実装し、検索・並べ替え・スクロール位置はアプリ起動中の画面履歴で保持する。

### 確認結果

- Androidの `assembleDebug` と既存単体テスト1059件が成功した。
- `shared` のJVMテスト19件・iOSシミュレーター22件、`composeApp` のJVMテスト39件・iOSシミュレーター42件、`verifyApp` のiOSシミュレーター3件が成功した。
- XcodeのDebugビルド（Xcode 27.2、iOS 27.2のiPhone 18 Proシミュレーター）が成功した。
- iOSシミュレーターのアプリ本体で、実際の板メニューから `値段ニュース+` を開き、実際の `subject.txt` のスレタイ・日時・勢い・レス数を表示できた。並べ替えシートの表示、画面端スワイプで板一覧へ戻る動作、再度開いたときの状態保持も確認した。
- Androidエミュレーターで、実際の板のスレ一覧表示、既読・新着表示、並べ替えシート、検索バーの開閉を確認し、クラッシュはなかった。

### 残る範囲

スレッドを選んだ先のスレ画面は単位4で実装する。タブ切替と復元、iOSの再起動後の画面履歴復元、スレ一覧の検索・並べ替えの手動操作確認の一部、端末回転や2ペイン表示は今後の確認対象。

## Compose Multiplatform 1.13.0への更新（2026年12月20日）

`MaterialTheme.shapes.largeIncreased` を共通コードから使えるようにするため、Compose Multiplatform 1.13.0と対応するツールチェーンへ更新した。

### 変更したバージョン

| 対象 | 変更前 | 更新後 |
|---|---|---|
| Compose Multiplatformプラグイン | 1.10.3 | 1.13.0 |
| Kotlin | 2.3.20 | 2.4.20 |
| Android Gradle Plugin | 9.0.1 | 9.3.1 |
| Gradle | 9.1.0 | 9.5.0 |
| Hilt | 2.59.1 | 2.61 |
| compileSdk | 36 | 37.1（`release(37)` + `minorApiLevel = 1`） |
| AndroidX Compose BOM | 2026.02.00 | 2026.11.01 |
| AndroidX Material3 | 1.5.0-alpha14 | 1.5.0 |
| Navigation 3 UI | 1.1.1 | 1.2.0 |
| `verifyApp` のCompose・Lifecycle | 1.10.3 / 2.10.0 | 1.13.0 / 2.11.0 |

Hilt 2.59.1はKotlin 2.4のmetadataを読めず失敗するため、Hilt 2.61へ上げた。compileSdk 37.1はAGP 9.3.1の新しいDSLで指定し、`platforms;android-37.1` をSDKへ追加した。

### 確認結果

- Androidの `assembleDebug`、既存単体テスト1059件、instrumentation testのコンパイルが成功した。
- `shared` のJVMテスト19件・iOSシミュレーター22件、`composeApp` のJVMテスト39件・iOSシミュレーター42件、`verifyApp` のiOSシミュレーター3件が成功した。
- XcodeのDebugビルドが成功した。
- Material3 1.5.0で `TooltipAnchorPosition` の既定値が呼び出し側のopt-in対象になったため、`FeedbackTooltipIconButton` の未使用の位置指定引数を削除し、内部で `TooltipAnchorPosition.Above` を固定するよう変更した。

### 残る注意点

- `BasicTextField`、`VisualTransformation`、`TabRow`、`ListItem`、`rememberModalBottomSheetState`、`Slider`、`createComposeRule` などに非推奨警告がある。
- Kotlin 2.4.20で `AppDatabase.kt` のreified型引数に交差型推論の警告が出る。言語バージョン2.6でエラーになる予定のため、明示的な型引数が必要になる。
- `androidLibrary` DSL、Composeプラグインの依存エイリアス、`currentOs`、AGPのGradleプロパティに非推奨警告がある。
- Kotlin/Native 2.4.20の初回ビルドはLLVM 21などツールチェーン取得とキャッシュ作成に時間がかかる。
- CIでもAndroid SDK Platform 37.1を利用できる状態にする必要がある。
