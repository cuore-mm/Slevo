# SlevoのiOS検証アプリ

Apple SiliconのMacで、XcodeとiOS 17.2以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

1. リポジトリのルートで `open iosApp/Slevo.xcodeproj` を実行する。
2. Xcodeの実行先にiPhoneシミュレーターを選び、`⌘R` で起動する。ビルド時にGradleが `:shared` をコンパイルする。
3. 「Slevo 動作確認」の2レスが表示されることを確認する。
4. 「DATのURL」にShift_JISのDATファイルのURLを入力し、「DATを取得」を押す。スレッドの閲覧用HTMLは対象外。
5. サンプルに戻すには、入力欄を空にして「サンプルを表示」を押す。

現段階では毎回全文を取得する。HTMLの変換は改行、タグの除去、基本的な文字参照に限る。
次の検証項目は[移行計画のフェーズ0](../docs/app/kmp-migration-plan.md)を参照。

共有コードのテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test
```
