package com.ganaderiafacil.app.di

import android.content.Context
import com.ganaderiafacil.app.data.local.GanaderiaDatabase
import com.ganaderiafacil.app.data.local.prefs.AppPreferences
import com.ganaderiafacil.app.data.remote.AppsScriptClient
import com.ganaderiafacil.app.data.repository.GanaderiaRepository
import com.ganaderiafacil.app.data.sync.RoomSyncQueueStore
import com.ganaderiafacil.app.data.sync.SyncEngine
import com.ganaderiafacil.app.data.sync.SyncScheduler

class AppContainer(context: Context) {
    val database: GanaderiaDatabase = GanaderiaDatabase.create(context)
    val preferences: AppPreferences = AppPreferences(context)
    val appsScriptClient: AppsScriptClient = AppsScriptClient()
    val syncScheduler: SyncScheduler = SyncScheduler(context)

    private val syncQueueStore: RoomSyncQueueStore = RoomSyncQueueStore(database, preferences)
    val syncEngine: SyncEngine = SyncEngine(syncQueueStore, appsScriptClient)

    val repository: GanaderiaRepository = GanaderiaRepository(
        db = database,
        prefs = preferences,
        syncEngine = syncEngine,
        syncScheduler = syncScheduler
    )
}
