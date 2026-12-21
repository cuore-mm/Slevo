# KMP段階1再実装：事前準備計画

単位1〜3で新しく作り直した画面実装を、旧Androidのコードを基準に移植し直すための事前準備をまとめる。
この文書は、検証用コードの退避、作業ブランチの作成、単位1へ入る前までの土台整備を対象とする。単位1・2の実装は別計画で扱う。

## 目的と位置づけ

- 旧Androidのコードを移植元として汚さず、単位ごとに必要な範囲だけを共通化する。
- 単位1・2の実装前に、後から必要になるビルド更新、アイコン統一、戻るボタン、Navigation 3の下地を先に整える。
- 検証専用コードは検証用ブランチへ保存し、作業ブランチには持ち込まない。
- 現在の `feature/migrate-kmp` は比較・検証退避用に残し、上書きやforce-pushはしない。
- 旧 `feature/migrate-kmp` の `da46b5d8`、`7cf57a6d`、`0e66360e`、`eab359d4`、`f8e1e549` は参考実装として確認する。履歴をそのままcherry-pickせず、旧ベースに必要な差分だけを適用する。
- `74bda748` は単位1実装前ではあるが、`04abe23e` からの差分に先行共通化が含まれるため、作業ブランチの基準にはしない。

## 作業順

1. 検証用コードを保存するブランチを用意する
2. `04abe23e` から作業ブランチを切る
3. 計画書と最小限のKMP・iOS土台を作業ブランチへ追加する
4. ビルド環境をCMP 1.13.0向けに更新する
5. 戻るアイコンを共通化する
6. カテゴリ一覧と板一覧へ戻るボタンを追加する
7. Navigation 3の前提を整える
8. 事前準備のビルド・テスト・Xcodeビルドを確認する
9. 単位1の実装計画へ進む

## 1. ブランチ

### 検証用保存ブランチ

- 名前: `verify/kmp-harness`（例）
- 現在の `feature/migrate-kmp` の、検証用コードと更新済み依存を含むコミットから切る
- 次の検証用資産を保存する
  - `verifyApp/`
  - `iosApp/SlevoVerify.xcodeproj`
  - `iosApp/SlevoVerify.xcconfig`
  - `iosApp/verify_post.py`、`verify_storage.py`
  - 検証用の `Reader.kt`、`ImageViewer.kt`、`PostProbe.kt`、`StorageProbe.kt`、`ProbeDatabase.kt`
  - 検証用テスト・検証手順
- 作業ブランチへ統合しない。必要になった単位で、必要なファイルだけを参照・取り込みする。

### 作業ブランチ

- 名: `feature/migrate-kmp-rebuild`
- 基準コミット: `04abe23e`
- `04abe23e` には `shared` / `composeApp` / `iosApp` がないため、最初に必要最小限の土台を作る
- 既存の `feature/migrate-kmp` へのforce-pushや履歴書き換えは行わない

### `74bda748` から持ち込まないもの

`04abe23e` から `74bda748` の差分には、単位1・2より前に作られた次の先行共通化が含まれる。作業ブランチではこれらを初期状態として取り込まない。

- `verifyApp/` と検証専用コード一式
- 検証・段階3/4向けの `Dat.kt`、`PostForm.kt`、`PostEncoding.kt`
- 先行して共通化された板メニュー・subject解析・日時・勢い・並び替え・文字コード処理
- Android側の先行書き換え
  - `BbsMenuDataSourceImpl.kt` の共通パーサー化
  - `ThreadListParser.kt` の共通パーサー化
  - `BoardThreadListTransformUseCase.kt` の共通ソート化
  - `BoardUiState.kt` からの `ThreadSortKey` 移設
  - `ThreadDate`、`ThreadConstants`、`ThreadInfoDerivedCalculator`、`ThreadSortKey`、`KanaUtils` の shared 移設
- 単位1〜3で新しく作った画面・ボトムバー・検索バー実装

解析・日時・勢い・並び替えは、単位1・2・3・4の各実装時に旧Androidのコードとテストを元に必要な範囲だけ移す。板メニュー解析は単位1・2で必要になるため、その時点で旧Androidの `BbsMenuDataSourceImpl` の解析ロジックを移植する。

## 2. 作業ブランチの初期土台

### ドキュメント

- 再実装の事前準備・単位1・単位2計画書を作業ブランチへ追加する。
- 現在の移行計画・画面アーキテクチャ・検証結果のうち、再実装方針の判断に必要な文書を更新または取り込む。
- 検証専用手順は作業ブランチの完了条件に含めず、検証用ブランチ側の手順として参照する。

### モジュール構成

- `settings.gradle.kts` に `:shared` と `:composeApp` を追加する。
  - `:verifyApp` は追加しない。
- `shared` を最小構成で追加する。
  - Android KMPライブラリ、JVM、iOSターゲット
  - `commonTest` と共通テスト依存
  - 初期状態では検証用・先行共通化のソースを置かない
