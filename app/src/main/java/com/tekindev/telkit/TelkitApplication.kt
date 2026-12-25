package com.tekindev.telkit

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class TelkitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
