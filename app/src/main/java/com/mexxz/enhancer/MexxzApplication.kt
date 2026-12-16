package com.mexxz.enhancer

import android.app.Application
import android.os.Build
import com.mexxz.enhancer.app.DiagnosticsExporter
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MexxzApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        DiagnosticsExporter.log(
            "app",
            "MexxzApplication start v${BuildConfig.VERSION_NAME} (${Build.MANUFACTURER} ${Build.MODEL}, SDK ${Build.VERSION.SDK_INT})"
        )

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                DiagnosticsExporter.log(
                    "crash",
                    "Uncaught on ${thread.name}: ${throwable::class.java.simpleName}: ${throwable.message}"
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
