package com.mojaloss.app

import android.content.Context
import android.content.pm.PackageManager

/** Picture-in-picture only for a video the user is actively watching. */
internal object PictureInPicturePolicy {
    fun eligible(videoVisible: Boolean, playing: Boolean): Boolean = videoVisible && playing
    fun shouldEnterOnLeave(sdk: Int, eligible: Boolean, supported: Boolean): Boolean = supported && eligible && sdk < 31
    fun supported(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
}
