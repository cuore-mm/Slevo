# SlevoのiOS検証アプリ

Apple SiliconのMacで、XcodeとiOS 17.2以降のシミュレーター、JDK 17を使う。
初回はKotlin/Nativeと依存ライブラリをダウンロードするため、ネットワーク接続が必要。

1. リポジトリのルートで `open iosApp/Slevo.xcodeproj` を実行する。
2. Xcodeの実行先にiPhoneシミュレーターを選び、`⌘R` で起動する。ビルド時にGradleが `:shared` をコンパイルする。
3. 「Slevo 動作確認」の2レスが表示されることを確認する。
4. 「板一覧」から「5ch.io」、カテゴリ、板の順に選ぶ。実際の板メニューと `subject.txt` を取得し、スレタイ、作成日時、勢い、レス数を表示する。
   スレッドを選ぶとレスを表示する。「戻る」で直前の一覧に戻る。
   DATを直接開く場合は「DAT・画像のURL」にShift_JISのDATファイルのURLを入力し、「DATを取得」を押す。スレッドの閲覧用HTMLは対象外。
5. スレ一覧の「更新」は `subject.txt` を再取得する。レス一覧の「更新」は前回末尾の改行を含む範囲を取得し、変更がなければ「変更なし」と表示する。
6. サンプルに戻すには、入力欄を空にして「サンプルを表示」を押す。

キャッシュは表示中のURLの1件だけで、入力を変更すると破棄する。
HTTP 304では前回の内容を使い、416や不正な差分では全文を取り直す。
HTMLの変換は改行、タグとBEアイコンURLの除去、基本的な文字参照と10進数の文字参照に限る。
実機やネットワークの検証項目は[移行計画](../docs/app/kmp-migration-plan.md)を参照。

共有コードのテストはリポジトリのルートで実行する。

```sh
mise exec -- ./gradlew :shared:jvmTest :shared:iosSimulatorArm64Test
```

実サーバーへの接続を確認するには、最新のDebug版をシミュレーターにインストールし、次を実行する。
アプリが「5ch.io → ニュース → ニュース速報+」を順に開き、実データを確認して板一覧に戻る。成功するとコンソールに `SLEVO_LIVE_BROWSING_OK` が出る。

```sh
xcrun simctl launch --console-pty --terminate-running-process booted com.websarva.slevo.poc -verifyBoardBrowsing YES
```

## 画像表示とズームの検証

「DAT・画像のURL」に拡張子付きのHTTPS画像URLを入力し、「画像を開く」を押す。
ピンチで倍率を変更し、拡大中はドラッグで移動する。ダブルタップで等倍と2.5倍を切り替える。
シミュレーターではOptionキーを押しながらドラッグするとピンチ操作になる。

- JPEG、PNG、WebPはCoil 3とKtorで読み込む。
- GIFはKtorで取得し、Skiaで全フレームを展開する。検証用の上限は入力4 MiB、200フレーム、合計4,194,304画素。
- ズームには `net.engawapg.lib:zoomable` を使う。レス内のURLの自動抽出や画像間のページ切り替えは対象外。

## 投稿フォームとCookieの検証

シミュレーターを1台だけ起動し、最新のDebug版をインストールする。Xcodeの実行を停止してから、リポジトリのルートで実行する。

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

シミュレーターを1台だけ起動し、最新のDebug版をインストールする。Xcodeの実行を停止し、リポジトリのルートで次を実行する。

```sh
python3 iosApp/verify_storage.py
```

スクリプトは起動ごとに別のアプリプロセスを使う。次の3行が順に表示されれば成功。

1. `save: OK`：Roomにお気に入りを登録し、Preferences DataStoreの `tree_sort` をオンにする。
2. `restore: OK`：日本語と絵文字を含むタイトル、設定値、今回の実行識別子を照合し、お気に入りを解除して設定をオフにする。
3. `verify: OK`：お気に入りが存在せず、設定が明示的にオフであることを確認する。

保存先はアプリ内の `Library/Application Support/StorageProbe/`。Android版の既存DBやバックアップの移行は対象外。
