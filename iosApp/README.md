# SlevoのiOSアプリ

Apple SiliconのMacで、XcodeとiOS 17.0以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

## 製品用の画面

`open iosApp/Slevo.xcodeproj` を実行し、iPhoneシミュレーターを選んで `⌘R` で起動する。
ビルド時にGradleが `:composeApp` をコンパイルし、`SlevoCompose` frameworkをリンクする。

事前準備の時点では共有画面の接続口だけを用意しており、画面は単位1で接続する。
方針と実装計画は [移行計画](../../plan/kmp-migration-plan.md) と [段階1の実装計画](../../plan/stage1/kmp-stage1-implementation-plan.md) を参照する。

## 画面履歴の接続方針

iOSの画面履歴はNavigation 3のバックスタックと `NavDisplay` で構成し、`composeApp/iosMain` に置く。
各画面ルートは `@Serializable` の `NavKey` として定義し、`SavedStateConfiguration` の `SerializersModule` に `subclass(...)` で明示登録する。
ルートを追加したときは同じ登録一覧へ追加し、自動登録に依存しない。

`navigation3-ui` は `composeApp` の `iosMain` だけに置き、Android側のランタイム依存へ持ち込まない。
`NavDisplay` と具体的なルート定義は単位1のカテゴリ一覧画面と一緒に追加する。

共有画面のテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test :composeApp:jvmTest :composeApp:iosSimulatorArm64Test
```
