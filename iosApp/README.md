# SlevoのiOS検証アプリ

Apple SiliconのMacで、XcodeとiOS 17.2以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

1. リポジトリのルートで `open iosApp/Slevo.xcodeproj` を実行する。
2. Xcodeの実行先にiPhoneシミュレーターを選び、`⌘R` で起動する。ビルド時にGradleが `:shared` をコンパイルする。
3. 「Slevo 動作確認」の2レスが表示されることを確認する。
4. 「DATのURL」にShift_JISのDATファイルのURLを入力し、「DATを取得」を押す。スレッドの閲覧用HTMLは対象外。
5. 「更新」を押す。前回末尾の改行を含む範囲を取得し、変更がなければ「変更なし」と表示する。
6. サンプルに戻すには、入力欄を空にして「サンプルを表示」を押す。

キャッシュは表示中のURLの1件だけで、入力を変更すると破棄する。
HTTP 304では前回の内容を使い、416や不正な差分では全文を取り直す。
HTMLの変換は改行、タグとBEアイコンURLの除去、基本的な文字参照と10進数の文字参照に限る。
次の検証項目は[移行計画のフェーズ0](../docs/app/kmp-migration-plan.md)を参照。

共有コードのテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test
```
