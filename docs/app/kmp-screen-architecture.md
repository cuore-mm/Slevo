# 共有画面のアーキテクチャ

段階0で決める、画面全体を共有するときの型と責務の境界。段階1以降の画面はこの形に従う。

## 配置

- 画面全体のComposable、UiState、イベント、状態遷移、画面内の文言とアイコンは `composeApp/commonMain` に置く。
- Repositoryの契約、モデル、解析、計算、OS別の取得・保存実装は `shared` に置く。`shared` はCompose画面を参照しない。
- Androidの `app` とiOSの `iosApp` は、画面コンポーネントを描画せず、状態と操作の接続、ライフサイクル、画面遷移、OS機能を担当する。
- 検証専用画面は `verifyApp` に置き、製品の `composeApp` と `app`、通常のiOS導線から参照しない。

## 共有画面の形

1つの画面を、表示用の状態、ユーザー操作のイベント、状態を処理するコントローラーに分ける。

```kotlin
/** 画面を描画するために必要な値。プラットフォームの型を含めない。 */
data class ExampleUiState(
    val items: List<ExampleItem> = emptyList(),
    val loading: Boolean = false,
    val errorMessage: String? = null,
    val query: String = "",
)

/** ユーザー操作と非同期処理の結果。画面内の操作はすべてここを通す。 */
sealed interface ExampleEvent {
    data class QueryChanged(val value: String) : ExampleEvent
    data object Retry : ExampleEvent
}

/** 画面全体を描画する。状態とイベント送信だけを受け取る。 */
@Composable
fun ExampleScreen(
    state: ExampleUiState,
    onEvent: (ExampleEvent) -> Unit,
    modifier: Modifier = Modifier,
)
```

- `UiState` は不変の値とし、検索モード、検索語、並べ替え、ダイアログ、読み込み中、空、失敗、表示項目を画面の単位で持つ。
- 画面内の状態遷移は共通のコントローラーまたはReducerに置く。ComposableからRepositoryを直接呼ばない。
- `ExampleController` は共通のRepository契約とコルーチンスコープを受け取り、`StateFlow<ExampleUiState>` を公開する。画面の寿命とスコープはプラットフォームが所有する。
- 画面選択や戻る操作のような画面遷移は、状態の一部に閉じ込めず、プラットフォームへ明示的なコールバックまたは効果として渡す。遷移先の画面や履歴はプラットフォームが管理する。
- 画面内の文言はCompose Resourcesに置き、OSの `R.string` や直書きした文言を画面に残さない。テーマと配色も `composeApp` の共通定義を使う。

## プラットフォーム側の接続

| 役割 | Android | iOS |
|---|---|---|
| 状態の保持 | 既存ViewModelが共通コントローラーを保持し、画面の寿命で破棄する | iOSの画面ホストがコントローラーを保持し、画面履歴の寿命で破棄する |
| データ取得 | 既存Hilt・Repository・Room・OkHttpの実装を共通の契約へアダプタで渡す | Ktor Darwinと共有Repository実装を渡す |
| 画面遷移 | Navigation 2、タブ管理、システムの戻る操作 | Navigation 3、戻るボタン、画面端のジェスチャー |
| OSの操作 | カスタムジェスチャー、スクロールバー、共有、通知、権限 | 標準のスクロール、共有シート、通知、権限、写真・ファイル選択 |
| 未実装の機能 | 既存どおり表示し、既存のハンドラへつなぐ | 共有画面の操作にハンドラを渡さず、ボタン自体を表示しない |

## テスト

- コントローラーのテストは `composeApp/commonTest` に置き、固定のRepository実装と仮想時刻で状態遷移を確認する。
- 画面テストは固定のUiStateを渡し、表示、操作のイベント送信、空・エラー表示を確認する。AndroidとiOSの両ターゲットで同じテストを実行する。
- 実機能の確認は、AndroidエミュレーターとXcodeでビルドしたiOSアプリ本体で行う。実サーバーへの接続のために証明書検証を無効化しない。
