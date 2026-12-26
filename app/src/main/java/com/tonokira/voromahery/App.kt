package com.tonokira.voromahery

import android.app.Application
import com.tonokira.voromahery.data.AppDatabase
import com.tonokira.voromahery.data.Prefs
import com.tonokira.voromahery.data.SongRepository
import com.tonokira.voromahery.sync.SyncManager
import com.tonokira.voromahery.sync.SyncWorker

class App : Application() {

    lateinit var prefs: Prefs
        private set

    lateinit var database: AppDatabase
        private set

    lateinit var repository: SongRepository
        private set

    lateinit var syncManager: SyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        database = AppDatabase.getInstance(this)
        repository = SongRepository(this, database.songDao(), prefs)
        syncManager = SyncManager(this, database.songDao(), prefs)

        SyncWorker.schedulePeriodic(
            context = this,
            wifiOnly = prefs.wifiOnlySync
        )
    }
}
