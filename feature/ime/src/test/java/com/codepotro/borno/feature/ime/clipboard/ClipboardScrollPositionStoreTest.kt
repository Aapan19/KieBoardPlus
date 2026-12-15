package com.codepotro.borno.feature.ime.clipboard

import org.junit.Assert.assertEquals
import org.junit.Test

class ClipboardScrollPositionStoreTest {

    @Test
    fun get_returnsOriginByDefault() {
        val store = ClipboardScrollPositionStore()
        assertEquals(
            ClipboardScrollPosition(0, 0),
            store.get(ClipboardScrollPositionStore.FILTER_ALL)
        )
    }

    @Test
    fun saveAndGet_keepsAllAndPinnedIndependent() {
        val store = ClipboardScrollPositionStore()

        store.save(ClipboardScrollPositionStore.FILTER_ALL, 12, 48)
        store.save(ClipboardScrollPositionStore.FILTER_PINNED, 3, 15)

        assertEquals(
            ClipboardScrollPosition(12, 48),
            store.get(ClipboardScrollPositionStore.FILTER_ALL)
        )
        assertEquals(
            ClipboardScrollPosition(3, 15),
            store.get(ClipboardScrollPositionStore.FILTER_PINNED)
        )
    }

    @Test
    fun save_clampsNegativeValuesToZero() {
        val store = ClipboardScrollPositionStore()
        store.save(ClipboardScrollPositionStore.FILTER_ALL, -4, -20)

        assertEquals(
            ClipboardScrollPosition(0, 0),
            store.get(ClipboardScrollPositionStore.FILTER_ALL)
        )
    }

    @Test
    fun resolveForItemCount_preservesExactPositionWhenInBoundsAndClampsWhenShrunk() {
        val store = ClipboardScrollPositionStore()
        store.save(ClipboardScrollPositionStore.FILTER_ALL, 10, 64)

        assertEquals(
            ClipboardScrollPosition(10, 64),
            store.resolveForItemCount(ClipboardScrollPositionStore.FILTER_ALL, 15)
        )
        assertEquals(
            ClipboardScrollPosition(4, 0),
            store.resolveForItemCount(ClipboardScrollPositionStore.FILTER_ALL, 5)
        )
        assertEquals(
            ClipboardScrollPosition(0, 0),
            store.resolveForItemCount(ClipboardScrollPositionStore.FILTER_ALL, 0)
        )
    }

    @Test
    fun computeGridItemCount_accountsForSectionHeaders() {
        assertEquals(0, ClipboardScrollPositionStore.computeGridItemCount(true, 0, 0))
        assertEquals(4, ClipboardScrollPositionStore.computeGridItemCount(true, 3, 0))
        assertEquals(3, ClipboardScrollPositionStore.computeGridItemCount(true, 0, 2))
        assertEquals(7, ClipboardScrollPositionStore.computeGridItemCount(true, 3, 2))
        assertEquals(3, ClipboardScrollPositionStore.computeGridItemCount(false, 3, 2))
        assertEquals(0, ClipboardScrollPositionStore.computeGridItemCount(false, 3, 0))
    }
}
