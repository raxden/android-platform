import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import extension.debugImplementationBundle
import extension.implementationBundle
import extension.testImplementationBundle

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.android.compose.library.conventions)
    alias(libs.plugins.android.publish.library)
}

android {
    namespace = "com.raxdenstudios.platform.device"

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Device"
    description = "Android Platform Device"
    url = "https://github.com/raxden/android-platform-device"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-device")
}

dependencies {
    implementation(projects.platform.core)
    implementation(projects.platform.ui)

    implementation(platform(libs.commons.bom))
    implementation(libs.commons.android)
    implementation(libs.commons.core)
    implementation(libs.commons.coroutines)
    // api: PermissionRationale takes its texts as StringResource.
    api(libs.commons.android.compose)
    api(libs.commons.permissions)
    // api: the public initializers implement Initializer, so apps that reference them need it too.
    api(libs.androidx.startup)

    implementation(libs.play.services.location)
    implementation(libs.play.review.ktx)
    implementation(libs.play.update)
    implementation(libs.coroutines.play.services)
    implementation(libs.timber)

    implementationBundle(libs.bundles.firebase)
    implementation(libs.firebase.config)
    implementationBundle(libs.bundles.koin)
    implementationBundle(libs.bundles.android.compose)

    debugImplementationBundle(libs.bundles.debug.android.compose)

    testImplementation(libs.commons.coroutines.test)
    testImplementation(libs.truth)
    testImplementation(libs.mockk.android)
    testImplementation(libs.robolectric)
    testImplementationBundle(libs.bundles.test.android.compose)
}
