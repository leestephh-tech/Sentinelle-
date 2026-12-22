package com.example

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import com.example.data.db.SentinelleDatabase
import com.example.data.preferences.SecureCredentialStore
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.AlertRepository
import com.example.security.NotificationHelper
import com.example.security.UnlockStateReceiver

class SentinelleApp : Application() {

    lateinit var database: SentinelleDatabase
        private set
    lateinit var alertRepository: AlertRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var credentialStore: SecureCredentialStore
        private set
    lateinit var notificationHelper: NotificationHelper
        private set

    private val unlockReceiver = UnlockStateReceiver()

    override fun onCreate() {
        super.onCreate()
        database = SentinelleDatabase.getInstance(this)
        alertRepository = AlertRepository(this, database.alertDao())
        settingsRepository = SettingsRepository(this)
        credentialStore = SecureCredentialStore(this)
        notificationHelper = NotificationHelper(this)
        notificationHelper.ensureChannels()

        runCatching {
            registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
        }
    }
}
