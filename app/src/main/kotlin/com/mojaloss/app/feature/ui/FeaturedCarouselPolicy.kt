package com.mojaloss.app.feature.ui

import kotlin.math.max
import kotlin.math.min

/** Leave the next portrait visible, but do not grow posters into a tablet-width billboard. */
internal fun featuredCardWidth(availableWidth: Float): Float =
    min(availableWidth.coerceAtLeast(1f), (availableWidth * .64f).coerceIn(196f, 320f))

/** Every card uses the largest measured caption, including enlarged system fonts. */
internal fun featuredCardHeight(width: Float, minimumCaptionHeight: Float): Float =
    max(width * 1.5f, minimumCaptionHeight + 112f)

internal fun featuredRetainedPage(ids: List<String>, selectedId: String?, previousPage: Int): Int =
    ids.indexOf(selectedId).takeIf { it >= 0 } ?: previousPage.coerceIn(0, (ids.size - 1).coerceAtLeast(0))

internal data class FeaturedColorPosition(val from: Int, val to: Int, val fraction: Float)

/** Pager offsets change sign at the halfway point; this remains continuous in both directions. */
internal fun featuredColorPosition(page: Int, offset: Float, count: Int): FeaturedColorPosition {
    if (count <= 1) return FeaturedColorPosition(0, 0, 0f)
    val position = (page + if (offset.isFinite()) offset else 0f).coerceIn(0f, (count - 1).toFloat())
    val from = position.toInt()
    return FeaturedColorPosition(from, min(from + 1, count - 1), position - from)
}

/**
 * A 48px sample is enough for an ambient color. Quantized populations avoid averaging
 * unrelated colors into brown. Transparent pixels and near-black/white letterboxing
 * cannot swamp a colored poster; grayscale art still gets its own neutral color.
 */
internal fun featuredDominantColor(pixels: IntArray): Int? {
    val counts = IntArray(512)
    val reds = IntArray(512)
    val greens = IntArray(512)
    val blues = IntArray(512)
    var fallbackCount = 0
    var fallbackR = 0L
    var fallbackG = 0L
    var fallbackB = 0L
    for (pixel in pixels) {
        if (pixel ushr 24 < 192) continue
        val r = pixel shr 16 and 255
        val g = pixel shr 8 and 255
        val b = pixel and 255
        fallbackCount++; fallbackR += r; fallbackG += g; fallbackB += b
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        if (high < 35 || low > 235) continue
        val bin = (r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)
        // Favor a substantial color region over neutral text, without picking a tiny accent.
        val weight = if (high - low >= 36) 2 else 1
        counts[bin] += weight
        reds[bin] += r * weight; greens[bin] += g * weight; blues[bin] += b * weight
    }
    val winner = counts.indices.maxByOrNull { counts[it] } ?: return null
    val count = counts[winner]
    return when {
        count > 0 -> (0xff shl 24) or (reds[winner] / count shl 16) or (greens[winner] / count shl 8) or (blues[winner] / count)
        fallbackCount > 0 -> (0xff shl 24) or (fallbackR / fallbackCount).toInt().shl(16) or
            (fallbackG / fallbackCount).toInt().shl(8) or (fallbackB / fallbackCount).toInt()
        else -> null
    }
}
