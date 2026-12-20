# KMP段階1再実装：単位2計画

[単位1計画](kmp-stage1-rebuild-unit1-plan.md)の完了後、旧Androidのコードを基準にサービス一覧と板一覧を共有化する。
この単位では、旧ファイルに含まれる一覧・カード・ダイアログ・ローディング表示・TopBarをそのまま共通側へ移し、iOSでは未実装の永続化処理だけをTODOコールバックにする。

## 前提

- 新ブランチ `feature/migrate-kmp-rebuild` 上で作業する。
- 事前準備と単位1で、ビルド更新、アイコン統一、戻るボタン、Navigation 3の基盤、`BbsListTopBarScreen`、`PaddingValuesUtils`、共通テーマが入っている。
- 旧Androidのコードは基準コミット `04abe23e` のものを使用する。
- 開発段階の仮置き方針に従い、未実装機能の入口ボタンやダイアログをiOS専用に隠す分岐は追加しない。
  - UIと状態遷移は共通化する
  - iOSで未実装の永続化・送信処理だけを `TODO(kmp)` のコールバックにする

## 旧Androidの関連ファイル

### サービス一覧

- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListScreen.kt`
  - `ServiceListScreen`
  - `SpinnerState`
  - `ServiceCard`
  - `AddBbsDialog`
  - `DeleteBbsDialog`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListTopBarScreen.kt`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/service/ServiceListViewModel.kt`
  - `ServiceListViewModel`
  - `ServiceListUiState`
  - `ServiceInfo`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/common/SelectedTopBarScreen.kt`

### 板一覧

- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/board/CategorisedBoardListScreen.kt`
  - `CategorisedBoardListScreen`
  - `CategorisedBoardItem`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/bbslist/board/BbsBoardViewModel.kt`
  - `BbsBoardViewModel`
  - `BbsBoardUiState`
- `app/src/main/java/com/websarva/wings/android/slevo/ui/navigation/RegisteredBBSNavigation.kt`
  - サービス一覧ルートの `Scaffold` とTopBarの `AnimatedVisibility`
  - カテゴリ一覧から板一覧へのルート

## 移植方針

### 1. サービス一覧の旧画面ファイルをそのまま移植する

`ServiceListScreen.kt` を旧ファイルの構成のまま `composeApp/commonMain` の `slevo.composeapp.service` へ移植する。

含めるもの:

- `ServiceListScreen`
- `SpinnerState`
- `ServiceCard`
- `AddBbsDialog`
- `DeleteBbsDialog`

`ServiceListDialogs.kt` のように分割せず、旧ファイルにあった構成を維持する。
最小変更は次のとおり。

- `ServiceInfo` を共通の `ServiceListItem` へ置き換える
  - `serviceId: Long` は `key: String`
  - 共通画面で使うのは `key`、`name`、`boardCount`
- `selected: Set<Long>` はキー型の `Set<String>` にする
- `R.string` をCompose Resourcesへ置き換える
- Previewのテーマを共通テーマへ合わせる

### 2. サービス一覧の旧挙動を維持する

現在の試作で抜けている次の挙動を、旧コードどおり戻す。

- **スピナー表示**
  - `isLoading` 直後は表示せず、300ms経過後に表示する
  - 表示開始から最低300msは維持する
  - `produceState` と `SpinnerState` を旧コードから移植する
- **一覧余白**
  - `LazyColumn` に `consumeWindowInsets(contentPadding)` を適用する
  - `contentPadding = contentPadding` を一覧へ渡す
  - 一覧を外側 `Box.padding` で縮めない
- **カードと選択状態**
  - `ListItem` のフォルダーアイコン、太字名、板数、選択時の背景色を維持する
  - 通常タップ、長押し、選択モード中のタップの分岐を維持する
- **TopBar切り替え**
  - 通常時は `ServiceListTopBarScreen`、選択時は `SelectedTopBarScreen`
  - 旧 `RegisteredBBSNavigation` にあった `AnimatedVisibility` を使い、通常時のフェードと選択時のスライド＋フェードを維持する
  - TopBarの色・高さ・追加ボタンを維持する
  - 一覧の検索欄は置かない

