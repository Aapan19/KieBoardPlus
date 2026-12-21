package com.codepotro.borno.feature.ime.clipboard

import java.util.concurrent.ConcurrentHashMap

data class ClipboardScrollPosition(
    val firstVisibleItemIndex: Int = 0,
    val firstVisibleItemScrollOffset: Int = 0
)

/**
 * In-memory store for remembering keyboard clipboard grid scroll positions across
 * panel close/reopen, filter switches, keyboard hide/show, and IME view recreation
 * without retaining Compose layout objects.
 */
class ClipboardScrollPositionStore {

    private val positions = ConcurrentHashMap<String, ClipboardScrollPosition>()

    fun get(filterKey: String): ClipboardScrollPosition {
        return positions[filterKey] ?: ClipboardScrollPosition()
    }

    fun resolveForItemCount(filterKey: String, totalItemCount: Int): ClipboardScrollPosition {
        if (totalItemCount <= 0) return ClipboardScrollPosition()
        val saved = get(filterKey)
        val clampedIndex = saved.firstVisibleItemIndex.coerceIn(0, totalItemCount - 1)
        val clampedOffset = if (clampedIndex == saved.firstVisibleItemIndex) {
            saved.firstVisibleItemScrollOffset.coerceAtLeast(0)
        } else {
            0
        }
        return ClipboardScrollPosition(
            firstVisibleItemIndex = clampedIndex,
            firstVisibleItemScrollOffset = clampedOffset
        )
    }

    fun save(filterKey: String, firstVisibleItemIndex: Int, firstVisibleItemScrollOffset: Int) {
        positions[filterKey] = ClipboardScrollPosition(
            firstVisibleItemIndex = firstVisibleItemIndex.coerceAtLeast(0),
            firstVisibleItemScrollOffset = firstVisibleItemScrollOffset.coerceAtLeast(0)
        )
    }

    fun clear() {
        positions.clear()
    }

    companion object {
        const val FILTER_ALL = "ALL"
        const val FILTER_PINNED = "PINNED"

        val Default: ClipboardScrollPositionStore = ClipboardScrollPositionStore()

        fun computeGridItemCount(
            showRecentSection: Boolean,
            recentCount: Int,
            pinnedCount: Int
        ): Int {
            val recentItems = if (showRecentSection && recentCount > 0) 1 + recentCount else 0
            val pinnedItems = if (pinnedCount > 0) 1 + pinnedCount else 0
            return recentItems + pinnedItems
        }
    }
}
