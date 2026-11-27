package com.besha.recallai.core.data.log

import android.util.Log
import com.besha.recallai.core.data.BuildConfig

/**
 * Debug-only Logcat logging for the data layer (filter Logcat by "Recall").
 * Silent in release builds. In JVM unit tests `android.util.Log` isn't available, so calls are no-ops there.
 * Tags stay ≤ 23 characters: older Android versions (minSdk 24) reject longer ones.
 */
internal object DataLog {
    const val NET = "RecallNet"
    const val UPLOAD = "RecallUpload"
    const val PROCESS = "RecallProcess"
    const val SYNC = "RecallSync"
    const val RETRY = "RecallRetry"

    fun d(tag: String, message: String) = write { Log.d(tag, message) }

    fun w(tag: String, message: String, throwable: Throwable? = null) = write { Log.w(tag, message, throwable) }

    fun e(tag: String, message: String, throwable: Throwable? = null) = write { Log.e(tag, message, throwable) }

    private inline fun write(block: () -> Unit) {
        if (!BuildConfig.DEBUG) return
        try {
            block()
        } catch (e: RuntimeException) {
            // "Method ... not mocked": JVM unit tests run without the Android framework.
        }
    }
}