- `composeApp` を最小構成で追加する。
  - Android KMPライブラリ、JVM、iOSターゲット
  - iOSは `SlevoCompose` の静的frameworkを出力する
  - 共通Compose依存、Compose Resources、画面テスト用依存
  - 初期状態では画面実装を置かない
- `app` に `:shared` と `:composeApp` の依存を追加する。
- 旧Androidの既存コードは、事前準備で必要な変更を除いて `04abe23e` のまま残す。

### 製品用iOSアプリ

- 製品用の `iosApp/Slevo` プロジェクトと `Slevo` ターゲットを用意する。
- `SlevoCompose` frameworkを参照できるようにする。
- `SlevoVerify` プロジェクト、検証用スクリプト、検証用起動引数処理は持ち込まない。
- 旧 `iosApp/Slevo.swift` の検証用 `Reader` 起動は製品ホストへ切り替える。実際の画面ルートは単位1で接続する。
- 最低対応バージョンはiOS 17.0とする。

## 3. ビルド環境

旧 `feature/migrate-kmp` で検証済みの構成を、`04abe23e` のAndroidアプリと新しいモジュール土台へ適用する。

| 対象 | 変更前 | 変更後 |
|---|---|---|
| Compose Multiplatformプラグイン | なし（新規追加） | 1.13.0 |
| Kotlin | 2.2.10 | 2.4.20 |
| Android Gradle Plugin | 9.0.1 | 9.3.1 |
| Gradle | 9.1.0 | 9.5.0 |
| Hilt | 2.59.1 | 2.61 |
| compileSdk | 36 | 37.1 |
| AndroidX Compose BOM | 2026.02.00 | 2026.11.01 |
| AndroidX Material3 | 1.5.0-alpha14 | 1.5.0 |
| Navigation 3 UI（`composeApp` の `iosMain`） | なし | 1.2.0 |

### タスク

- ルートにComposeプラグインとKMPライブラリ用プラグインを追加し、Hiltプラグインを2.61へ更新する。
- `gradle/libs.versions.toml` のKotlin、AGP、Hilt、Compose BOM、Material3を更新する。
- Gradle wrapperを9.5.0へ更新する。
- `app`、`composeApp`、`shared` のcompileSdkを、AGP 9系のDSLで37.1に設定する。

```kotlin
compileSdk {
    version = release(37) {
        minorApiLevel = 1
    }
}
```

- Android SDK Platform 37.1を開発マシンとCIで利用できるようにする。
- Kotlin 2.4.20で必要になる型推論エラー（`AppDatabase.kt` の `arrayOf<Any?>` など）を最小修正する。
- 依存解決とコンパイルで出る非推奨警告は記録し、この準備では大規模な移行を混ぜない。

### 確認

- `:app:assembleDebug`
- `:app:testDebugUnitTest`
- `:app:compileDebugAndroidTestKotlin`
- `:shared:jvmTest`
- `:shared:iosSimulatorArm64Test`
- `:composeApp:compileKotlinJvm`
- `:composeApp:compileKotlinIosSimulatorArm64`
- Xcodeの `Slevo` Debugビルド

既存のKotlin 2.4 / CMP 1.13.0検証では、Material3 1.5.0の実験的API opt-in、`BasicTextField` などの非推奨警告、Kotlin/Nativeの初回ツールチェーン取得に注意が必要だった。ビルドを妨げるエラーが出た場合は、事前準備のコミット内で最小修正する。

## 4. アイコン統一

`7cf57a6d` の内容を旧ベース向けに適用する。

- `ArrowBackIosCentered` を `composeApp/commonMain` の共通アイコンとして配置する。
- Android側に重複する定義を残さず、既存のAndroid画面も共通アイコンを参照する。
- `SelectedTopBarScreen` の戻るアイコンをMaterial標準の `ArrowBack` から `ArrowBackIosCentered` へ統一する。
- 単位1・2で移植するカテゴリ一覧・板一覧の戻るボタンも同じアイコンを使う。
- 共通アイコンのPreviewと既存Android画面の戻る操作に回帰がないことを確認する。

## 5. 戻るボタン

`0e66360e` の要件を、旧Androidの画面へ先に反映する。

- `BbsListTopBarScreen` に戻る操作を表示できるようにする。
- カテゴリ一覧と板一覧のAndroidルートから、戻る操作で `navController.popBackStack()` を呼ぶ。
- 既存の `onNavigationClick` はドロワー用として使われていた経緯があるため、戻る操作と混同しない引数設計にする。
- 戻るボタンは `ArrowBackIosCentered` を使い、contentDescriptionは共通の戻る文言に揃える。
- サービス一覧の選択モード用 `SelectedTopBarScreen` は元から戻るボタンを持つため、アイコン統一の対象として確認する。
- カテゴリ一覧・板一覧のAndroid単体テストとエミュレーター操作で戻る動作を確認する。

