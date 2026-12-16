package com.example.bookstoremanager

import android.content.Context
import android.content.Intent
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Central error logger. Replaces scattered printStackTrace() calls and silent catches.
 * Writes to Logcat AND to a small rotating file (files/app_errors.log) so an error that
 * happens on a customer's phone can be retrieved afterwards (see shareRecentErrors).
 */
object AppLog {
    private const val MAX_BYTES = 150_000L
    @Volatile private var logFile: File? = null

    fun init(context: Context) {
        logFile = File(context.applicationContext.filesDir, "app_errors.log")
    }

    fun e(tag: String, message: String, t: Throwable? = null) {
        Log.e(tag, message, t)
        append("E", tag, message, t)
    }

    fun w(tag: String, message: String, t: Throwable? = null) {
        Log.w(tag, message, t)
        append("W", tag, message, t)
    }

    private fun append(level: String, tag: String, message: String, t: Throwable?) {
        val f = logFile ?: return
        try {
            synchronized(this) {
                if (f.exists() && f.length() > MAX_BYTES) {
                    f.renameTo(File(f.parentFile, "app_errors.1.log"))
                }
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val stack = if (t != null) "\n" + Log.getStackTraceString(t) else ""
                f.appendText("$time $level/$tag: $message$stack\n")
            }
        } catch (_: Exception) {
            // Logging must never crash the app.
        }
    }

    /** Last ~12 KB of the error log, or null when nothing was recorded. */
    fun recentErrors(): String? {
        val f = logFile ?: return null
        return try {
            if (!f.exists() || f.length() == 0L) null
            else f.readText().takeLast(12_000)
        } catch (_: Exception) {
            null
        }
    }

    /** Opens the system share sheet with the recent errors as plain text. Returns false if empty. */
    fun shareRecentErrors(context: Context): Boolean {
        val text = recentErrors() ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kasebo error log")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة سجل الأخطاء").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
