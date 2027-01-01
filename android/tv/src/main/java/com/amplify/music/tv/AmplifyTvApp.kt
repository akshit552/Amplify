package com.amplify.music.tv

import android.app.Application
import com.amplify.shared.CrashGuard

class AmplifyTvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
    }
}