## 6. Navigation 3の前提整備

単位1で最初の共有画面を載せるときに、iOSホストを二度作り直さないよう、Navigation 3の依存と設定を先に整える。

### 今回入れるもの

- `composeApp` の `iosMain` に `org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0` を追加する。
  - Android側のランタイムclasspathへ入らないことを確認する。
- 必要なシリアライズ依存と `SavedStateConfiguration` の登録方式を準備する。
- iOS最低対応バージョンを17.0へ揃える。
  - `iosApp/Slevo.xcconfig`
  - `iosApp/README.md`
- iOS製品ホストから共通画面を載せるための `MainViewController` / `SlevoCompose` 接続準備を行う。
- ルートは `SavedStateConfiguration` に `subclass(...)` で明示登録する方針を文書化する。

### 今回まだ入れないもの

- 単位1で実装するカテゴリ一覧ルートと画面
- 単位2で実装するサービス一覧・板一覧ルート
- 画面がない状態の仮画面やダミールート

Navigation 3の実際の `NavDisplay`、ルート定義、バックスタックは単位1で最初の共有画面と一緒に接続する。準備段階では依存・最低OS・ホスト接続の下地だけを整え、画面実装と重複する仮ホストは作らない。

## 実施結果

- 作業ブランチ `feature/migrate-kmp-rebuild` は `04abe23e` から作成した。作業ブランチに `verifyApp/` と検証専用コードを含めていない。
- 変更は土台、ビルド更新、アイコン統一、戻るボタン、Navigation 3前提の単位に分けた。
- `:app:assembleDebug`、`:app:testDebugUnitTest`（113ファイル、1051件、失敗・エラー・スキップ0）、`:app:compileDebugAndroidTestKotlin` が成功した。
- `BbsListTopBarScreenTest` の2件をMedium_Phone(AVD)（API 37）とEcho Show 5 2nd Gen（API 30）で実行し、全件成功した。
- Androidエミュレーターでサービス一覧からカテゴリ一覧へ進んで戻ること、カテゴリ一覧から板一覧へ進んで戻ることを確認した。
- `:shared:jvmTest`、`:shared:iosSimulatorArm64Test`、`:composeApp:compileKotlinJvm`、`:composeApp:compileKotlinIosSimulatorArm64` が成功した（この時点の `shared` にテストソースはない）。
- Xcodeの `Slevo` Debugビルド（iPhone 18 Proシミュレーター、iOS 27.2、iOS 17.0 target）が成功し、ビルドしたアプリをインストール・起動してプロセス起動を確認した。
- Androidの `debugRuntimeClasspath` に `navigation3` が含まれないことを確認した。
- ビルドを妨げたため、`FeedbackTooltipIconButton` から外部指定のない `tooltipAnchorPosition` 引数を削除した。CMP 1.13.0では関数シグネチャにexperimental型が現れ、呼び出し側がopt-inエラーになるためで、ツールチップ位置は従来の `TooltipAnchorPosition.Above` のままにした。
- `AppDatabase` の `arrayOf` 3箇所は `arrayOf<Any?>` と明示した。
- 残した警告: AGP 9.3.1の `gradle.properties`・dependency constraints警告、Composeプラグインの `androidLibrary` と依存エイリアス・`compose.desktop.currentOs`、Material 3 1.5.0の `ListItem`・`rememberModalBottomSheetState`・`TabRow`・`largeTopAppBarColors`・`BasicTextField`・`VisualTransformation`、Compose Previewの非推奨警告、Kotlin 2.4.20のannotation target警告、Roomの未使用列警告、テストの `ExperimentalCoroutinesApi` opt-in警告。画面移植の回帰確認を優先し、この準備では置き換えない。

## 事前準備の完了条件

- 検証用コードを保存したブランチと、`04abe23e` から切った作業ブランチがある。
- 作業ブランチに `verifyApp/` と検証専用コードが入っていない。
- 作業ブランチに `:shared` と `:composeApp` の最小土台、製品用 `iosApp/Slevo` プロジェクトがある。
- CMP 1.13.0、Kotlin 2.4.20、AGP 9.3.1、Gradle 9.5.0、compileSdk 37.1、Hilt 2.61で既存Androidアプリと共有コードがビルドできる。
- 既存Android単体テストと `shared` の通常テストが成功する。
- Xcodeの `Slevo` Debugビルドが成功する。
- 戻るアイコンが共通アイコンへ統一されている。
- Androidのカテゴリ一覧・板一覧に戻るボタンが表示され、戻る操作が動く。
- Navigation 3の依存とiOS 17.0設定が入り、Android側へnavigation3が漏れていない。
- 事前準備のコミットは、ブランチ・土台、ビルド更新、アイコン統一、戻るボタン、Navigation 3前提の単位で分ける。

次の実装は [単位1計画](kmp-stage1-rebuild-unit1-plan.md) へ進む。
