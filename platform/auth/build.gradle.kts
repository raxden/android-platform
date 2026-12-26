import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import extension.implementationBundle

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.android.library.conventions)
    alias(libs.plugins.android.publish.library)
}

android {
    namespace = "com.raxdenstudios.platform.auth"
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Auth"
    description = "Android Platform Auth"
    url = "https://github.com/raxden/android-platform-auth"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-auth")
}

dependencies {
    implementation(projects.platform.core)

    implementation(platform(libs.commons.bom))
    implementation(libs.commons.android)
    implementation(libs.commons.core)
    implementation(libs.commons.coroutines)

    // AuthActivityInitializer attaches the resumed ComponentActivity; no public API exposes it.
    implementation(libs.androidx.activity.ktx)
    // api: the public AuthActivityInitializer implements Initializer, so apps that reference it need it too.
    api(libs.androidx.startup)
    implementation(libs.androidx.credentials)
    // Runs the Credential Manager requests on Android 13 and lower, through Google Play services.
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // GoogleApiAvailability, to check Google Play services before showing the picker.
    implementation(libs.play.services.base)
    implementation(libs.coroutines.play.services)
    implementation(libs.timber)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)

    implementationBundle(libs.bundles.koin)

    testImplementation(libs.commons.coroutines.test)
    testImplementation(libs.mockk.android)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
}

// Throwaway change to exercise the R2 dry run (do not merge)
