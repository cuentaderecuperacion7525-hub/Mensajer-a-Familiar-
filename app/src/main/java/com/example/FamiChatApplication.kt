package com.example

import android.app.Application
import com.example.util.FamiChatNotificationHelper

class FamiChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FamiChatNotificationHelper.ensureChannels(this)
    }
}
