import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import extension.implementationBundle

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.android.library.conventions)
    alias(libs.plugins.android.publish.library)
}

android {
    namespace = "com.raxdenstudios.platform.games"
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Games"
    description = "Android Platform Games"
    url = "https://github.com/raxden/android-platform-games"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-games")
}

dependencies {
    implementation(projects.platform.core)

    implementation(platform(libs.commons.bom))
    implementation(libs.commons.android)
    implementation(libs.commons.core)
    implementation(libs.commons.coroutines)

    // api: GamesActivityBinder.attach takes a ComponentActivity.
    api(libs.androidx.activity.ktx)
    implementation(libs.coroutines.play.services)
    implementation(libs.play.services.games.v2)
    implementation(libs.timber)

    implementationBundle(libs.bundles.koin)

    testImplementation(libs.commons.coroutines.test)
    testImplementation(libs.mockk.android)
    testImplementation(libs.turbine)
}

// Throwaway change to exercise the R2 dry run (do not merge)
