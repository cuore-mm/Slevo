package com.websarva.wings.android.slevo.ui.board.screen

import com.websarva.wings.android.slevo.data.model.ThreadInfo
import com.websarva.wings.android.slevo.ui.board.state.BoardUiState
import slevo.composeapp.board.BoardUiState as SharedBoardUiState
import slevo.thread.ThreadListItem

/**
 * Androidの既存板画面状態を、共有板画面の表示状態へ変換する。
 *
 * NG、既読・新着、検索・並べ替えの結果は既存ViewModel側で反映済みのため、そのまま渡す。
 */
internal fun BoardUiState.toSharedBoardUiState(
    loadErrorMessage: String? = null,
): SharedBoardUiState = SharedBoardUiState(
    title = boardInfo.name,
    threads = threads.orEmpty().map(ThreadInfo::toThreadListItem),
    isLoading = isLoading,
    errorMessage = if (loadFailed) loadErrorMessage else null,
    isSearchActive = isSearchActive,
    searchQuery = searchQuery,
    sortKey = currentSortKey,
    isSortAscending = isSortAscending,
    showSortSheet = showSortSheet,
)

/** Androidの既存スレッド項目を、共有スレ一覧画面の行モデルへ変換する。 */
internal fun ThreadInfo.toThreadListItem(): ThreadListItem = ThreadListItem(
    key = key,
    title = title,
    resCount = resCount,
    date = date,
    momentum = momentum,
    isVisited = isVisited,
    newResCount = newResCount,
    isNew = isNew,
)
