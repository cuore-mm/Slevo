# KMP段階1再実装：単位2計画

[単位1計画](kmp-stage1-rebuild-unit1-plan.md)の完了後、旧Androidのコードを基準にサービス一覧と板一覧を共有化する。
この単位では、旧Androidのファイルに含まれる一覧・カード・ダイアログ・TopBarをそのまま共通側へ移し、iOSでは未実装の永続化処理だけを `TODO(kmp)` コールバックにする。

## 前提

- 新ブランチ `feature/migrate-kmp-rebuild` 上で作業する。
- 単位1で、`CategoryListScreen`、`CategoryListController`、`CategoryListContract`、`BbsMenuParser`、`BbsListTopBarScreen`、`PaddingValuesUtils`、共通配色、Navigation 3のiOSホストが入っている。
- 旧Androidのコードは基準コミット `04abe23e` のものを使用する。
- 画面全体を新しく作り直さず、旧ファイル・旧クラス名を基底にする。
- 旧Androidの画面ファイルは共通側へ移動し、移動元の旧ファイルは削除する。
- 新しい画面ファイルは、旧ファイルの周囲に置く薄いラッパーと共通状態・Repository契約だけにする。
- 開発段階の仮置き方針に従い、未実装機能の入口ボタンやダイアログをiOS専用に隠す分岐は追加しない。
  - UIと状態遷移は共通化する
  - iOSで未実装の永続化・送信処理だけを `TODO(kmp)` のコールバックにする

## 1. ほぼそのまま共通へ移動できるファイル

iOSは共通側のファイルをそのまま使う。

| Androidの旧ファイル | 共通側の移動先 | 変更内容 |
|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListScreen.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/service/ServiceListScreen.kt`（移動） | `ServiceListScreen`、`SpinnerState`、`ServiceCard`、`AddBbsDialog`、`DeleteBbsDialog`、Previewを維持する。`ServiceInfo` を `ServiceListItem` に置き換え、`selected` は `Set<String>`、クリックは `ServiceListItem` を渡す形にする。`R.string` をCompose Resourcesへ置き換える。時刻は `System.currentTimeMillis()` からKMP対応の時刻取得へ置き換えるが、スピナーの300ms遅延表示と最低300ms表示は変えない。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListTopBarScreen.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListTopBarScreen.kt`（移動） | パッケージと引数構成を維持する。`R.string.add_board` をCompose Resourcesへ置き換える。CenterAlignedTopAppBarの色・高さ・追加ボタン・Previewを維持する。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/common/SelectedTopBarScreen.kt` | `composeApp/src/commonMain/kotlin/com/websarva/wings/android/slevo/ui/common/SelectedTopBarScreen.kt`（移動） | パッケージを維持し、既存のブックマーク一覧・設定画面のimportを変えない。`R.string.back` と `R.string.selected_count_label` をCompose Resourcesへ置き換える。事前準備の `ArrowBackIosCentered` と戻る引数は維持する。旧ファイルは削除する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/board/CategorisedBoardListScreen.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/boardlist/CategorisedBoardListScreen.kt`（移動） | `CategorisedBoardListScreen`、`CategorisedBoardItem`、Previewを維持する。`BoardInfo` を `BoardListItem` に置き換える。旧ファイルは削除する。 |

`ServiceListScreen` のスピナー、一覧余白、カード、TopBar切り替えは旧コードの構成を変えない。

- `LazyColumn` の `modifier = Modifier.fillMaxSize().consumeWindowInsets(contentPadding)` と `contentPadding = contentPadding` を維持する。
- `ServiceCard` のフォルダーアイコン、太字名、板数、選択時の背景色、通常タップ・長押し・選択モード中のタップ分岐を維持する。
- サービス一覧を外側 `Box` の `padding` で縮めない。
- 旧 `ServiceListScreen` にないエラー専用表示や再試行ボタンは追加しない。

## 2. 共通部分とAndroid固有部分に分けるファイル

Androidの旧ファイルは `app` に残し、共通で使う状態・契約だけを新規ファイルへ切り出す。

