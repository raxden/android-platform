import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.kmp.library.conventions)
    alias(libs.plugins.android.publish.library)
}

kotlin {

    android {
        namespace = "com.raxdenstudios.platform.cloudsync"

        optimization {
            consumerKeepRules.apply {
                publish = true
                file("consumer-rules.pro")
            }
        }
    }

    // The iOS artifacts of commons-core and platform-core have the same internal name (com.raxdenstudios:core), and the
    // compiler rejects that by default. Remove this when platform-core is published with a name of its own.
    targets.withType<KotlinNativeTarget>().configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xklib-duplicated-unique-name-strategy=allow-all-with-warning")
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project.dependencies.platform(libs.commons.bom))
            // api: the use cases extend the ones of platform-core and return its Failure in an Answer.
            api(projects.platform.core)
            api(libs.commons.core)
            // api: the use cases that observe return a Flow.
            api(libs.coroutines.core)
            implementation(libs.commons.coroutines)
            implementation(libs.commons.preferences)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            // The use cases return its AuthFailures as a plain Failure. The app adds it to load AuthDILibrary.
            implementation(projects.platform.auth)
            // Only to recognise the Credential Manager errors that platform-auth returns as Failure.Unknown.
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.work.ktx)
            implementation(libs.commons.network)
            implementation(libs.gson)
            implementation(libs.koin.android)
            implementation(libs.koin.workmanager)
            implementation(libs.network.response.adapter)
            implementation(libs.okhttp3)
            implementation(libs.okhttp3.logging.interceptor)
            implementation(libs.retrofit.core)
            implementation(libs.retrofit.gson)
            implementation(libs.timber)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.androidx.work.test)
            implementation(libs.commons.coroutines.test)
            implementation(libs.mockk.android)
            implementation(libs.okhttp3.mockwebserver)
            implementation(libs.robolectric)
            implementation(libs.turbine)
        }
    }
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Cloud Sync"
    description = "Android Platform Cloud Sync"
    url = "https://github.com/raxden/android-platform-cloudsync"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-cloudsync")
}
