# SlevoのiOSアプリ

Apple SiliconのMacで、XcodeとiOS 17.2以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

## 製品用の画面

`open iosApp/Slevo.xcodeproj` を実行し、iPhoneシミュレーターを選んで `⌘R` で起動する。
ビルド時にGradleが `:composeApp` をコンパイルし、`SlevoCompose` frameworkをリンクする。

事前準備の時点では共有画面の接続口だけを用意しており、画面は単位1で接続する。
方針と実装計画は [移行計画](../../plan/kmp-migration-plan.md) と [段階1の実装計画](../../plan/stage1/kmp-stage1-implementation-plan.md) を参照する。

共有画面のテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test :composeApp:jvmTest :composeApp:iosSimulatorArm64Test
```