| Android側（旧ファイルを残す） | 共通側（新規） | iOS側 | 分け方と維持する挙動 |
|---|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListViewModel.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/service/ServiceListController.kt`<br>`shared/src/commonMain/kotlin/slevo/service/ServiceListContract.kt` | 共通の `ServiceListController` と固定 `5ch.io` 1件を使うため、iOS用のViewModelは作らない | AndroidにはHilt、`viewModelScope`、`BbsServiceRepository.getAllServicesWithCount()` のFlow購読、追加・更新・削除、`AppLogger`、遷移判断用の `serviceId` / `domain` / `menuUrl` 管理を残す。旧 `ServiceListUiState` と `ServiceInfo` は旧ファイルから削除する。`ServiceWithBoardCount` を `ServiceListItem(key = serviceId.toString(), name = displayName ?: domain, boardCount)` へ変換し、画面から受け取った `key` を `serviceId: Long` に戻す。Flowは `.first()` にせず継続購読する。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/board/BbsBoardViewModel.kt` | `composeApp/src/commonMain/kotlin/slevo/composeapp/boardlist/BoardListController.kt`<br>`shared/src/commonMain/kotlin/slevo/board/BoardListContract.kt` | 共通の `BoardListController` と `BoardListRepository` を使うため、iOS用のViewModelは作らない | AndroidにはHilt、`SavedStateHandle`、`serviceId` / `categoryId` / `serviceName` / `categoryName`、`getBoards` / `getBoardsForCategory` のFlow購読を残す。旧 `BbsBoardUiState` は旧ファイルから削除する。`BoardEntity` を `BoardListItem(key = boardId.toString(), name, url)` へ変換し、画面から受け取った `key` を `Long` の `boardId` に戻して板画面へ遷移する。Flowは `.first()` にせず継続購読する。 |

新規 `ServiceListContract.kt` に置くものは、`ServiceListItem(key: String, name: String, boardCount: Int)` とする。

新規 `ServiceListController.kt` に置くものは、`ServiceListUiState` と `ServiceListController` とする。

- `ServiceListUiState` は `services`、`isLoading`、`errorMessage`、`selectMode`、`selected: Set<String>`、`showAddDialog`、`enteredUrl`、`showDeleteDialog` を持つ。
- `ServiceListController` は読み込み状態、ダイアログ開閉、URL入力、選択モード切替、選択解除、ダイアログ確定後の入力クリア・選択解除を担当する。永続化は呼び出し元へ委ねる。
- iOSは固定の `5ch.io` 1件を設定し、追加・削除の入口とダイアログを表示する。URL入力、キャンセル、選択モード切替は共通状態で動かし、追加・削除の確定処理だけを `TODO(kmp)` コールバックにする。
- iOSはAndroidの選択用BottomBarをまだ持たないため、長押しで選択モードへ入り、`SelectedTopBarScreen` と `DeleteBbsDialog` を表示する。Androidは既存どおり選択用BottomBarから削除ダイアログを開く。
- 確定後も画面を操作できるよう、ダイアログを閉じる・入力を消す・選択を解除するUI状態遷移は共通側で行う。未実装の永続化だけを `TODO(kmp)` にする。

新規 `BoardListContract.kt` に置くものは、`BoardListItem(key: String, name: String, url: String)`、`BoardListRepository`、`MenuBoard` から `BoardListItem` への変換処理とする。変換では掲載順を保ち、`MenuBoard.url` を `key` と `url` に使う。

新規 `BoardListController.kt` に置くものは、`BoardListUiState` と `BoardListController` とする。

- `BoardListUiState` は `title`、`boards`、`isLoading`、`errorMessage` を持つ。
- `BoardListController` は読み込み中の重複要求を抑止し、失敗時はエラーを保持する。`CancellationException` は再throwする。
- 再試行ボタンは追加しない。エラー状態は文言表示だけにする。

## 3. OS固有のまま残し、iOSは別に実装するファイル

画面の外側にある画面遷移、TopBar切り替えの画面枠、ダイアログ配置、iOSのNavigation 3接続はOSごとに分ける。Android側ファイルと対応するiOS側ファイルを並べて扱う。

