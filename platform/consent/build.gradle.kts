import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import extension.debugImplementationBundle
import extension.implementationBundle

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.android.compose.library.conventions)
    alias(libs.plugins.android.screenshot.test.conventions)
    alias(libs.plugins.android.publish.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.raxdenstudios.platform.consent"
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Consent"
    description = "Android Platform Consent"
    url = "https://github.com/raxden/android-platform-consent"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-consent")
}

dependencies {
    implementation(projects.platform.core)
    // api: ConsentSettingsSection takes a ScreenState, and ConsentRemoteParams gives RemoteParam values.
    api(projects.platform.ui)
    api(projects.platform.featureflag)

    implementation(platform(libs.commons.bom))
    implementation(libs.commons.android)
    implementation(libs.commons.android.compose)
    implementation(libs.commons.core)
    implementation(libs.commons.coroutines)
    implementation(libs.commons.preferences)
    // api: the public ConsentInitializer implements Initializer, so apps that reference it need it too.
    api(libs.androidx.startup)
    implementation(libs.timber)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    implementationBundle(libs.bundles.koin)
    implementationBundle(libs.bundles.android.compose)

    debugImplementationBundle(libs.bundles.debug.android.compose)

    testImplementation(libs.commons.coroutines.test)
    testImplementation(libs.mockk.android)
    testImplementation(libs.turbine)
}
