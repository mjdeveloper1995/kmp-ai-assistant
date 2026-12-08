package dev.mayurjain.saathi.android

import android.app.Application
import dev.mayurjain.saathi.di.androidModule
import dev.mayurjain.saathi.di.initSaathi

class SaathiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initSaathi(androidModule(this))
    }
}