| Android側 | 共通側 | iOS側 | 扱い |
|---|---|---|---|
| `app/src/main/java/com/websarva/wings/android/slevo/ui/navigation/RegisteredBBSNavigation.kt`（サービス一覧ルートを変更） | `composeApp/src/commonMain/kotlin/slevo/composeapp/service/ServiceListScaffold.kt`（新規の薄い画面ラッパー） | `composeApp/src/iosMain/kotlin/slevo/composeapp/MainViewController.kt`（サービス一覧ルートを追加） | 共通ラッパーに、Scaffold、通常時 `ServiceListTopBarScreen` と選択時 `SelectedTopBarScreen` の `AnimatedVisibility`（フェード／上からのスライド＋フェード）、`ServiceListScreen`、`AddBbsDialog`、`DeleteBbsDialog` を移す。Androidホストは状態、サービス選択・長押し、追加・削除の確定処理、戻る操作、`appChromePadding`、`Modifier.fillMaxSize()`だけを渡す。選択モード中のAndroidシステム戻る操作（`BackHandler`）と、`menuUrl` の有無によるカテゴリ一覧／板一覧へのNavigation 2遷移はAndroid側に残す。iOSは固定 `5ch.io` を表示し、サービス選択でカテゴリ一覧へ進む。iOSの追加・削除確定は `TODO(kmp)` コールバックにする。 |
| `app/src/main/java/com/websarva/wings/android/slevo/ui/navigation/RegisteredBBSNavigation.kt`（板一覧ルートを変更） | `composeApp/src/commonMain/kotlin/slevo/composeapp/boardlist/BoardListScreen.kt`（新規の薄い画面ラッパー） | `composeApp/src/iosMain/kotlin/slevo/composeapp/MainViewController.kt`（板一覧ルートを追加）<br>`composeApp/src/iosMain/kotlin/slevo/composeapp/category/RemoteCategoryListRepository.kt`（取得済みメニューと板一覧を返せるよう変更） | 共通ラッパーは `Scaffold` と `BbsListTopBarScreen` を置き、タイトルを旧Androidと同じ `serviceName > categoryName`（カテゴリ名が空なら `serviceName`）にする。`mergeScaffoldPaddingValues` で合成した値を `CategorisedBoardListScreen` の `contentPadding` として渡し、一覧を外側でpaddingしない。Androidホストは板選択時の既存遷移、戻る操作、`appChromePadding`、`Modifier.fillMaxSize()`だけを渡す。iOSは取得済みの `MenuCategory` からカテゴリの板を `toBoardListItems()` で変換して表示し、板選択は単位3で板画面を追加するまで `TODO(kmp)` コールバックにする。 |

新規 `ServiceListScaffold.kt` は画面全体の薄いラッパーとし、一覧本体は `ServiceListScreen.kt` に置く。`ServiceListScreen.kt` にScaffoldやダイアログを重複実装しない。
新規 `BoardListScreen.kt` は画面全体の薄いラッパーとし、一覧本体は `CategorisedBoardListScreen.kt` に置く。`BoardListScreen.kt` に2列グリッドを重複実装しない。

既存の共通ファイルも次の範囲で変更する。

- `composeApp/src/commonMain/kotlin/slevo/composeapp/category/CategoryListScreen.kt` と `BoardCategoryListScreen.kt`
  - iOSでカテゴリ一覧へ戻ったときのスクロール位置を復元できるよう、`LazyListState` を任意引数で受け取り、`CategoryGrid` の `LazyColumn` へ渡す。未指定時は内部で `rememberLazyListState()` を使う。表示構造は変えない。
- `composeApp/src/commonMain/composeResources/values/strings.xml`
  - `add_board`、`message_no_registered_bbs`、`prompt_enter_bbs_menu_or_board_url`、`dialog_confirm_delete_bbs`、`url`、`add`、`cancel`、`delete`、`selected_count_label`、`board_empty` を追加する。
- `composeApp/src/iosMain/kotlin/slevo/composeapp/category/RemoteCategoryListRepository.kt`
  - 取得した `MenuCategory` の一覧をアプリ起動中だけ保持し、カテゴリ一覧の表示モデルとカテゴリごとの板一覧を同じ取得結果から返せるようにする。HTTP取得・文字コード変換の責務は変えない。
- `composeApp/src/iosMain/kotlin/slevo/composeapp/MainViewController.kt`
  - Navigation 3の開始ルートを `ServiceListRoute` にする。`ServiceListRoute`、`CategoryListRoute`、`BoardListRoute(categoryIndex: Int)` を `SavedStateConfiguration` へ `subclass(...)` で明示登録し、サービス→カテゴリ→板一覧のバックスタック、戻る操作、画面端スワイプ、各一覧のスクロール位置保持を接続する。
  - 起動後に板メニューを取得し、サービス一覧の固定 `5ch.io` の板数、カテゴリ一覧、板一覧で同じ取得結果を使う。取得前の板数は0とする。
  - 板選択時の遷移先は単位3で板画面を追加するまで `TODO(kmp)` コールバックにする。板一覧の行自体は表示し、クリック可能なUIは旧Androidと同じにする。
  - 固定データのテストから呼べるよう、Navigation 3の画面履歴と各Controllerの組み立てを internal の `IosBrowsingApp` に置く。`mainViewController()` は起動用クライアントと `RemoteCategoryListRepository` を渡すだけにする。

