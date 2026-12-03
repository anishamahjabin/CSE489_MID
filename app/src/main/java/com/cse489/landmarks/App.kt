package com.cse489.landmarks

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {

    /** Scope for app-wide work that should not be tied to a screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        // If visits were still QUEUED/PENDING when the app was killed, make sure the worker runs.
        appScope.launch { ServiceLocator.repository.resumePendingWork() }
    }
}
