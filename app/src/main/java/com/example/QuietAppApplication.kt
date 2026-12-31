package com.example

import android.app.Application
import com.example.data.InstalledAppsRepository
import com.example.data.QuietDatabase
import com.example.data.QuietRepository
import com.example.data.SettingsStore

class AppContainer(context: Application) {
    private val database by lazy { QuietDatabase.getInstance(context) }
    val settingsStore by lazy { SettingsStore(context) }
    val installedAppsRepository by lazy { InstalledAppsRepository(context) }
    val repository by lazy {
        QuietRepository(
            appRuleDao = database.appRuleDao(),
            eventLogDao = database.dndEventLogDao(),
            settingsStore = settingsStore,
            installedAppsRepository = installedAppsRepository
        )
    }
}

class QuietAppApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
