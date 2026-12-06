package com.duo.app

import android.app.Application
import android.content.Context

class DuoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        @Volatile private var instance: DuoApplication? = null
        val appContext: Context
            get() = checkNotNull(instance) { "DuoApplication is not initialized" }.applicationContext
    }
}
