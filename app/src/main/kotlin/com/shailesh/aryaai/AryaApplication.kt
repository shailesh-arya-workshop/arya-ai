package com.shailesh.aryaai

import android.app.Application
import com.shailesh.aryaai.scheduler.AryaForegroundService
import com.shailesh.aryaai.ui.AryaAgentCoordinator

class AryaApplication : Application() {
    lateinit var coordinator: AryaAgentCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        AryaForegroundService.createChannels(this)
        coordinator = AryaAgentCoordinator(this)
    }

    override fun onTerminate() {
        coordinator.ttsEngine.shutdown()
        coordinator.speechRecognizer.stopListening()
        super.onTerminate()
    }
}
