package com.besha.recallai

import android.app.Application
import com.besha.recallai.core.di.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class RecallApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@RecallApplication)
            modules(appModules)
        }
    }
}
