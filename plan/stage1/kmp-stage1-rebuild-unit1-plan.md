# KMP段階1再実装：単位1計画

[事前準備計画](kmp-stage1-rebuild-preparation-plan.md)の完了後、旧Androidのコードを基準にカテゴリ一覧画面を共有化する。
単位1の目的は、共通画面の土台をカテゴリ一覧の実画面と一緒に確立し、旧Androidの一覧レイアウトと操作を保ったままiOSでも実際の板メニューからカテゴリ一覧を表示できる状態にすること。

## 前提

- 新ブランチ `feature/migrate-kmp-rebuild` 上で作業する。
- 事前準備でCMP 1.13.0、Kotlin 2.4.20、AGP 9.3.1、Gradle 9.5.0、compileSdk 37.1、Hilt 2.61、戻るアイコン、戻るボタン、Navigation 3の依存・iOS 17.0設定が入っている。
- 旧Androidのコードは基準コミット `04abe23e` のものを使用する。
- 画面全体を新しく作り直さず、旧ファイル・旧クラス名を基底にする。
- 旧Androidの画面ファイルは共通側へ移動し、移動元の旧ファイルは削除する。
- 新しい画面ファイルは増やさず、共通ラッパー、共通状態、Repository契約、OS固有アダプタだけを新規作成する。

## 1. ほぼそのまま共通へ移動できるファイル

iOSは共通側のファイルをそのまま使う。

| Androidの旧ファイル | 共通側の移動先 | 変更内容 |
|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/category/BoaredCategoryListScreen.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/category/BoardCategoryListScreen.kt`（移動） | ファイル名・関数名の `Boared` を `Board` に直す。`CategoryGrid`、`BbsCategoryItem`、Previewを維持する。`BoardCategoryListUiState` を `CategoryListUiState` に、`CategoryInfo` を `CategoryListItem` に置き換える。エラー時は旧コードのまま中央に `errorMessage` を表示し、再試行ボタンは追加しない。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/BbsListTopBarScreen.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/bbslist/BbsListTopBarScreen.kt`（移動） | パッケージと引数構成を維持する。`R.string.back` をCompose Resourcesの戻る文言へ置き換える。事前準備の `onBack`、`ArrowBackIosCentered` は維持する。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/common/PaddingValuesUtils.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/common/PaddingValuesUtils.kt`（移動） | パッケージと計算式を維持し、`app` と共通画面の両方から参照できる可視性にする。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/theme/Color.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/theme/Color.kt`（移動） | パッケージと定義値を維持する。旧Androidの各画面と新しい共通テーマの両方から参照する。旧ファイルは削除する。 |

`BbsListTopBarScreen` と画面ラッパーで使う文言は、新規 `composeApp/src/commonMain/composeResources/values/strings.xml` に置く。

## 2. 共通部分とAndroid固有部分に分けるファイル

Androidの旧ファイルは `app` に残し、共通で使う部分だけを新規ファイルへ切り出す。iOSでHTTP取得が必要な箇所だけ、対応するiOSファイルを新規作成する。

