package com.messenger.prime

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure, zero-allocation-friendly geometry and protocol helpers for adaptive multi-media grids
 * (2..10 attachments) and per-attachment replies.
 */
object MultiMediaLayoutHelper {

    const val MAX_GRID_ITEMS = 10
    const val STYLE_GRID = "grid"
    const val STYLE_COLLAGE = "collage"

    class TileLayout {
        @JvmField var left: Int = 0
        @JvmField var top: Int = 0
        @JvmField var right: Int = 0
        @JvmField var bottom: Int = 0
        @JvmField var tlRadius: Float = 0f
        @JvmField var trRadius: Float = 0f
        @JvmField var brRadius: Float = 0f
        @JvmField var blRadius: Float = 0f

        fun width(): Int = max(0, right - left)
        fun height(): Int = max(0, bottom - top)
        fun contains(x: Float, y: Float): Boolean = x >= left && x <= right && y >= top && y <= bottom
    }

    @JvmStatic
    fun clampAspect(aspect: Float): Float {
        if (aspect.isNaN() || aspect.isInfinite() || aspect <= 0f) return 1f
        return aspect.coerceIn(0.55f, 1.85f)
    }

    /**
     * Computes adaptive mosaic coordinates into pre-allocated [outTiles] for 1..10 items.
     * Returns total grid height in pixels.
     */
    @JvmStatic
    fun computeGridLayout(
        count: Int,
        aspects: FloatArray,
        totalWidthPx: Int,
        gapPx: Int,
        density: Float,
        topOuterRadiusPx: Float,
        bottomOuterRadiusPx: Float,
        seamRadiusPx: Float,
        outTiles: Array<TileLayout>
    ): Int {
        val safeCount = count.coerceIn(0, outTiles.size)
        if (safeCount <= 0 || totalWidthPx <= 0) return 0

        val d = max(1f, density)
        val gap = max(1, gapPx)

        fun aspectAt(idx: Int): Float =
            if (idx < aspects.size) clampAspect(aspects[idx]) else 1f

        if (safeCount == 1) {
            val h = (totalWidthPx / aspectAt(0)).roundToInt()
                .coerceIn((120 * d).roundToInt(), (260 * d).roundToInt())
            val t = outTiles[0]
            t.left = 0; t.top = 0; t.right = totalWidthPx; t.bottom = h
            t.tlRadius = topOuterRadiusPx; t.trRadius = topOuterRadiusPx
            t.blRadius = bottomOuterRadiusPx; t.brRadius = bottomOuterRadiusPx
            return h
        }

        // Special 3-item vertical mosaic when first item is clearly portrait and items 1,2 are not wide
        if (safeCount == 3 && aspectAt(0) <= 0.85f) {
            val leftAspect = aspectAt(0)
            val rightTopAspect = aspectAt(1)
            val rightBotAspect = aspectAt(2)
            val rightStackAspect = 1f / ((1f / rightTopAspect) + (1f / rightBotAspect))
            val sumA = leftAspect + max(0.45f, rightStackAspect)
            val availW = max(1, totalWidthPx - gap)
            val leftW = (availW * (leftAspect / sumA)).roundToInt()
                .coerceIn((availW * 0.42f).roundToInt(), (availW * 0.64f).roundToInt())
            val totalH = (leftW / leftAspect).roundToInt()
                .coerceIn((150 * d).roundToInt(), (236 * d).roundToInt())
            val splitRatio = (1f / rightTopAspect) / ((1f / rightTopAspect) + (1f / rightBotAspect))
            val topH = ((totalH - gap) * splitRatio).roundToInt()
                .coerceIn((64 * d).roundToInt(), max((64 * d).roundToInt(), totalH - gap - (64 * d).roundToInt()))

            val t0 = outTiles[0]
            t0.left = 0; t0.top = 0; t0.right = leftW; t0.bottom = totalH
            t0.tlRadius = topOuterRadiusPx; t0.trRadius = seamRadiusPx
            t0.blRadius = bottomOuterRadiusPx; t0.brRadius = seamRadiusPx

            val t1 = outTiles[1]
            t1.left = leftW + gap; t1.top = 0; t1.right = totalWidthPx; t1.bottom = topH
            t1.tlRadius = seamRadiusPx; t1.trRadius = topOuterRadiusPx
            t1.blRadius = seamRadiusPx; t1.brRadius = seamRadiusPx

            val t2 = outTiles[2]
            t2.left = leftW + gap; t2.top = topH + gap; t2.right = totalWidthPx; t2.bottom = totalH
            t2.tlRadius = seamRadiusPx; t2.trRadius = seamRadiusPx
            t2.blRadius = seamRadiusPx; t2.brRadius = bottomOuterRadiusPx

            return totalH
        }

        // Row partition for 2..10 items
        val rowSizes = chooseRowPartition(safeCount, aspects)
        val rowCount = rowSizes.size

        val minRowH: Int
        val maxRowH: Int
        when {
            safeCount <= 2 -> { minRowH = (108 * d).roundToInt(); maxRowH = (204 * d).roundToInt() }
            safeCount <= 4 -> { minRowH = (86 * d).roundToInt(); maxRowH = (164 * d).roundToInt() }
            safeCount <= 6 -> { minRowH = (76 * d).roundToInt(); maxRowH = (134 * d).roundToInt() }
            else -> { minRowH = (66 * d).roundToInt(); maxRowH = (116 * d).roundToInt() }
        }

        var cursorY = 0
        var itemIdx = 0
        for (r in 0 until rowCount) {
            val cols = rowSizes[r]
            if (cols <= 0) continue

            val availW = max(1, totalWidthPx - (cols - 1) * gap)
            var sumAspects = 0f
            for (c in 0 until cols) {
                sumAspects += aspectAt(itemIdx + c)
            }
            if (sumAspects <= 0f) sumAspects = cols.toFloat()

            // Single wide row (cols == 1) gets slightly taller max cap so hero item shines
            val rowMax = if (cols == 1) (maxRowH * 1.25f).roundToInt() else maxRowH
            val rowH = (availW / sumAspects).roundToInt().coerceIn(minRowH, max(minRowH, rowMax))

            val isTopRow = (r == 0)
            val isBottomRow = (r == rowCount - 1)

            var cursorX = 0
            val minTileW = min((48 * d).roundToInt(), availW / cols)
            var remainingW = availW
            var remainingAspects = sumAspects

            for (c in 0 until cols) {
                val tile = outTiles[itemIdx + c]
                val isFirstCol = (c == 0)
                val isLastCol = (c == cols - 1)

                val tileW = if (isLastCol) {
                    max(1, totalWidthPx - cursorX)
                } else {
                    val a = aspectAt(itemIdx + c)
                    val colsAfter = cols - c - 1
                    val maxAllowed = max(minTileW, remainingW - colsAfter * minTileW)
                    val rawW = (remainingW * (a / remainingAspects)).roundToInt()
                    val clampedW = rawW.coerceIn(minTileW, maxAllowed)
                    remainingW -= clampedW
                    remainingAspects = max(0.01f, remainingAspects - a)
                    clampedW
                }

                tile.left = cursorX
                tile.top = cursorY
                tile.right = if (isLastCol) totalWidthPx else (cursorX + tileW)
                tile.bottom = cursorY + rowH

                tile.tlRadius = if (isTopRow && isFirstCol) topOuterRadiusPx else seamRadiusPx
                tile.trRadius = if (isTopRow && isLastCol) topOuterRadiusPx else seamRadiusPx
                tile.blRadius = if (isBottomRow && isFirstCol) bottomOuterRadiusPx else seamRadiusPx
                tile.brRadius = if (isBottomRow && isLastCol) bottomOuterRadiusPx else seamRadiusPx

                cursorX = tile.right + gap
            }

            itemIdx += cols
            cursorY += rowH
            if (!isBottomRow) {
                cursorY += gap
            }
        }

        return cursorY
    }

