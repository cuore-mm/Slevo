# KMP段階1再実装：事前準備計画

単位1〜3で新しく作り直した画面実装を、旧Androidのコードを基準に移植し直すための事前準備をまとめる。
この文書は新ブランチ作成後に単位1へ入る前までを対象とし、単位1・2の実装は別計画で扱う。

## 目的と位置づけ

- 旧Androidの画面コードをファイル単位で `composeApp/commonMain` へ移植できる状態にする。
- 単位1・2の実装前に、後から必要になるビルド更新、アイコン統一、戻るボタン、Navigation 3の下地を先に整える。
- 現在の `feature/migrate-kmp` は比較・退避用に残し、上書きやforce-pushはしない。
- 新ブランチを `74bda748`（単位1実装前）から切り、`feature/migrate-kmp-rebuild` とする。
- この計画書は現行ブランチで管理し、新ブランチ作成時に同じ文書を取り込む。
- 現行ブランチの `da46b5d8`、`7cf57a6d`、`0e66360e`、`eab359d4`、`f8e1e549` は参考実装として確認する。履歴をそのままcherry-pickせず、旧ベースに必要な差分だけを適用する。

## 作業順

1. 新ブランチと退避ブランチを用意する
2. ビルド環境をCMP 1.13.0向けに更新する
3. 戻るアイコンを共通化する
4. カテゴリ一覧と板一覧へ戻るボタンを追加する
5. Navigation 3の前提を整える
6. 事前準備のビルド・テスト・Xcodeビルドを確認する
7. 単位1の実装計画へ進む

## 1. ブランチ

- 基準コミット: `74bda748`
- 新ブランチ: `feature/migrate-kmp-rebuild`
- 既存ブランチ: `feature/migrate-kmp`
- 新ブランチでは最初に計画書三本を配置し、その後に事前準備のコミットを積む。
- 既存ブランチへのforce-pushや履歴書き換えは行わない。

## 2. ビルド環境

現行ブランチで検証済みの構成を、旧ベースのビルドファイルへ適用する。

| 対象 | 変更前 | 変更後 |
|---|---|---|
| Compose Multiplatformプラグイン | 1.9.3 | 1.13.0 |
| Kotlin | 2.2.10 | 2.4.20 |
| Android Gradle Plugin | 9.0.1 | 9.3.1 |
| Gradle | 9.1.0 | 9.5.0 |
| Hilt | 2.59.1 | 2.61 |
| compileSdk | 36 | 37.1 |
| AndroidX Compose BOM | 2026.02.00 | 2026.11.01 |
| AndroidX Material3 | 1.5.0-alpha14 | 1.5.0 |
| `verifyApp` のCompose依存 | 1.9.3 | 1.13.0 |
| `verifyApp` のLifecycle | 2.9.5 | 2.11.0 |
| Navigation 3 UI（`composeApp` の `iosMain`） | なし | 1.2.0 |

### タスク

- ルートのComposeプラグイン、Hiltプラグインのバージョンを更新する。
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
- `verifyApp` のCompose・Lifecycle・ui-test依存を更新する。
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
- `:verifyApp:iosSimulatorArm64Test`
- XcodeのDebugビルド

既存のKotlin 2.4 / CMP 1.13.0検証では、Material3 1.5.0の実験的API opt-in、`BasicTextField` などの非推奨警告、Kotlin/Nativeの初回ツールチェーン取得に注意が必要だった。ビルドを妨げるエラーが出た場合は、事前準備のコミット内で最小修正する。

## 3. アイコン統一

`7cf57a6d` の内容を旧ベース向けに適用する。

- `ArrowBackIosCentered` を `composeApp/commonMain` の共通アイコンとして配置する。
- Android側に重複する定義があれば削除し、既存のAndroid画面も共通アイコンを参照する。
- `SelectedTopBarScreen` の戻るアイコンをMaterial標準の `ArrowBack` から `ArrowBackIosCentered` へ統一する。
- 単位1・2で移植するカテゴリ一覧・板一覧の戻るボタンも同じアイコンを使う。
- 共通アイコンのPreviewと既存Android画面の戻る操作に回帰がないことを確認する。

## 4. 戻るボタン

`0e66360e` の要件を、旧Androidの画面へ先に反映する。

- `BbsListTopBarScreen` に戻る操作を表示できるようにする。
- カテゴリ一覧と板一覧のAndroidルートから、戻る操作で `navController.popBackStack()` を呼ぶ。
- 既存の `onNavigationClick` はドロワー用として使われていた経緯があるため、戻る操作と混同しない引数設計にする。
- 戻るボタンは `ArrowBackIosCentered` を使い、contentDescriptionは共通の戻る文言に揃える。
- サービス一覧の選択モード用 `SelectedTopBarScreen` は元から戻るボタンを持つため、アイコン統一の対象として確認する。
- カテゴリ一覧・板一覧のAndroid単体テストとエミュレーター操作で戻る動作を確認する。

## 5. Navigation 3の前提整備

単位1で最初の共有画面を載せるときに、iOSホストを二度作り直さないよう、Navigation 3の依存と設定を先に整える。

### 今回入れるもの

- `composeApp` の `iosMain` に `org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0` を追加する。
  - Android側のランタイムclasspathへ入らないことを確認する。
- 必要なシリアライズ依存と `SavedStateConfiguration` の登録方式を準備する。
- iOS最低対応バージョンを17.0へ揃える。
  - `iosApp/Slevo.xcconfig`
  - `iosApp/SlevoVerify.xcconfig`
  - `iosApp/README.md`
- iOS製品ホストから共通画面を載せるための `MainViewController` / `SlevoCompose` 接続準備を行う。
- ルートは `SavedStateConfiguration` に `subclass(...)` で明示登録する方針を文書化する。

### 今回まだ入れないもの

- 単位1で実装するカテゴリ一覧ルートと画面
- 単位2で実装するサービス一覧・板一覧ルート
- 画面がない状態の仮画面やダミールート

Navigation 3の実際の `NavDisplay`、ルート定義、バックスタックは単位1で最初の共有画面と一緒に接続する。準備段階では依存・最低OS・ホスト接続の下地だけを整え、画面実装と重複する仮ホストは作らない。

## 事前準備の完了条件

- 新ブランチが `74bda748` から作成されている。
- CMP 1.13.0、Kotlin 2.4.20、AGP 9.3.1、Gradle 9.5.0、compileSdk 37.1、Hilt 2.61で既存Androidアプリと共有コードがビルドできる。
- 既存Android単体テストと`shared`・`verifyApp`のテストが成功する。
- Xcode Debugビルドが成功する。
- 戻るアイコンが共通アイコンへ統一されている。
- Androidのカテゴリ一覧・板一覧に戻るボタンが表示され、戻る操作が動く。
- Navigation 3の依存とiOS 17.0設定が入り、Android側へnavigation3が漏れていない。
- 事前準備のコミットは、ビルド更新・アイコン統一・戻るボタン・Navigation 3前提の単位で分ける。

次の実装は [単位1計画](kmp-stage1-rebuild-unit1-plan.md) へ進む。
