package com.xawile.goatnuuge

import android.app.Application
import com.xawile.goatnuuge.engine.Alerts
import com.xawile.goatnuuge.engine.BuyLoop

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Alerts.createChannels(this)
        BuyLoop.init(this)
    }
}
