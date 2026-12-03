package com.cse489.landmarks

import android.content.Context
import com.cse489.landmarks.data.LandmarkRepository
import com.cse489.landmarks.data.local.AppDatabase
import com.cse489.landmarks.data.remote.ApiClient
import com.cse489.landmarks.util.NetworkMonitor
import com.cse489.landmarks.work.SyncScheduler

/**
 * Manual dependency injection: creates each shared object once.
 * init() is called from App.onCreate(), which runs before any Activity or Worker.
 */
object ServiceLocator {
    lateinit var repository: LandmarkRepository
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set

    // Used directly by VisitSyncWorker.
    lateinit var api: ApiClient
        private set
    lateinit var database: AppDatabase
        private set

    fun init(context: Context) {
        if (::repository.isInitialized) return
        val app = context.applicationContext
        val db = AppDatabase.create(app)
        database = db
        api = ApiClient()
        repository = LandmarkRepository(
            api = api,
            landmarkDao = db.landmarkDao(),
            visitDao = db.visitDao(),
            scheduler = SyncScheduler(app),
        )
        networkMonitor = NetworkMonitor(app)
    }
}
