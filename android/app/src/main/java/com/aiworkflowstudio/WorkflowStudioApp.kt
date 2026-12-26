package com.aiworkflowstudio

import android.app.Application
import com.aiworkflowstudio.core.AppContainer
import com.aiworkflowstudio.core.sync.SyncWorker

class WorkflowStudioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SyncWorker.schedulePeriodicSync(this)
    }
}
