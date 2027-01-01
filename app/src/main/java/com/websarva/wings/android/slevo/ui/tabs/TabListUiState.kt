package com.websarva.wings.android.slevo.ui.tabs

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.text.input.TextFieldValue
import com.websarva.wings.android.slevo.data.model.TabPage
import com.websarva.wings.android.slevo.data.model.ThreadId
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkSheetUiState
import com.websarva.wings.android.slevo.ui.common.bookmark.BookmarkStatusState
import com.websarva.wings.android.slevo.ui.common.reorderable.LongPressMenuMode
import com.websarva.wings.android.slevo.ui.tabs.model.BoardTabInfo
import com.websarva.wings.android.slevo.ui.tabs.model.ThreadTabInfo

/**
 * タブ一覧画面専用の UI 状態を表すデータクラス。
 *
 * 検索、長押し選択、複数選択、削除中状態、詳細 BottomSheet、URL入力ダイアログなど、
 * タブ一覧画面のライフサイクルに紐づく一時 UI 状態を保持する。
 */
data class TabListUiState(
    val isSearchMode: Boolean = false,
    val searchInputValue: TextFieldValue = TextFieldValue(""),
    val pendingSearchFocusRequestId: Long? = null,
    val pendingScrollToTopRequest: TabListScrollToTopRequest? = null,
    val selectedBoardTab: BoardTabInfo? = null,
    val selectedThreadTab: ThreadTabInfo? = null,
    val selectedTabBounds: IntRect? = null,
    val selectionModePage: TabPage? = null,
    val selectedBoardTabKeys: Set<String> = emptySet(),
    val selectedThreadTabIds: Set<ThreadId> = emptySet(),
    val isBulkCloseMenuVisible: Boolean = false,
    val bulkCloseMenuBounds: IntRect? = null,
    val removingBoardTabKeys: Set<String> = emptySet(),
    val removingThreadTabKeys: Set<String> = emptySet(),
    val detailBoardTab: BoardTabInfo? = null,
    val detailThreadTab: ThreadTabInfo? = null,
    val detailBoardBookmarkStatus: BookmarkStatusState = BookmarkStatusState(),
    val detailThreadBookmarkStatus: BookmarkStatusState = BookmarkStatusState(),
    val detailBoardBookmarkSheetState: BookmarkSheetUiState = BookmarkSheetUiState(),
    val detailThreadBookmarkSheetState: BookmarkSheetUiState = BookmarkSheetUiState(),
    val showBoardInfoBottomSheet: Boolean = false,
    val showThreadInfoBottomSheet: Boolean = false,
    val isUrlValidating: Boolean = false,
    val showUrlDialog: Boolean = false,
    val urlErrorMessage: String? = null,
    val tabActionMenuMode: TabActionMenuMode = TabActionMenuMode.None,
    val boardReorderDraft: ReorderDraft? = null,
    val threadReorderDraft: ReorderDraft? = null,
) {
    val searchQuery: String
        get() = searchInputValue.text

    val isInLongPressSelectionMode: Boolean
        get() = selectedBoardTab != null || selectedThreadTab != null

    val isInSelectionMode: Boolean
        get() = selectionModePage != null

    val selectedTabCount: Int
        get() = selectedBoardTabKeys.size + selectedThreadTabIds.size

    /** 長押しPreviewまたはreorder draft中に、親scrollと横スワイプを止めるかを表す。 */
    val isTabGestureLocked: Boolean
        get() = isInLongPressSelectionMode || isInSelectionMode ||
            boardReorderDraft != null || threadReorderDraft != null
}

/**
 * 長押しタブメニューの表示段階を表す型エイリアス。実体は共通の [LongPressMenuMode]。
 */
typealias TabActionMenuMode = LongPressMenuMode
