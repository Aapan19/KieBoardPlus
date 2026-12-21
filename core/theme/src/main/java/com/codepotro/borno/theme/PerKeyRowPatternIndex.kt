package com.codepotro.borno.theme

import com.codepotro.borno.common.model.KeyDef
import com.codepotro.borno.common.model.KeyType
import com.codepotro.borno.common.model.KeyboardLayoutDef

object PerKeyReferenceLayouts {
    @Volatile
    var version: Int = 0
        private set

    @Volatile
    private var provider: (() -> List<KeyboardLayoutDef>)? = null

    val hasProvider: Boolean
        get() = provider != null

    fun registerProvider(layoutsProvider: () -> List<KeyboardLayoutDef>) {
        provider = layoutsProvider
        version++
    }

    fun notifyChanged() {
        version++
    }

    fun currentLayouts(): List<KeyboardLayoutDef> = provider?.invoke().orEmpty()
}

object PerKeyRowRole {
    const val NONE: Int = -2
    const val NUMBER_ROW: Int = -1

    fun resolveForRow(
        rowIndex: Int,
        rowKeys: List<KeyDef>,
        isTopNumberRow: Boolean,
        isBottomRow: Boolean,
        isNumberLayout: Boolean,
        isSymbolLayout: Boolean,
        coreAlphaRowOffset: Int
    ): Int {
        if (isBottomRow || isNumberLayout) return NONE
        if (isTopNumberRow) return NUMBER_ROW
        if (isSymbolLayout && rowIndex == 0 && isDigitRow(rowKeys)) return NUMBER_ROW
        return if (coreAlphaRowOffset >= 0) coreAlphaRowOffset else NONE
    }

    fun isDigitRow(rowKeys: List<KeyDef>): Boolean {
        if (rowKeys.size < 8) return false
        var digitCount = 0
        for (i in rowKeys.indices) {
            val k = rowKeys[i]
            if (k.type != KeyType.CHARACTER) continue
            val lbl = k.label
            if (lbl.length == 1 && Character.isDigit(lbl[0])) {
                digitCount++
            }
        }
        return digitCount >= 8
    }
}