`app/src/main/java/com/websarva/wings/android/slevo/MainActivity.kt`、`SlevoApplication.kt`、Hilt、Room、`iosApp/Slevo.swift` は単位2では変更しない。

## 変えない表示と操作

- `ServiceListScreen` の `SpinnerState`（300ms遅延表示と最低300ms表示）、`consumeWindowInsets(contentPadding)`、一覧の区切り線、空表示を維持する。
- サービスカードのフォルダーアイコン、太字名、板数、選択時の背景色、通常タップ・長押し・選択モード中のタップ分岐を維持する。
- サービス一覧の検索欄は置かず、TopBarの追加ボタン・戻るボタン・選択件数表示・アイコンを維持する。
- `CategorisedBoardListScreen` の `boards.chunked(2)`、奇数件の右セルを空にする構造、`IntrinsicSize.Min`、`VerticalDivider`、最終行だけ下の区切り線を出さない条件、`consumeWindowInsets(contentPadding)`、`contentPadding = addPaddingValues(PaddingValues(8.dp), contentPadding)` を維持する。
- 板一覧のセルは板名だけのシンプルな表示とクリック領域を維持する。
- 一覧を外側 `Box` の `padding` で縮めず、`contentPadding` と `consumeWindowInsets` で画面端までスクロールできるようにする。
- AndroidのRoom Flow購読、追加・更新・削除・選択モード、既存単体テストに回帰を出さない。
- iOSの未実装確定操作は `TODO(kmp)` コールバックであり、クラッシュせずダイアログを閉じられるようにする。

## テスト

`shared/src/commonTest`、`composeApp/src/commonTest`、`app/src/test` にJVM/iOS両方で実行するテストを追加する。