| Android側（旧ファイルを残す） | 共通側（新規） | iOS側 | 分け方と維持する挙動 |
|---|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/data/datasource/remote/impl/BbsMenuDataSourceImpl.kt` | `shared/src/commonMain/kotlin/slevo/menu/BbsMenuParser.kt`<br>`shared/src/commonMain/kotlin/slevo/category/CategoryListContract.kt` | `composeApp/src/iosMain/kotlin/slevo/composeapp/category/RemoteCategoryListRepository.kt`（新規） | AndroidにはOkHttp取得、ロガー、Hilt、既存 `BbsMenuContent` / `Board` への変換を残す。HTML/JSON判定と解析を共通の `BbsMenuParser` へ移す。iOSはKtor Darwinで取得し、Shift_JISのバイト列変換をiOS側で行って共通の解析とRepository契約へ渡す。`subject.txt`、DAT、投稿、日時・勢い・並び替えは入れない。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/category/BoardCategoryListViewModel.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/category/CategoryListController.kt`<br>`shared/src/commonMain/kotlin/slevo/category/CategoryListContract.kt` | 共通のControllerと契約を使うため、iOS用のViewModelは作らない | AndroidにはHilt、`SavedStateHandle`、`serviceId` / `serviceName`、RoomのFlow購読、Controllerへの接続を残す。旧ファイルの `BoardCategoryListUiState` と `CategoryInfo` は削除する。Flowは `.first()` にせず継続購読し、`CategoryWithBoardCount` を `key = categoryId.toString()` の `CategoryListItem` へ変換する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/theme/Theme.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/theme/ColorScheme.kt`（新規） | 共通の `ColorScheme` を使う | Androidには `SlevoTheme`、動的配色、`LocalIsDarkTheme`、既存の文字設定を残す。共通のライト・ダーク配色を `ColorScheme.kt` に切り出し、移動した `Color.kt` を参照する。 |

新規 `CategoryListController.kt` に置くものは、`CategoryListUiState` と `CategoryListController` とする。
`CategoryListUiState` は `title`、`categories`、`isLoading`、`errorMessage` を持つ。
`CategoryListController` は読み込み中の重複要求を抑止し、失敗時はエラーを保持する。`CancellationException` は再throwする。

新規 `CategoryListContract.kt` に置くものは、`CategoryListItem(key: String, name: String, boardCount: Int)`、`CategoryListRepository`、`MenuCategory` から `CategoryListItem` への変換処理とする。

## 3. OS固有のまま残し、iOSは別に実装するファイル

画面の外側にある画面遷移、起動ホスト、HTTP取得の接続はOSごとに分ける。Android側ファイルと対応するiOS側ファイルを並べて扱う。

| Android側 | 共通側 | iOS側 | 扱い |
|---|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/ui/navigation/RegisteredBBSNavigation.kt`（変更） | `composeApp/src/commonMain/kotlin/slevo/composeapp/category/CategoryListScreen.kt`（新規の薄い画面ラッパー） | `composeApp/src/iosMain/kotlin/slevo/composeapp/MainViewController.kt`（既存の空ホストを書き換え）<br>`composeApp/src/iosMain/kotlin/slevo/composeapp/category/RemoteCategoryListRepository.kt`（新規） | AndroidはNavigation 2を残し、カテゴリ一覧ルートから旧 `Scaffold`、`BbsListTopBarScreen`、`BoaredCategoryListScreen` の組み立てを外して共通の `CategoryListScreen` を呼ぶ。渡すのは状態、カテゴリ選択時の遷移、戻る操作（`navController.popBackStack()`）、`appChromePadding`、`Modifier.fillMaxSize()` だけにする。iOSはNavigation 3のバックスタックと `NavDisplay` を置き、固定の `5ch.io` を開始ルートにする。ルートは `SavedStateConfiguration` へ `subclass(...)` で明示登録し、`RemoteCategoryListRepository` を共通Controllerへ渡す。 |
| `app/src/main/java/com/websarva/wings/android/slevo/MainActivity.kt`、`SlevoApplication.kt`、Hilt、Room | 変更なし | `iosApp/Slevo.swift`（事前準備で接続済みのため変更なし） | 起動・保存基盤は単位1では変更しない。 |

新規 `CategoryListScreen.kt` は画面全体の薄いラッパーとし、一覧本体は `BoardCategoryListScreen.kt` に置く。`Scaffold` と共通化した `BbsListTopBarScreen` を置き、`mergeScaffoldPaddingValues` で合成した余白を `BoardCategoryListScreen` の `contentPadding` として渡す。読み込み中はインジケーター、空のときは共通の空表示を出し、エラー表示は `BoardCategoryListScreen` に任せる。
`CategoryListScreen.kt` に一覧レイアウトを重複実装しない。

iOSの `MainViewController.kt` は `composeApp/build.gradle.kts` の `iosMain` に追加するKtor core / Darwinを利用する。

## 変えない表示と操作

- `CategoryGrid` の `chunked(2)`、奇数件の右セルを空にする構造、`consumeWindowInsets(contentPadding)`、`contentPadding = addPaddingValues(PaddingValues(8.dp), contentPadding)` を維持する。
- `IntrinsicSize.Min`、区切り線、フォルダーアイコン、8dp間隔、文字スタイル、板数表示、クリック処理を維持する。
- 一覧を外側 `Box` の `padding` で縮めず、`contentPadding` と `consumeWindowInsets` で画面端までスクロールできるようにする。
- AndroidのRoom Flow購読、カテゴリ選択、戻る操作、既存の単体テストに回帰を出さない。

## テスト

`shared/src/commonTest` と `composeApp/src/commonTest` にJVM/iOS両方で実行するテストを追加する。

