# SlevoのiOSアプリ

Apple SiliconのMacで、XcodeとiOS 17.0以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

## 製品用の画面

`open iosApp/Slevo.xcodeproj` を実行し、iPhoneシミュレーターを選んで `⌘R` で起動する。
ビルド時にGradleが `:composeApp` をコンパイルし、共有サービス一覧からカテゴリ一覧、板一覧、スレ一覧まで移動できる。
実際の `https://menu.5ch.io/bbsmenu.html` と選択した板の `subject.txt` を取得し、スレ一覧では検索、並べ替え、更新、エラー時の再試行を扱う。
現在のiOSの入口は固定の `5ch.io` だけを扱い、サービスの追加・削除はまだ実装していない。

共有画面のテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test :composeApp:jvmTest :composeApp:iosSimulatorArm64Test
```

## デバッグ用の検証アプリ

以下の検証画面は製品用の `composeApp` から参照しない `verifyApp/` に置いている。
検証用のKotlin画面は `verifyApp/` にあり、製品の `iosApp` とは別のXcodeプロジェクトで起動する。

1. リポジトリのルートで `open iosApp/SlevoVerify.xcodeproj` を実行する。
2. Xcodeの実行先にiPhoneシミュレーターを選び、`⌘R` で起動する。ビルド時にGradleが `:verifyApp` をコンパイルする。
3. 「Slevo 動作確認」の2レスが表示されることを確認する。
4. 検証用の板一覧から板とスレッドを選ぶと、レスを表示する。「戻る」で直前の一覧に戻る。
   DATを直接開く場合は「DAT・画像のURL」にShift_JISのDATファイルのURLを入力し、「DATを取得」を押す。スレッドの閲覧用HTMLは対象外。
5. 「更新」は前回末尾の改行を含む範囲を取得し、変更がなければ「変更なし」と表示する。
6. サンプルに戻すには、入力欄を空にして「サンプルを表示」を押す。

キャッシュは表示中のURLの1件だけで、入力を変更すると破棄する。
HTTP 304では前回の内容を使い、416や不正な差分では全文を取り直す。
HTMLの変換は改行、タグとBEアイコンURLの除去、基本的な文字参照と10進数の文字参照に限る。
製品画面と実機の検証項目は[移行計画](../docs/app/kmp-migration-plan.md)を参照。

## 画像表示とズームの検証

「DAT・画像のURL」に拡張子付きのHTTPS画像URLを入力し、「画像を開く」を押す。
ピンチで倍率を変更し、拡大中はドラッグで移動する。ダブルタップで等倍と2.5倍を切り替える。
シミュレーターではOptionキーを押しながらドラッグするとピンチ操作になる。

- JPEG、PNG、WebPはCoil 3とKtorで読み込む。
- GIFはKtorで取得し、Skiaで全フレームを展開する。検証用の上限は入力4 MiB、200フレーム、合計4,194,304画素。
- ズームには `net.engawapg.lib:zoomable` を使う。レス内のURLの自動抽出や画像間のページ切り替えは対象外。

## 投稿フォームとCookieの検証

シミュレーターを1台だけ起動し、`SlevoVerify.xcodeproj` の最新Debug版をインストールする。Xcodeの実行を停止してから、リポジトリのルートで実行する。

```sh
python3 iosApp/verify_post.py
```

スクリプトはMacの `127.0.0.1:18873` にテストサーバーを立て、アプリを初回送信と確認送信の2回に分けて起動する。
通常起動時は送信しない。`initial` と `confirm` の両方に `OK` が出れば、次の確認に成功している。

- 返信とスレ立てのURL、Referer、Content-Type、Shift_JISフォームがAndroid版の比較値と一致する。
- 初回応答のShift_JIS確認HTMLを保存し、再起動後にKsoupでhidden項目を抽出して送る。日本語、改行、記号、絵文字を含む。
- iOS標準ストアの書き出し後にアプリを再起動しても、今回発行したCookieだけを対象パスに送る。期限切れと別パスのCookieは送らない。

実際の掲示板への投稿とAndroid版からのCookie移行は検証対象外。

## RoomとDataStoreの再起動テスト

シミュレーターを1台だけ起動し、`SlevoVerify.xcodeproj` の最新Debug版をインストールする。Xcodeの実行を停止し、リポジトリのルートで次を実行する。

```sh
python3 iosApp/verify_storage.py
```

スクリプトは起動ごとに別のアプリプロセスを使う。次の3行が順に表示されれば成功。

1. `save: OK`：Roomにお気に入りを登録し、Preferences DataStoreの `tree_sort` をオンにする。
2. `restore: OK`：日本語と絵文字を含むタイトル、設定値、今回の実行識別子を照合し、お気に入りを解除して設定をオフにする。
3. `verify: OK`：お気に入りが存在せず、設定が明示的にオフであることを確認する。

保存先はアプリ内の `Library/Application Support/StorageProbe/`。Android版の既存DBやバックアップの移行は対象外。
