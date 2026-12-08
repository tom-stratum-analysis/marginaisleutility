package com.example.flipsignal

import android.app.Application
import android.content.Intent
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean

/** Keeps a local, readable exception report instead of showing only the system crash dialog. */
class FlipSignalApplication : Application() {
    private val handlingCrash = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (handlingCrash.getAndSet(true)) {
                previous?.uncaughtException(thread, error)
                return@setDefaultUncaughtExceptionHandler
            }
            val report = buildString {
                append("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n")
                append("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n")
                append("Device: ${Build.MANUFACTURER} ${Build.MODEL}\n")
                append("Thread: ${thread.name}\n")
                append("Exception: ${error.javaClass.name}\n")
                append("Message: ${error.message ?: "None"}\n\n")
                val trace = StringWriter()
                error.printStackTrace(PrintWriter(trace))
                append(trace.toString())
            }
            try {
                getSharedPreferences("startup_diagnostics", MODE_PRIVATE)
                    .edit().putString("last_crash", report).commit()
                startActivity(
                    Intent(this@FlipSignalApplication, CrashActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        putExtra(CrashActivity.EXTRA_REPORT, report)
                    }
                )
            } catch (_: Exception) {
                previous?.uncaughtException(thread, error)
                return@setDefaultUncaughtExceptionHandler
            }
            // Let Android close the failed process while CrashActivity opens in :crash.
            previous?.uncaughtException(thread, error)
        }
    }
}