    private fun chooseRowPartition(count: Int, aspects: FloatArray): IntArray {
        fun a(idx: Int): Float = if (idx < aspects.size) clampAspect(aspects[idx]) else 1f
        return when (count) {
            2 -> if (a(0) >= 1.32f && a(1) >= 1.32f) intArrayOf(1, 1) else intArrayOf(2)
            3 -> intArrayOf(1, 2)
            4 -> if (a(0) >= 1.35f) intArrayOf(1, 3) else intArrayOf(2, 2)
            5 -> if (a(0) >= 1.45f) intArrayOf(1, 2, 2) else intArrayOf(2, 3)
            6 -> if (a(0) >= 1.4f && a(1) >= 1.2f) intArrayOf(2, 2, 2) else intArrayOf(3, 3)
            7 -> if (a(0) >= 1.35f) intArrayOf(1, 3, 3) else intArrayOf(2, 2, 3)
            8 -> intArrayOf(2, 3, 3)
            9 -> intArrayOf(3, 3, 3)
            10 -> intArrayOf(2, 3, 2, 3)
            else -> {
                val rows = mutableListOf<Int>()
                var remaining = count
                if (remaining % 3 == 1) {
                    rows.add(2)
                    rows.add(2)
                    remaining -= 4
                } else if (remaining % 3 == 2) {
                    rows.add(2)
                    remaining -= 2
                }
                while (remaining > 0) {
                    val take = min(3, remaining)
                    rows.add(take)
                    remaining -= take
                }
                rows.toIntArray()
            }
        }
    }

