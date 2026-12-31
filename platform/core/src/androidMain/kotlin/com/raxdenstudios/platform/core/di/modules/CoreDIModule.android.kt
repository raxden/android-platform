package com.raxdenstudios.platform.core.di.modules

import androidx.work.WorkManager
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module

internal actual fun Module.platformDefinitions() {
    single { WorkManager.getInstance(androidContext()) }
}
