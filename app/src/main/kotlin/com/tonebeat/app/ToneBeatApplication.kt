package com.tonebeat.app

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tonebeat.data.AppDataStores
import com.tonebeat.data.reminder.ToneBeatNotifications
import com.tonebeat.feature.training.ToneBeatViewModel
import com.tonebeat.feature.training.sensory.PlatformSensoryFeedback
import com.tonebeat.rhythm.time.MonotonicClock
import android.os.SystemClock

class ToneBeatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ToneBeatNotifications.ensureChannel(this)
        AppDataStores.get(this)
    }
}

class ToneBeatViewModelFactory(
    private val application: Application,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val stores = AppDataStores.get(application)
        val clock = MonotonicClock { SystemClock.elapsedRealtime() }
        val sensory = PlatformSensoryFeedback(application)
        return ToneBeatViewModel(
            settingsRepository = stores.settingsRepository,
            statsRepository = stores.statsRepository,
            reminderScheduler = stores.reminderScheduler,
            clock = clock,
            sensory = sensory,
        ) as T
    }
}