- `shared/src/commonTest/kotlin/slevo/menu/BbsMenuParserTest.kt`
  - HTML/JSON判定、カテゴリ・板の掲載順、相対URL解決、空カテゴリ、解析失敗時と空結果時の `null` を確認する。
- `shared/src/commonTest/kotlin/slevo/category/CategoryListContractTest.kt`
  - 空カテゴリ除外、掲載順、`CategoryListItem` の `key` を確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/category/CategoryListControllerTest.kt`
  - 初回読み込み成功、読み込み中の重複要求抑止、失敗後のエラー保持、キャンセルの再throwを確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/category/CategoryListScreenTest.kt`
  - 2列グリッド、フォルダーアイコン、カテゴリ名、板数、奇数件の右セルが空でクリックできないこと、カテゴリ選択コールバック、読み込み中、空、エラー表示、戻る操作を確認する。
  - エラー表示に再試行ボタンがないことも確認する。
  - 旧グリッドの並び順と余白が保たれることを確認する。
- Android側の既存テストとinstrumentation testのコンパイルを維持し、`BbsListTopBarScreenTest` と `BbsMenuDataSourceImpl` の板メニュー取得結果を固定する互換テストを実行する。

## 確認手順

- `:app:assembleDebug`
- `:app:testDebugUnitTest`
- `:app:compileDebugAndroidTestKotlin`
- `:shared:jvmTest`
- `:shared:iosSimulatorArm64Test`
- `:composeApp:jvmTest`
- `:composeApp:iosSimulatorArm64Test`
- （検証用コードのテストは検証用ブランチ側で実施し、作業ブランチの完了条件に含めない）
- XcodeのDebugビルド
- Androidエミュレーターでカテゴリ一覧の2列表示、板数、カテゴリ選択、戻る、エラー表示、既存のBottomBarとの余白を確認する
- iOSシミュレーターで実際の板メニューを取得し、カテゴリ一覧の2列表示、戻る操作、画面端スワイプ、失敗時のエラー表示を確認する

## 完了条件

- `BoaredCategoryListScreen.kt` の旧構造・旧部品を元にした `BoardCategoryListScreen.kt` が共通側に存在し、旧ファイルが削除されている。
- 新しい一覧レイアウトを作らず、`CategoryGrid` と `BbsCategoryItem` が旧コードの余白・区切り線・セル構造を維持している。
- `BbsListTopBarScreen` と `PaddingValuesUtils` が `composeApp/commonMain` へ移動し、旧ファイルが削除されている。
- `BoardCategoryListViewModel` のRoom Flow購読、カテゴリ選択、戻る操作に回帰がない。
- iOSシミュレーターで実際の5ch板メニューからカテゴリ一覧を取得・表示し、Navigation 3で戻れる。
- 画面テストとControllerテストがJVM・iOSシミュレーターで成功する。

## 実施結果

- `shared` に `BbsMenuParser.kt` と `CategoryListContract.kt` を追加し、HTML/JSONの板メニュー解析とカテゴリ変換を共通化した。
- `composeApp/commonMain` に `BoardCategoryListScreen.kt`、`CategoryListScreen.kt`、`CategoryListController.kt`、`ColorScheme.kt`、`strings.xml` を追加し、`BbsListTopBarScreen.kt`、`PaddingValuesUtils.kt`、`Color.kt` を移動した。旧Androidの該当ファイルは削除した。
- Androidは `BoardCategoryListViewModel` でRoomのFlow購読を維持し、`RegisteredBBSNavigation` から共通画面を呼ぶようにした。`BbsMenuDataSourceImpl` はOkHttp取得と既存型への変換だけを残した。
- iOSは `RemoteCategoryListRepository` でKtor Darwin取得とShift_JIS変換を行い、`MainViewController` にNavigation 3のバックスタックを置いた。エラー表示は旧Androidと同じ文言表示のみとし、再試行ボタンは追加していない。
- `shared` のJVM・iOSテストが各4件、`composeApp` のJVM・iOSテストが各9件、Android単体テストが1054件成功した。Androidの `BbsListTopBarScreenTest` 2件も接続端末で成功した。
- Androidエミュレーターで2列表示、カテゴリ選択から板一覧への遷移、戻る操作、BottomBarとの余白を確認した。iOSシミュレーターで実際の板メニューを取得し、2列のカテゴリ一覧を表示できることを確認した。Xcodeの `Slevo` Debugビルドも成功した。

次の実装は [単位2計画](kmp-stage1-rebuild-unit2-plan.md) へ進む。
