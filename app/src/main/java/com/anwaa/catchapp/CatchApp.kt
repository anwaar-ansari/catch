package com.anwaa.catchapp

import android.app.Application
import com.anwaa.catchapp.ai.AiClient
import com.anwaa.catchapp.ai.AiSettingsStore
import com.anwaa.catchapp.data.CatchDatabase
import com.anwaa.catchapp.data.CatchPrefs
import com.anwaa.catchapp.data.CatchRepository
import com.anwaa.catchapp.reminders.Notifications

class CatchApp : Application() {
    lateinit var database: CatchDatabase
        private set
    lateinit var prefs: CatchPrefs
        private set
    lateinit var aiSettings: AiSettingsStore
        private set
    lateinit var aiClient: AiClient
        private set
    lateinit var repository: CatchRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = CatchDatabase.open(this)
        prefs = CatchPrefs(this)
        aiSettings = AiSettingsStore(this)
        aiClient = AiClient()
        repository = CatchRepository(this, database, prefs, aiSettings, aiClient)
        Notifications.createChannels(this)
    }

    companion object {
        lateinit var instance: CatchApp
            private set
    }
}
