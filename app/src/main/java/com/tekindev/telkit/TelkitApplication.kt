package com.tekindev.telkit

import android.app.Application
import android.os.Build
import com.tekindev.telkit.data.logging.AppErrorLogger
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class TelkitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppErrorLogger.init(applicationContext)
        AppErrorLogger.installCrashHandler()
        AppErrorLogger.info(
            tag = "APP",
            message = "Başlatıldı: v${BuildConfig.VERSION_NAME} (kod ${BuildConfig.VERSION_CODE}), SDK ${Build.VERSION.SDK_INT}",
        )
        PDFBoxResourceLoader.init(applicationContext)
    }
}