class PerKeyRowPatternIndex<T : Any> private constructor(
    val isEmpty: Boolean,
    private val typeOverrides: Array<Any?>,
    private val labelOverrides: Map<String, T>,
    private val coordRows: Array<Array<Any?>?>,
    private val coordRowRepeatable: BooleanArray,
    private val numberRow: Array<Any?>?,
    private val alphaRows: Array<Array<Any?>?>
) {
    @Suppress("UNCHECKED_CAST")
    fun typeOverrideFor(type: KeyType): T? {
        val ord = type.ordinal
        return if (ord in typeOverrides.indices) typeOverrides[ord] as T? else null
    }

    fun labelOverrideFor(rawLabel: String): T? {
        if (labelOverrides.isEmpty() || rawLabel.isEmpty()) return null
        labelOverrides[rawLabel]?.let { return it }
        val normalized = rawLabel.lowercase().trim()
        return if (normalized != rawLabel && normalized.isNotEmpty()) labelOverrides[normalized] else null
    }

    @Suppress("UNCHECKED_CAST")
    fun exactCoordOverrideFor(rowIndex: Int, keyIndex: Int): T? {
        if (rowIndex < 0 || keyIndex < 0 || rowIndex >= coordRows.size) return null
        val row = coordRows[rowIndex] ?: return null
        return if (keyIndex < row.size) row[keyIndex] as T? else null
    }

    @Suppress("UNCHECKED_CAST")
    fun patternOverrideFor(
        rowIndex: Int,
        keyIndex: Int,
        rowRole: Int,
        charKeyIndex: Int
    ): T? {
        if (rowIndex in coordRows.indices && coordRowRepeatable[rowIndex]) {
            val row = coordRows[rowIndex]
            if (row != null && row.isNotEmpty() && keyIndex >= row.size) {
                val wrapped = row[keyIndex % row.size] as T?
                if (wrapped != null) return wrapped
            }
        }

        if (charKeyIndex < 0) return null
        if (rowRole == PerKeyRowRole.NUMBER_ROW) {
            val row = numberRow
            if (row != null && row.isNotEmpty()) {
                return row[charKeyIndex % row.size] as T?
            }
        } else if (rowRole >= 0 && rowRole < alphaRows.size) {
            val row = alphaRows[rowRole]
            if (row != null && row.isNotEmpty()) {
                return row[charKeyIndex % row.size] as T?
            }
        }
        return null
    }

    inline fun resolve(
        rowIndex: Int,
        keyIndex: Int,
        key: KeyDef,
        rowRole: Int = PerKeyRowRole.NONE,
        charKeyIndex: Int = keyIndex,
        extraOverride: T? = null,
        merge: (T, T) -> T
    ): T? {
        if (isEmpty && extraOverride == null) return null

        val typeOverride = typeOverrideFor(key.type)
        val labelOverride = labelOverrideFor(key.label)
        val exactCoordOverride = exactCoordOverrideFor(rowIndex, keyIndex)

        val patternOverride = if (
            labelOverride == null &&
            exactCoordOverride == null &&
            key.type == KeyType.CHARACTER
        ) {
            patternOverrideFor(rowIndex, keyIndex, rowRole, charKeyIndex)
        } else {
            null
        }

        var merged: T? = typeOverride
        if (extraOverride != null) {
            merged = if (merged == null) extraOverride else merge(merged, extraOverride)
        }
        if (patternOverride != null) {
            merged = if (merged == null) patternOverride else merge(merged, patternOverride)
        }
        if (labelOverride != null) {
            merged = if (merged == null) labelOverride else merge(merged, labelOverride)
        }
        if (exactCoordOverride != null) {
            merged = if (merged == null) exactCoordOverride else merge(merged, exactCoordOverride)
        }
        return merged
    }

    companion object {
        private val EMPTY_ANY_ARRAY = emptyArray<Any?>()
        private val EMPTY_2D_ARRAY = emptyArray<Array<Any?>?>()
        private val EMPTY_BOOL_ARRAY = BooleanArray(0)

        private val EMPTY_INSTANCE = PerKeyRowPatternIndex<Any>(
            isEmpty = true,
            typeOverrides = EMPTY_ANY_ARRAY,
            labelOverrides = emptyMap(),
            coordRows = EMPTY_2D_ARRAY,
            coordRowRepeatable = EMPTY_BOOL_ARRAY,
            numberRow = null,
            alphaRows = EMPTY_2D_ARRAY
        )

        private val KEY_TYPE_BY_NAME: Map<String, KeyType> = KeyType.values().associateBy { it.name }

        @Suppress("UNCHECKED_CAST")
        fun <T : Any> empty(): PerKeyRowPatternIndex<T> = EMPTY_INSTANCE as PerKeyRowPatternIndex<T>

        fun <T : Any> build(
            overrides: Map<String, T>,
            referenceLayouts: List<KeyboardLayoutDef> = PerKeyReferenceLayouts.currentLayouts()
        ): PerKeyRowPatternIndex<T> {
            if (overrides.isEmpty()) return empty()

            val typeOverrides = arrayOfNulls<Any?>(KeyType.values().size)
            val labelMap = HashMap<String, T>(overrides.size)
            var maxCoordRow = -1
            var coordEntries: MutableList<Pair<Long, T>>? = null

            for ((rawKey, value) in overrides) {
                val type = KEY_TYPE_BY_NAME[rawKey]
                if (type != null) {
                    typeOverrides[type.ordinal] = value
                    continue
                }
                val packedCoord = parseCoordKey(rawKey)
                if (packedCoord >= 0L) {
                    val row = (packedCoord ushr 32).toInt()
                    if (row > maxCoordRow) maxCoordRow = row
                    val list = coordEntries ?: ArrayList<Pair<Long, T>>(8).also { coordEntries = it }
                    list.add(packedCoord to value)
                    continue
                }
                labelMap[rawKey] = value
                val normalized = rawKey.lowercase().trim()
                if (normalized.isNotEmpty() && normalized != rawKey && !labelMap.containsKey(normalized)) {
                    labelMap[normalized] = value
                }
            }

            val coordRows: Array<Array<Any?>?>
            val coordRowRepeatable: BooleanArray
            val parsedCoords = coordEntries
            if (parsedCoords != null && maxCoordRow >= 0) {
                val maxColsPerRow = IntArray(maxCoordRow + 1) { -1 }
                for (i in parsedCoords.indices) {
                    val packed = parsedCoords[i].first
                    val row = (packed ushr 32).toInt()
                    val col = (packed and 0xFFFFFFFFL).toInt()
                    if (col > maxColsPerRow[row]) maxColsPerRow[row] = col
                }
                coordRows = arrayOfNulls(maxCoordRow + 1)
                coordRowRepeatable = BooleanArray(maxCoordRow + 1)
                val countsPerRow = IntArray(maxCoordRow + 1)
                for (i in parsedCoords.indices) {
                    val (packed, value) = parsedCoords[i]
                    val row = (packed ushr 32).toInt()
                    val col = (packed and 0xFFFFFFFFL).toInt()
                    val rowArr = coordRows[row] ?: arrayOfNulls<Any?>(maxColsPerRow[row] + 1).also {
                        coordRows[row] = it
                    }
                    if (rowArr[col] == null) countsPerRow[row]++
                    rowArr[col] = value
                }
                for (r in 0..maxCoordRow) {
                    val rowArr = coordRows[r]
                    coordRowRepeatable[r] = rowArr != null && rowArr[0] != null && countsPerRow[r] >= 2
                }
            } else {
                coordRows = EMPTY_2D_ARRAY
                coordRowRepeatable = EMPTY_BOOL_ARRAY
            }

            val bestLayout = if (labelMap.isNotEmpty() && referenceLayouts.isNotEmpty()) {
                findBestMatchingLayout(labelMap, referenceLayouts)
            } else {
                null
            }

            val numberRow = if (labelMap.isNotEmpty()) {
                buildNumberRowPattern(labelMap, bestLayout)
            } else {
                null
            }

            val alphaRows = if (bestLayout != null) {
                buildAlphaRowPatterns(labelMap, bestLayout)
            } else {
                EMPTY_2D_ARRAY
            }

            return PerKeyRowPatternIndex(
                isEmpty = false,
                typeOverrides = typeOverrides,
                labelOverrides = labelMap,
                coordRows = coordRows,
                coordRowRepeatable = coordRowRepeatable,
                numberRow = numberRow,
                alphaRows = alphaRows
            )
        }

        private fun <T : Any> lookupLabel(labelMap: Map<String, T>, rawLabel: String): T? {
            if (rawLabel.isEmpty()) return null
            labelMap[rawLabel]?.let { return it }
            val normalized = rawLabel.lowercase().trim()
            return if (normalized != rawLabel && normalized.isNotEmpty()) labelMap[normalized] else null
        }

        private fun <T : Any> findBestMatchingLayout(
            labelMap: Map<String, T>,
            referenceLayouts: List<KeyboardLayoutDef>
        ): KeyboardLayoutDef? {
            var bestLayout: KeyboardLayoutDef? = null
            var bestMatchCount = 0
            for (layout in referenceLayouts) {
                if (layout.isSymbolsLayout() || layout.rows.size < 2) continue
                val charRowCount = layout.rows.size - 1
                var matches = 0
                for (r in 0 until charRowCount) {
                    val keys = layout.rows[r].keys
                    for (kIdx in keys.indices) {
                        val k = keys[kIdx]
                        if (k.type != KeyType.CHARACTER) continue
                        if (lookupLabel(labelMap, k.label) != null) {
                            matches++
                        }
                    }
                }
                if (matches > bestMatchCount) {
                    bestMatchCount = matches
                    bestLayout = layout
                }
            }
            return bestLayout
        }

        private fun <T : Any> buildNumberRowPattern(
            labelMap: Map<String, T>,
            bestLayout: KeyboardLayoutDef?
        ): Array<Any?>? {
            val layoutNumKeys = bestLayout?.numberRow?.keys
            val slotCount = if (layoutNumKeys != null && layoutNumKeys.size > 10) layoutNumKeys.size else 10
            var slots: Array<Any?>? = null

            for ((label, style) in labelMap) {
                if (label.length != 1) continue
                val ch = label[0]
                if (!Character.isDigit(ch)) continue
                val numeric = Character.getNumericValue(ch)
                if (numeric !in 0..9) continue
                val slotIdx = (numeric + 9) % 10
                val arr = slots ?: arrayOfNulls<Any?>(slotCount).also { slots = it }
                if (arr[slotIdx] == null || ch in '0'..'9') {
                    arr[slotIdx] = style
                }
            }

            if (layoutNumKeys != null) {
                var cIdx = 0
                for (kIdx in layoutNumKeys.indices) {
                    val k = layoutNumKeys[kIdx]
                    if (k.type != KeyType.CHARACTER) continue
                    if (cIdx < slotCount) {
                        val style = lookupLabel(labelMap, k.label)
                        if (style != null) {
                            val arr = slots ?: arrayOfNulls<Any?>(slotCount).also { slots = it }
                            if (arr[cIdx] == null) {
                                arr[cIdx] = style
                            }
                        }
                    }
                    cIdx++
                }
            }

            return slots
        }

        private fun <T : Any> buildAlphaRowPatterns(
            labelMap: Map<String, T>,
            matchedLayout: KeyboardLayoutDef
        ): Array<Array<Any?>?> {
            val charRowCount = (matchedLayout.rows.size - 1).coerceAtLeast(0)
            if (charRowCount == 0) return EMPTY_2D_ARRAY

            val alphaRows = arrayOfNulls<Array<Any?>?>(charRowCount)
            var anyRowMatched = false
            for (r in 0 until charRowCount) {
                val keys = matchedLayout.rows[r].keys
                var charCount = 0
                for (kIdx in keys.indices) {
                    if (keys[kIdx].type == KeyType.CHARACTER) charCount++
                }
                if (charCount == 0) continue

                var rowArr: Array<Any?>? = null
                var cIdx = 0
                for (kIdx in keys.indices) {
                    val k = keys[kIdx]
                    if (k.type != KeyType.CHARACTER) continue
                    val style = lookupLabel(labelMap, k.label)
                    if (style != null) {
                        val arr = rowArr ?: arrayOfNulls<Any?>(charCount).also { rowArr = it }
                        arr[cIdx] = style
                    }
                    cIdx++
                }
                if (rowArr != null) {
                    alphaRows[r] = rowArr
                    anyRowMatched = true
                }
            }
            return if (anyRowMatched) alphaRows else EMPTY_2D_ARRAY
        }

        private fun parseCoordKey(key: String): Long {
            val sep = key.indexOf('_')
            if (sep <= 0 || sep >= key.lastIndex) return -1L
            var row = 0
            for (i in 0 until sep) {
                val d = key[i] - '0'
                if (d !in 0..9) return -1L
                row = row * 10 + d
                if (row > 64) return -1L
            }
            var col = 0
            for (i in (sep + 1) until key.length) {
                val d = key[i] - '0'
                if (d !in 0..9) return -1L
                col = col * 10 + d
                if (col > 64) return -1L
            }
            return (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)
        }
    }
}