### 3. サービス一覧の状態・ダイアログ・ViewModelを分離する

#### 共通側

`ServiceListUiState` は画面で使う全状態を共通側に置く。

- `services: List<ServiceListItem>`
- `isLoading`
- `errorMessage`
- `selectMode`
- `selected`（サービスキーの集合）
- `showAddDialog`
- `enteredUrl`
- `showDeleteDialog`
- 画面ラッパーが必要とするタイトルなどの表示項目

`AddBbsDialog` と `DeleteBbsDialog` は共通化する。
URL入力変更、ダイアログ開閉、選択モード切替などの状態遷移も共通状態で扱う。

#### Android側

`ServiceListViewModel` は旧コードを基本にAndroid側へ残し、次を担当する。

- Hilt、`viewModelScope`
- Roomの `getAllServicesWithCount()` のFlow購読
- `AddBbsDialog` 確定時のサービス追加・更新
- `DeleteBbsDialog` 確定時の選択サービス削除
- `AppLogger`
- `ServiceInfo` が持つ `serviceId` / `domain` / `menuUrl` の管理
- 画面から受け取った `key` を `serviceId: Long` に戻す処理
- 共通 `ServiceListUiState` の更新

Androidの既存のFlow購読を `.first()` の一回取得へ変えない。

#### iOS側

- 固定の `5ch.io` 1件を共通 `ServiceListUiState` に設定する。
- 旧 `ServiceListTopBarScreen` の追加ボタンも表示する。
- 追加ボタン押下で `showAddDialog = true` にし、共通 `AddBbsDialog` を表示する。
- URL入力欄の更新とキャンセル・閉じる操作は共通状態で動かす。
- 長押しで選択モードへ入り、`SelectedTopBarScreen` と `DeleteBbsDialog` を表示する。
- iOSの「追加」「削除」確定処理は未実装のため、`TODO(kmp)` のコールバックにする。
  - 将来、KtorやiOS側の保存先を接続したらTODOを置き換える
- 未実装を理由にボタンやダイアログを隠す分岐は追加しない。

### 4. 板一覧の旧画面ファイルをそのまま移植する

`CategorisedBoardListScreen.kt` をファイル・クラス名とも維持して `composeApp/commonMain` の `slevo.composeapp.boardlist` へ移植する。

含めるもの:

- `CategorisedBoardListScreen`
- `CategorisedBoardItem`
- `CategorisedBoardItemPreview`

最小変更:

- `BoardInfo` を共通の `BoardListItem` へ置き換える
  - `name` はそのまま
  - ID・URLは `key` / `url` を使う
- Previewのテーマを共通テーマへ合わせる

維持する旧挙動:

- `boards.chunked(2)` の2列グリッド
- `modifier.consumeWindowInsets(contentPadding)`
- `contentPadding = addPaddingValues(PaddingValues(8.dp), contentPadding)`
- `IntrinsicSize.Min` と `VerticalDivider`
- 最終行だけ下の区切り線を出さない `if (index < rows.lastIndex) HorizontalDivider()`
- 板名だけのシンプルなセル表示とクリック領域

### 5. 板一覧の状態・ViewModel・TopBarを接続する

#### 共通側

- `BoardListUiState(title, boards: List<BoardListItem>, isLoading, errorMessage)`
- `BoardListEvent.Retry`
- `BoardListController`
- 旧 `BbsListTopBarScreen` と `CategorisedBoardListScreen` を配置する薄い画面ラッパー
  - タイトルは旧Androidと同じ `serviceName > categoryName`、カテゴリ名が空なら `serviceName`
  - `contentPadding` は一覧の `contentPadding` として渡す
  - 一覧を外側でpaddingしない

#### Android側

`BbsBoardViewModel` はHilt・`SavedStateHandle`・Roomを担当する。

- `serviceId` / `categoryId` / `serviceName` / `categoryName` をルート引数から取得する
- `categoryId == 0L` ならサービス全体、それ以外はカテゴリ単位で板を取得する
- `BoardEntity` を `BoardListItem(key = boardId.toString(), name, url)` へ変換する
- 画面から受け取った `key` を `Long` の `boardId` に戻してNavigation 2の板画面へ遷移する
- Room Flowの継続購読を維持し、`.first()` の一回取得へ変えない

