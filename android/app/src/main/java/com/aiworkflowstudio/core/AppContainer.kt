package com.aiworkflowstudio.core

import android.content.Context
import androidx.room.Room
import com.aiworkflowstudio.core.data.StudioRepository
import com.aiworkflowstudio.core.local.AppPreferences
import com.aiworkflowstudio.core.local.StudioDatabase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val preferences: AppPreferences = AppPreferences(appContext)
    val database: StudioDatabase = Room.databaseBuilder(
        appContext,
        StudioDatabase::class.java,
        "ai_workflow_studio.db",
    ).fallbackToDestructiveMigration().build()

    val repository: StudioRepository = StudioRepository(
        prefs = preferences,
        workflowDao = database.workflowDao(),
    )
}
