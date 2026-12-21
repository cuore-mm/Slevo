# KMP段階1再実装：単位1計画

[事前準備計画](kmp-stage1-rebuild-preparation-plan.md)の完了後、旧Androidのコードを基準にカテゴリ一覧画面を共有化する。
単位1の目的は、共通画面の土台をカテゴリ一覧の実画面と一緒に確立し、旧Androidの一覧レイアウトと操作を保ったままiOSでも実際の板メニューからカテゴリ一覧を表示できる状態にすること。

## 前提

- 新ブランチ `feature/migrate-kmp-rebuild` 上で作業する。
- 事前準備でCMP 1.13.0、Kotlin 2.4.20、AGP 9.3.1、Gradle 9.5.0、compileSdk 37.1、Hilt 2.61、戻るアイコン、戻るボタン、Navigation 3の依存・iOS 17.0設定が入っている。
- 旧Androidのコードは基準コミット `04abe23e` のものを使用する。
- 新しく画面全体を作らず、旧ファイル・旧クラス名を基底にして移植する。

## 旧Androidの関連ファイル

- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/category/BoaredCategoryListScreen.kt`
  - `BoaredCategoryListScreen`
  - `CategoryGrid`
  - `BbsCategoryItem`
- `app/src/main/java/com/websarva/wings/android/slevo/data/datasource/remote/impl/BbsMenuDataSourceImpl.kt`
  - 旧AndroidのHTML・JSONメニュー解析
- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/category/BoardCategoryListViewModel.kt`
  - `BoardCategoryListViewModel`
  - `BoardCategoryListUiState`
  - `CategoryInfo`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/BbsListTopBarScreen.kt`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/common/PaddingValuesUtils.kt`
  - `mergeScaffoldPaddingValues`
  - `addPaddingValues`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/navigation/RegisteredBBSNavigation.kt` のカテゴリ一覧ルート
- `app/src/main/java/com/websarva/wings/android/slevo/ui/theme/Theme.kt`、`Color.kt` の配色定義
- iOS製品ホストを接続する `iosApp/Slevo.swift`、`composeApp/src/iosMain/.../MainViewController.kt`

## 移植方針

### 1. 旧画面ファイルをそのまま移植する

`BoaredCategoryListScreen.kt` を `BoardCategoryListScreen.kt` として `composeApp/commonMain` の `slevo.composeapp.category` へ移植する。
ファイル名・関数名のタイポだけ直し、一覧本体の構造は旧コードを維持する。

- `BoardCategoryListScreen`
- `CategoryGrid`
- `BbsCategoryItem`
- 既存のPreview

以下は旧コードから変えない。

- 2列グリッドへの `chunked(2)` 変換
- 末尾が奇数件のときに右セルを空にする構造
- `LazyColumn` の `consumeWindowInsets(contentPadding)` と `contentPadding = addPaddingValues(PaddingValues(8.dp), contentPadding)`
- 行のフォルダーアイコン、8dp間隔、文字スタイル、板数表示、`IntrinsicSize.Min`、区切り線
- アイテムクリックのコールバック構造

必要な最小変更だけを行う。

- Androidモデル `CategoryInfo` を共通の `CategoryListItem` に置き換える
  - `categoryId: Long` は `key: String` に変わる
  - Android側で `key` と `Long` を相互変換する
- `R.string` があればCompose Resourcesへ置き換える
- Previewの色・テーマを共通テーマへ合わせる

### 2. 共通の画面枠・TopBar・余白計算を移植する

- `BbsListTopBarScreen` を旧コードのまま共通化する。
  - 戻るボタンは事前準備で追加した `ArrowBackIosCentered` を使う
  - `onSearchClick` などの既存引数は不要に削除せず、旧構造を基本にする
- `PaddingValuesUtils.kt` を共通化する。
  - `mergeScaffoldPaddingValues` と `addPaddingValues` の計算式は変えない
  - `app` からも参照できるよう可視性だけ調整する
- 共通のカテゴリ一覧画面ラッパーを用意する。
  - `Scaffold` と `BbsListTopBarScreen` を配置する
  - `contentPadding` とScaffoldの `innerPadding` を `mergeScaffoldPaddingValues` で合成する
  - 合成した値を `BoardCategoryListScreen` の `contentPadding` として渡す
  - 一覧本体を外側 `Box` の `padding` で縮めない
- 読み込み中、空、取得失敗、再試行、戻る操作を画面ラッパーまたは一覧側で扱う。
  - 一覧が空・エラーでない場合のグリッド構造は旧コードのまま
  - エラー時の文言・再試行ボタンは既存の共通リソースを使う

### 3. 共通状態とRepository契約

`shared` にカテゴリ一覧の表示用契約を置く。

- `CategoryListItem(key: String, name: String, boardCount: Int)`
- `CategoryListRepository`（`suspend fun loadCategories(): List<CategoryListItem>`）
- `MenuCategory` の一覧を `CategoryListItem` へ変換する共通処理
- 変換テスト
- 板メニュー解析の必要範囲
  - 旧Androidの `BbsMenuDataSourceImpl.kt` にあるHTML/JSON判定、カテゴリ・板の抽出、掲載順・URL解決の仕様を `shared` へ移植する
  - AndroidはMoshi/Jsoupだったため、共通側ではKMP対応のJSON・HTMLライブラリへ置き換える
  - 入出力を旧Androidと揃え、互換テストを置く
  - 事前共通化されていた `BoardCatalog` / `BoardMenu` をそのまま持ち込まず、単位1で必要なメニュー解析から始める
  - `subject.txt` 解析、DAT、投稿フォーム、日時・勢い・並び替えはこの単位で入れない

`composeApp/commonMain` に画面状態とコントローラーを置く。

- `CategoryListUiState`
  - 表示に必要な `title`、`categories`、`isLoading`、`errorMessage`
  - Android専用の `serviceId` などは入れない
- `CategoryListEvent`
  - 少なくとも `Retry`
- `CategoryListController`
  - 読み込み中は重複要求しない
  - 取得失敗時はエラーを保持し、再試行できる
  - `CancellationException` は再throwする
  - ライフサイクルとコルーチンスコープはプラットフォーム側から渡す

旧Androidの `BoardCategoryListUiState` と `CategoryInfo` は共通契約へ置き換える。
ViewModelのルート引数や画面遷移に必要な値はViewModel側に残す。

### 4. Android側の接続

`BoardCategoryListViewModel` はAndroid側に残し、Hilt・`SavedStateHandle`・Room・ライフサイクルを担当する。

- `serviceId` / `serviceName` を `SavedStateHandle` から取得する
- `BbsServiceRepository.getCategoriesWithCount(serviceId)` の結果を `CategoryListItem` へ変換する
- 共通 `CategoryListController` の状態を画面へ公開する
- `CategoryWithBoardCount` → `CategoryListItem` の変換はキーを `categoryId.toString()` にする
- 画面から戻ったカテゴリの `key` を `Long` の `categoryId` に戻してNavigation 2へ渡す

Roomの `Flow` 購読を失わないこと。
現在の試作のように `.first()` で一回だけ取得する形へ変えず、既存のDB更新が画面状態へ反映される経路を維持する。
共通Controllerへ接続する場合も、Flowの更新をControllerへ流すアダプタを置くか、Controllerの入力契約をFlow対応にする。

Androidの `RegisteredBBSNavigation` のカテゴリ一覧ルートでは、旧ホストにあったTopBarとScaffoldの組み立てを共通画面側へ移し、Androidホストは以下だけを渡す。

- ルート引数から作った `CategoryListUiState` とイベント
- カテゴリ選択時のNavigation 2遷移
- 戻る操作
- `appChromePadding`（ルート下部バーの余白）
- `Modifier.fillMaxSize()`

### 5. iOS側の接続

Navigation 3の最初の共有ルートとしてカテゴリ一覧を接続する。

- `MainViewController.kt` にNavigation 3のバックスタックを置く。
- `SavedStateConfiguration` へルートクラスを明示登録する。
- 単位1時点の開始ルートは固定の `5ch.io` 用カテゴリ一覧とする。
- `iosApp/Slevo.swift` の製品ホストを `SlevoCompose` の `MainViewController` へ切り替える。
  - `SlevoVerify` の検証用起動引数や検証処理は検証用プロジェクト側へ残し、製品ホストへ戻さない
- Ktor Darwinで `https://menu.5ch.io/bbsmenu.html` を取得し、既存の板メニュー解析と文字コード変換を使う。
- 取得成功時は `MenuCategory` を `CategoryListItem` へ変換して一覧表示する。
- 取得失敗時はエラーと再試行を表示する。
- 画面端スワイプや戻る操作はNavigation 3のバックスタックと接続する。

