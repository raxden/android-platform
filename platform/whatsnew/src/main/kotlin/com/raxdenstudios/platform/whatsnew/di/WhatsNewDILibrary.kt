package com.raxdenstudios.platform.whatsnew.di

import androidx.activity.ComponentActivity
import com.raxdenstudios.platform.core.di.DILibrary
import com.raxdenstudios.platform.core.di.DIModule
import com.raxdenstudios.platform.whatsnew.di.module.WhatsNewDataDIModule
import com.raxdenstudios.platform.whatsnew.di.module.WhatsNewDomainDIModule
import com.raxdenstudios.platform.whatsnew.di.module.WhatsNewUIDIModule
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalog
import com.raxdenstudios.platform.whatsnew.domain.model.WhatsNewCatalogRules

/**
 * DI entry point of what's new: a bottom sheet with the news of the installed version, shown once after an update.
 * The news come from the [catalog] of the app.
 *
 * ## Setup
 *
 * 1. Register the library. The app must also load `CoreDILibrary` and `UIDILibrary`, and bind its
 * `SharedPreferences`, where the last seen version is saved:
 *
 * ```kotlin
 * override fun provideLibs(): List<DILibrary> = listOf(
 *     CoreDILibrary(),
 *     UIDILibrary(),
 *     WhatsNewDILibrary(catalog = AppWhatsNewCatalog),
 * )
 * ```
 *
 * 2. Add the initializer to the androidx.startup provider of the app manifest:
 *
 * ```xml
 * <meta-data
 *     android:name="com.raxdenstudios.platform.whatsnew.initializer.WhatsNewInitializer"
 *     android:value="androidx.startup" />
 * ```
 *
 * ## Usage
 *
 * Call [com.raxdenstudios.platform.whatsnew.domain.LaunchWhatsNewUseCase] from the ViewModel of the first screen. The
 * sheet takes its colours from the `ThemeProvider` of Koin.
 *
 * @param catalog the news of each version. Each entry needs an `x.y.z` version, used only once, and from 1 to 4 items.
 * @param isEnabled the switch that turns the sheet off, for example a Remote Config value read by the app; on by
 * default. It is read only when there is news to show. When it answers `false` the news are marked as seen and not
 * shown later; when it throws, nothing is shown and it is tried again on the next start.
 * @param canShowOver whether the sheet may cover an activity; every activity by default. An app with an activity that
 * must never be covered, such as an alarm that rings, must return `false` for it: the sheet waits for another one. If
 * no activity is ever accepted, the sheet never appears and `LaunchWhatsNewUseCase` does not return.
 * @throws IllegalArgumentException if a catalog entry has a version that is not `x.y.z`, a version used twice, or not
 * from 1 to 4 items. The message names the entry.
 */
class WhatsNewDILibrary(
    private val catalog: WhatsNewCatalog,
    private val isEnabled: suspend () -> Boolean = { true },
    private val canShowOver: (ComponentActivity) -> Boolean = { true },
) : DILibrary {

    init {
        WhatsNewCatalogRules.validate(catalog)
    }

    override fun initialize() = Unit

    override fun getModules(): List<DIModule> = listOf(
        WhatsNewDataDIModule(),
        WhatsNewDomainDIModule(catalog, isEnabled),
        WhatsNewUIDIModule(canShowOver),
    )
}
