package com.example.di

import android.content.Context
import com.example.data.local.StillnessDatabase
import com.example.data.repository.StillnessRepository
import com.example.system.NotificationHelper
import com.example.system.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: StillnessDatabase = StillnessDatabase.getInstance(context)
    val usageStatsHelper: UsageStatsHelper = UsageStatsHelper(context)
    val notificationHelper: NotificationHelper = NotificationHelper(context)
    val repository: StillnessRepository = StillnessRepository(
        dao = database.stillnessDao(),
        usageStatsHelper = usageStatsHelper
    )

    init {
        notificationHelper.createChannels()
        StillnessDatabase.seedDefaultsIfNeeded(database, applicationScope)
    }
}
