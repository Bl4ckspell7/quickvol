package com.bradaz90.quickvol

import android.app.Application

class QuickVolApp : Application() {

    override fun onCreate() {
        super.onCreate()
        DebugLog.init(this)
        DebugLog.i("App process started")

        // Record crashes in the debug log before Android kills the process.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            DebugLog.e("CRASH on thread ${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }
    }
}
