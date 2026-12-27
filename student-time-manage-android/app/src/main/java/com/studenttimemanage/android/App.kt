package com.studenttimemanage.android

import android.app.Application
import com.studenttimemanage.android.data.Session

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
    }
}
