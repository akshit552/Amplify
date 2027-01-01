package com.amplify.shared

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Installs a resilient crash guard so unexpected errors are logged cleanly
 * and never leave the app in a silent crash loop.
 */
object CrashGuard {
    private const val TAG = "AmplifyCrashGuard"
    private var installed = false

    val coroutineHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Recovered coroutine exception", throwable)
    }

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val logFile = File(appContext.filesDir, "amplify_last_crash.log")
                logFile.writeText("[$ts] Thread: ${thread.name}\n$sw")
                Log.e(TAG, "Logged fatal error on ${thread.name}", throwable)
            }
            // Delegate cleanly only after saving diagnostic log
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrashLog(context: Context): String {
        return runCatching {
            val f = File(context.filesDir, "amplify_last_crash.log")
            if (f.exists()) f.readText().take(4000) else "No crashes recorded."
        }.getOrDefault("No crashes recorded.")
    }

    fun clearCrashLog(context: Context) {
        runCatching {
            File(context.filesDir, "amplify_last_crash.log").delete()
        }
    }
}