Androidの `RegisteredBBSNavigation` の板一覧ルートでは、旧ホストのScaffold・TopBarを共通ラッパーへ移し、Androidホストは状態・遷移・戻る・`appChromePadding`を渡すだけにする。

### 6. iOSのNavigation 3へサービス一覧と板一覧を追加する

- 開始ルートをサービス一覧（固定 `5ch.io`）にする。
- サービス選択でカテゴリ一覧へ進む。
- カテゴリ選択で板一覧へ進む。
- 板一覧から戻る操作と画面端スワイプでカテゴリ一覧へ戻り、カテゴリ一覧のスクロール位置を復元する。
- 板選択時の遷移先は単位3で板画面を追加するまでTODOコールバックにする。
  - 板一覧の行自体は表示し、クリック可能なUIは旧Androidと同じにする
- 実際の板メニュー取得、再試行、カテゴリごとの板表示は単位1の共通Repositoryと `MenuBoard.toBoardListItems()` を使う。
- 固定Repositoryを使う `IosBrowsingAppTest` でサービス→カテゴリ→板一覧の遷移と戻る操作を確認する。

### 7. テスト

`composeApp/commonTest` にJVM/iOS両方で実行するテストを追加する。

- サービス一覧画面
  - サービスカードのアイコン、名前、板数、選択背景
  - 通常タップ、長押し、選択モード中のタップ
  - `SpinnerState` の300ms遅延表示と最低300ms表示
  - 空、エラー、再試行
  - 追加ボタン→`AddBbsDialog` 表示、入力更新、キャンセル
  - 選択TopBar、`DeleteBbsDialog` 表示、確定コールバック
  - `ServiceListScreen` の一覧に `contentPadding` が渡ること
- 板一覧画面
  - 2列表示、奇数件の右セルが空でクリックできないこと
  - 最終行だけ下の区切り線がないこと
  - 板選択、読み込み中、空、エラー、再試行
  - `contentPadding` が一覧へ渡ること
- 変換アダプタ
  - `ServiceInfo` / `ServiceListItem` のキー変換
  - `BoardEntity` / `BoardListItem` の変換
  - AndroidのFlow更新が共通UiStateへ反映されること
- 既存Android単体テスト、Compose画面テスト、iOS固定データテストを実行する。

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
- Androidエミュレーターで、サービス一覧の表示、追加ダイアログ、長押し選択、選択TopBar、削除ダイアログキャンセル、カテゴリ遷移、板一覧表示、戻る、BottomBarとの余白を確認する
- iOSシミュレーターで、サービス一覧、追加ボタンとダイアログ表示、カテゴリ一覧、板一覧、戻る操作、画面端スワイプ、実際の板メニュー取得を確認する
- iOSの未実装確定操作がTODOコールバックであり、クラッシュせずダイアログを閉じられることを確認する

## 完了条件

- 旧 `ServiceListScreen.kt` の構成（`SpinnerState` / `ServiceCard` / `AddBbsDialog` / `DeleteBbsDialog`）を維持した共通画面が存在する。
- 旧 `CategorisedBoardListScreen.kt` の構成とレイアウトが維持されている。
- サービス一覧の `contentPadding`・スピナー遅延・TopBar切り替えアニメーションが旧Androidと同じように動く。
- 板一覧の2列表示、`consumeWindowInsets`、`addPaddingValues`、最終行の区切り線条件が維持されている。
- AndroidのRoom Flow購読、追加・更新・削除・選択モード、既存単体テストに回帰がない。
- iOSでサービス一覧からカテゴリ一覧、板一覧までNavigation 3で進み、戻れる。
- iOSでも追加・削除の入口とダイアログUIが表示され、未実装の確定処理だけがTODOコールバックになっている。
- JVM・iOSシミュレーターの共通テストとXcodeビルドが成功する。

単位2完了後は、単位3のスレ一覧・ボトムバー再実装へ進む。
