package com.example

import android.app.Application
import com.example.cloud.CloudSyncRepository
import com.example.data.AlertRepository
import com.example.data.db.PingHoldDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.notifications.ReminderNotifier
import com.example.updater.AppUpdater
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: PingHoldDatabase = PingHoldDatabase.getInstance(application)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(application)
    val alertRepository: AlertRepository = AlertRepository(
        context = application,
        dao = database.alertDao(),
        prefs = preferences,
    )
    val firebaseFirestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            application.applicationContext.getString(R.string.firestore_database_id),
        )
    }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        CloudSyncRepository(firestore = firebaseFirestore)
    }
}

class PingHoldApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderNotifier.ensureChannels(this)
        appScope.launch {
            container.database.ensureDefaultRulesSeeded()
            val apps = container.alertRepository.watchedApps.first()
            container.alertRepository.warmIgnoredPackagesCache(apps)
            container.alertRepository.rescheduleAllPendingReminders()
            AppUpdater.cleanupOldDownloads(this@PingHoldApplication)
        }
    }
}