### 6. テスト

`composeApp/commonTest` にJVM/iOS両方で実行するテストを追加する。

- `CategoryListControllerTest`
  - 初回読み込み成功
  - 読み込み中の重複要求抑止
  - 失敗後のエラー保持
  - 再試行成功
  - キャンセルの再throw
- `BoardCategoryListScreenTest`
  - 2列グリッドの表示
  - フォルダーアイコン、カテゴリ名、板数表示
  - 奇数件の右セルが空でクリックできないこと
  - カテゴリ選択コールバック
  - 読み込み中、空、エラー、再試行、戻る操作
- 画面テストでは、カテゴリ文字列とクリックイベントだけでなく、旧グリッドの並び順と余白が保たれることを確認する。
- Androidの既存単体テストとinstrumentation testのコンパイルを維持する。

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
- Androidエミュレーターでカテゴリ一覧の2列表示、板数、カテゴリ選択、戻る、エラー・再試行、既存のBottomBarとの余白を確認する
- iOSシミュレーターで実際の板メニューを取得し、カテゴリ一覧の2列表示、戻る操作、画面端スワイプ、失敗時の再試行を確認する

## 完了条件

- `BoaredCategoryListScreen.kt` の旧構造・旧部品を元にした `BoardCategoryListScreen.kt` が共通側に存在する。
- 新しく作り直した2列グリッド実装が残っていない。
- `CategoryGrid` と `BbsCategoryItem` が旧コードの余白・区切り線・セル構造を維持している。
- `BbsListTopBarScreen` と `PaddingValuesUtils` が共通化され、カテゴリ一覧は一覧の `contentPadding` と `consumeWindowInsets` で画面端までスクロールできる。
- Androidの既存Room Flow購読、カテゴリ選択、戻る操作、単体テストに回帰がない。
- iOSシミュレーターで実際の5ch板メニューからカテゴリ一覧を取得・表示し、Navigation 3で戻れる。
- 画面テストとControllerテストがJVM・iOSシミュレーターで成功する。

次の実装は [単位2計画](kmp-stage1-rebuild-unit2-plan.md) へ進む。
