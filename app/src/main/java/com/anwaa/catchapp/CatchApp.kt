package com.anwaa.catchapp

import android.app.Application
import com.anwaa.catchapp.ai.AiClient
import com.anwaa.catchapp.ai.AiSettingsStore
import com.anwaa.catchapp.data.CatchDatabase
import com.anwaa.catchapp.data.CatchPrefs
import com.anwaa.catchapp.data.CatchRepository
import com.anwaa.catchapp.reminders.Notifications
import com.anwaa.catchapp.widget.TodayWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class CatchApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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
        appScope.launch {
            repository.allTasks
                .distinctUntilChanged()
                .collect { TodayWidgetUpdater.updateAll(applicationContext) }
        }
        appScope.launch {
            runCatching {
                val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                java.io.File(cacheDir, "voice_drafts").listFiles()
                    ?.filter { it.lastModified() < cutoff }
                    ?.forEach { it.delete() }
            }
        }
    }

    companion object {
        lateinit var instance: CatchApp
            private set
    }
}