- `shared/src/commonTest/kotlin/slevo/board/BoardListContractTest.kt`
  - `MenuBoard` から `BoardListItem` への掲載順、名前、URL、`key` の変換を確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/service/ServiceListControllerTest.kt`
  - 読み込み状態、ダイアログ開閉、URL入力、選択モード、選択切替、ダイアログ確定後の入力クリア・選択解除を確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/service/ServiceListScreenTest.kt`
  - カードのフォルダーアイコン、名前、板数、選択背景、通常タップ・長押し・選択モード中のタップを確認する。
  - `SpinnerState` の300ms遅延表示と最低300ms表示、空表示、一覧の `contentPadding` が渡ることを確認する。
  - エラー専用表示・再試行ボタンがないことも確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/service/ServiceListScaffoldTest.kt`
  - 通常TopBarと選択TopBarの切り替え、追加ボタン、`AddBbsDialog` の表示・入力・キャンセル・確定、`DeleteBbsDialog` の表示・キャンセル・確定、戻る操作を確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/boardlist/BoardListControllerTest.kt`
  - 初回読み込み成功、読み込み中の重複要求抑止、失敗後のエラー保持、キャンセルの再throwを確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/boardlist/CategorisedBoardListScreenTest.kt`
  - 2列表示、奇数件の右セルが空でクリックできないこと、最終行だけ下の区切り線がないこと、板選択コールバック、`contentPadding` が一覧へ渡ることを確認する。
- `composeApp/src/commonTest/kotlin/slevo/composeapp/boardlist/BoardListScreenTest.kt`
  - タイトル、戻る操作、読み込み中、空、エラー文言を確認し、再試行ボタンがないことも確認する。
- `app/src/test/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListAdapterTest.kt`
  - `ServiceWithBoardCount` から `ServiceListItem` へのキー・名前・板数の変換を確認する。
- `app/src/test/java/com/websarva/wings/android/slevo/ui/bbslist/board/BoardListAdapterTest.kt`
  - `BoardEntity` から `BoardListItem` へのキー・名前・URLの変換を確認する。
- `composeApp/src/iosTest/kotlin/slevo/composeapp/IosBrowsingAppTest.kt`
  - 固定データでサービス一覧→カテゴリ一覧→板一覧の遷移、戻る操作、カテゴリ一覧のスクロール位置復元、板選択が `TODO(kmp)` でクラッシュしないことを確認する。

Android側の既存単体テストとinstrumentation testのコンパイルを維持し、`BbsListTopBarScreenTest` と既存画面テストを実行する。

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
- Androidエミュレーターで、サービス一覧の表示、追加ダイアログ、長押し選択、選択TopBar、削除ダイアログのキャンセル、カテゴリ遷移、板一覧表示、戻る、BottomBarとの余白を確認する
- iOSシミュレーターで、サービス一覧、追加ボタンとダイアログ表示、カテゴリ一覧、板一覧、戻る操作、画面端スワイプ、実際の板メニュー取得を確認する
- iOSの未実装確定操作が `TODO(kmp)` コールバックであり、クラッシュせずダイアログを閉じられることを確認する

## 完了条件

- 旧 `ServiceListScreen.kt` の構成（`SpinnerState` / `ServiceCard` / `AddBbsDialog` / `DeleteBbsDialog`）を維持した共通画面が存在し、旧ファイルが削除されている。
- `ServiceListTopBarScreen` と `SelectedTopBarScreen` が `composeApp/commonMain` へ移動し、旧ファイルが削除されている。
- 旧 `CategorisedBoardListScreen.kt` の構成とレイアウトが維持され、旧ファイルが削除されている。
- サービス一覧の `contentPadding`・スピナー遅延・TopBar切り替えアニメーションが旧Androidと同じように動く。
- 板一覧の2列表示、`consumeWindowInsets`、`addPaddingValues`、最終行の区切り線条件が維持されている。
- AndroidのRoom Flow購読、追加・更新・削除・選択モード、既存単体テストに回帰がない。
- iOSでサービス一覧からカテゴリ一覧、板一覧までNavigation 3で進み、戻れる。
- iOSでも追加・削除の入口とダイアログUIが表示され、未実装の確定処理だけが `TODO(kmp)` コールバックになっている。
- JVM・iOSシミュレーターの共通テストとXcodeビルドが成功する。

単位2完了後は、単位3のスレ一覧・ボトムバー再実装へ進む。

## 実施結果

2026-12-22に単位2を完了した。

- 旧Androidの `ServiceListScreen.kt`、`ServiceListTopBarScreen.kt`、`SelectedTopBarScreen.kt`、`CategorisedBoardListScreen.kt` を共通側へ移動し、移動元を削除した。
- 共通に `ServiceListContract` / `ServiceListController` / `ServiceListUiState` / `ServiceListScaffold` と、`BoardListContract` / `BoardListController` / `BoardListUiState` / `BoardListScreen` を追加した。`ServiceListScreen` と `CategorisedBoardListScreen` の一覧本体は旧Androidの構成を維持した。
- Androidは `ServiceListViewModel` と `BbsBoardViewModel` を共通Controllerへ接続し、Hilt、Room Flowの継続購読、追加・更新・削除、メニュー有無による遷移を残した。`RegisteredBBSNavigation` は共通ラッパーを呼び、`BackHandler` と `appChromePadding` を維持した。
- iOSは `IosBrowsingApp` に `ServiceListRoute`、`CategoryListRoute`、`BoardListRoute(categoryIndex)` のNavigation 3履歴と `SavedStateConfiguration` の明示登録を置いた。取得済みの板メニューは `IosBrowsingApp` が保持し、カテゴリ一覧・板一覧は同じ取得結果を共通の変換処理で使う。`RemoteCategoryListRepository` はHTTP取得・文字コード変換・板メニュー解析を担当する。
- iOSの長押しは選択モードと `SelectedTopBarScreen`・`DeleteBbsDialog` を表示し、追加・削除の確定処理だけを `TODO(kmp)` にした。板選択は単位3まで `TODO(kmp)` にした。
- カテゴリ一覧の `LazyListState` を共通の任意引数として追加し、iOSで板一覧から戻ったときのスクロール位置を復元した。
- `strings.xml` にサービス一覧・板一覧で使う文言と選択件数ラベルを追加した。

確認結果:

- `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :shared:jvmTest :shared:iosSimulatorArm64Test :composeApp:jvmTest :composeApp:iosSimulatorArm64Test` が成功した。
- Android単体テスト1056件、`shared` のJVM/iOSテスト各5件、`composeApp` のJVMテスト33件・iOSテスト36件がすべて成功した。
- Xcodeの `Slevo` Debugビルドが成功した。
- Androidエミュレーターで、サービス一覧表示、追加ダイアログの表示・キャンセル、長押し選択、選択TopBar、削除ダイアログの表示・キャンセル、選択モード中のシステム戻る操作、カテゴリ一覧、板一覧、戻る操作を確認した。
- iOSシミュレーターの製品用アプリを起動し、実際の5ch板メニューを取得してサービス一覧に `5ch.io (1173)` と追加ボタンが表示されることを確認した。画面遷移、追加・削除ダイアログ、選択解除、カテゴリ一覧のスクロール位置復元は `IosBrowsingAppTest` をiOSシミュレーター向けに実行して確認した。
