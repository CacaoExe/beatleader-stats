package io.github.nahaichukplaton.blstats.background

import android.util.Log
import javax.inject.Inject

/** Куда `BackgroundCheck` пишет сбои, которые не должны его ронять; в тестах подменяется записывающей реализацией. */
interface BackgroundLog {
    fun warn(message: String, error: Throwable)
}

/** [BackgroundLog] в logcat. */
internal class AndroidBackgroundLog @Inject constructor() : BackgroundLog {
    override fun warn(message: String, error: Throwable) {
        Log.w(TAG, message, error)
    }

    private companion object {
        const val TAG = "BackgroundCheck"
    }
}
