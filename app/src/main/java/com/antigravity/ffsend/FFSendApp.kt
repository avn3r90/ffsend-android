package com.antigravity.ffsend

import android.app.Application
import com.antigravity.ffsend.data.local.AppDatabase
import com.antigravity.ffsend.data.local.PublicInstancesSeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FFSendApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            database.instanceDao().insertAllIgnore(PublicInstancesSeed.instances)
        }
    }
}
