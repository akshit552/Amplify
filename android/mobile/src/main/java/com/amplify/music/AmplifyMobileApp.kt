package com.amplify.music

import android.app.Application
import com.amplify.shared.CrashGuard

class AmplifyMobileApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
    }
}