    @JvmStatic
    fun formatAttachmentReplyLabel(
        isVideo: Boolean,
        attachmentIndex: Int,
        totalCount: Int,
        caption: String?
    ): String {
        val kind = if (isVideo) "Видео" else "Фото"
        val base = if (totalCount > 1 && attachmentIndex >= 0) {
            "$kind ${attachmentIndex + 1} из $totalCount"
        } else {
            kind
        }
        val cleanCap = caption?.trim().orEmpty()
        return if (cleanCap.isNotEmpty() &&
            cleanCap != "Фото" &&
            cleanCap != "Фотография" &&
            cleanCap != "Видео" &&
            cleanCap != "Видеозапись" &&
            !cleanCap.startsWith("STICKER:")
        ) {
            "$base · $cleanCap"
        } else {
            base
        }
    }

    @JvmStatic
    fun resolveMultiLayoutStyle(explicitStyle: String?, itemCount: Int): String {
        if (itemCount <= 1) return STYLE_COLLAGE
        if (STYLE_GRID.equals(explicitStyle, ignoreCase = true)) return STYLE_GRID
        if (STYLE_COLLAGE.equals(explicitStyle, ignoreCase = true)) return STYLE_COLLAGE
        return if (itemCount == 2) STYLE_GRID else STYLE_COLLAGE
    }

    @JvmStatic
    fun extractTagValue(header: String?, tag: String): String? {
        if (header.isNullOrEmpty() || tag.isEmpty()) return null
        val idx = header.indexOf(tag)
        if (idx == -1) return null
        val start = idx + tag.length
        val end = header.indexOf(":::", start)
        return (if (end == -1) header.substring(start) else header.substring(start, end)).trim()
    }

    data class ReplyWireParts(
        @JvmField val replyToId: String?,
        @JvmField val replyToSender: String?,
        @JvmField val replyToText: String?,
        @JvmField val replyToAttachmentIndex: Int
    )

