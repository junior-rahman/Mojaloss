package com.mojaloss.app

import android.os.StrictMode

/** Debug-only: logs main-thread network and disk access (see the 0.1.16 NetworkOnMainThreadException report). */
internal object DebugStrictMode {
    fun install() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectNetwork().detectDiskReads().detectDiskWrites().detectCustomSlowCalls()
                .penaltyLog().build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks()
                .penaltyLog().build()
        )
    }
}
