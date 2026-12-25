package com.example

import android.app.Application
import com.example.data.local.ChallengeDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.ChallengeRepository
import com.example.notifications.ReminderScheduler

class AppContainer(application: Application) {
    private val database: ChallengeDatabase by lazy {
        ChallengeDatabase.getInstance(application)
    }
    val repository: ChallengeRepository by lazy {
        ChallengeRepository(database.savingDao())
    }
    val settingsDataStore: SettingsDataStore by lazy {
        SettingsDataStore(application)
    }
}

class ChallengeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.createNotificationChannel(this)
    }
}