    @JvmStatic
    fun buildReplyWireSuffix(
        replyToId: String?,
        replyToSender: String?,
        replyToText: String?,
        replyToAttachmentIndex: Int
    ): String {
        if (replyToId.isNullOrEmpty()) return ""
        val safeSender = replyToSender ?: ""
        val safeText = (replyToText ?: "").replace(":::", " ")
        val sb = StringBuilder()
        sb.append(":::REPLY:::")
            .append(replyToId)
            .append(":::")
            .append(safeSender)
            .append(":::")
            .append(safeText)
        if (replyToAttachmentIndex >= 0) {
            sb.append(":::REPLY_ATT:::").append(replyToAttachmentIndex)
        }
        return sb.toString()
    }

    @JvmStatic
    fun parseReplyWirePayload(replyPayload: String?): ReplyWireParts {
        if (replyPayload.isNullOrEmpty()) {
            return ReplyWireParts(null, null, null, -1)
        }
        val parts = replyPayload.split(":::")
        val id = parts.getOrNull(0)?.takeIf { it.isNotEmpty() }
        val sender = parts.getOrNull(1)
        val text = parts.getOrNull(2)
        var attIdx = -1
        for (i in 3 until parts.size - 1) {
            if ("REPLY_ATT" == parts[i]) {
                attIdx = parts[i + 1].trim().toIntOrNull() ?: -1
                if (attIdx < 0) attIdx = -1
                break
            }
        }
        return ReplyWireParts(id, sender, text, attIdx)
    }

    @JvmStatic
    fun parseReplyFromHeader(headerStr: String?): ReplyWireParts {
        if (headerStr.isNullOrEmpty()) return ReplyWireParts(null, null, null, -1)
        val replyMarker = ":::REPLY:::"
        val idx = headerStr.indexOf(replyMarker)
        if (idx == -1) return ReplyWireParts(null, null, null, -1)
        val start = idx + replyMarker.length
        // Stop before any other well-known trailing tags like :::HEADER_END:::
        val endHeaderTag = headerStr.indexOf(":::HEADER_END:::", start)
        val sub = if (endHeaderTag != -1) headerStr.substring(start, endHeaderTag) else headerStr.substring(start)
        val parts = sub.split(":::")
        val id = parts.getOrNull(0)?.takeIf { it.isNotEmpty() }
        val sender = parts.getOrNull(1)
        // If text is followed by known tag names (DURATION, IS_VIDEO, MSG_TYPE, AMPS, LAYOUT, REPLY_ATT), stop there
        val textCandidate = parts.getOrNull(2)
        val knownTag = setOf("DURATION", "IS_VIDEO", "MSG_TYPE", "AMPS", "LAYOUT", "REPLY_ATT", "SIZES", "HEADER_END")
        val text = if (textCandidate != null && knownTag.contains(textCandidate)) "" else textCandidate

        var attIdx = -1
        val attStr = extractTagValue(headerStr, ":::REPLY_ATT:::")
        if (attStr != null) {
            attIdx = attStr.toIntOrNull() ?: -1
            if (attIdx < 0) attIdx = -1
        }
        return ReplyWireParts(id, sender, text, attIdx)
    }

    @JvmStatic
    fun filterIndicesInOrder(totalCount: Int, selectedIndices: Collection<Int>?): IntArray {
        if (totalCount <= 0 || selectedIndices.isNullOrEmpty()) return IntArray(0)
        val result = ArrayList<Int>(selectedIndices.size)
        for (i in 0 until totalCount) {
            if (selectedIndices.contains(i)) {
                result.add(i)
            }
        }
        return result.toIntArray()
    }

    @JvmStatic
    fun computeRemainingIndices(totalCount: Int, removedIndices: Collection<Int>?): IntArray {
        if (totalCount <= 0) return IntArray(0)
        if (removedIndices.isNullOrEmpty()) {
            return IntArray(totalCount) { it }
        }
        val result = ArrayList<Int>(totalCount)
        for (i in 0 until totalCount) {
            if (!removedIndices.contains(i)) {
                result.add(i)
            }
        }
        return result.toIntArray()
    }
}
