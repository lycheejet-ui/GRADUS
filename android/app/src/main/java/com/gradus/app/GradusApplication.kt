package com.gradus.app

import android.app.Application
import com.gradus.app.data.GradusDatabase
import com.gradus.app.data.WorkoutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GradusApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { GradusDatabase.get(this) }
    val repository by lazy { WorkoutRepository(database) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch { repository.initialize() }
    }
}
