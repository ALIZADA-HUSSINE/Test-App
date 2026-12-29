package com.example.core

import android.util.Log

/**
 * Lightweight structured logger that records pipeline diagnostics offline
 * without leaking external telemetry.
 */
object ExamForgeLogger {
    private const val TAG = "ExamForge"
    private val ringBuffer = ArrayDeque<String>(64)

    @Synchronized
    fun log(module: String, message: String) {
        val entry = "[$module] $message"
        if (ringBuffer.size >= 64) ringBuffer.removeFirst()
        ringBuffer.addLast(entry)
        runCatching { Log.d(TAG, entry) }
    }

    @Synchronized
    fun error(module: String, message: String, throwable: Throwable? = null) {
        val entry = "[$module][ERR] $message ${throwable?.message ?: ""}".trim()
        if (ringBuffer.size >= 64) ringBuffer.removeFirst()
        ringBuffer.addLast(entry)
        runCatching { Log.e(TAG, entry, throwable) }
    }

    @Synchronized
    fun recentLogs(): List<String> = ringBuffer.toList().reversed()
}
