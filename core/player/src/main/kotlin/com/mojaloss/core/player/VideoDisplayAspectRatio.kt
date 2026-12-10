package com.mojaloss.core.player

internal const val DEFAULT_VIDEO_ASPECT_RATIO = 16f / 9f

/** Display pixels include anamorphic pixel shape; unknown/corrupt sizes use a stable placeholder. */
internal fun videoDisplayAspectRatio(width: Int, height: Int, pixelRatio: Float): Float {
    if (width <= 0 || height <= 0 || !pixelRatio.isFinite() || pixelRatio <= 0f)
        return DEFAULT_VIDEO_ASPECT_RATIO
    val ratio = width.toDouble() * pixelRatio / height
    return if (ratio.isFinite() && ratio in .25..4.0) ratio.toFloat() else DEFAULT_VIDEO_ASPECT_RATIO
}
