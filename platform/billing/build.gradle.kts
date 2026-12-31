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
        namespace = "com.raxdenstudios.platform.billing"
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
            // api: the use cases and PremiumStoreGateway return a Flow.
            api(libs.coroutines.core)
            // api: playStoreQualifier is a Qualifier of Koin.
            api(libs.koin.core)
            implementation(libs.commons.coroutines)
            implementation(libs.commons.preferences)
        }
        androidMain.dependencies {
            // api: BillingActivityBinder.attach takes a ComponentActivity.
            api(libs.androidx.activity.ktx)
            implementation(libs.billing.ktx)
            implementation(libs.commons.android)
            implementation(libs.koin.android)
            implementation(libs.timber)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.commons.coroutines.test)
            implementation(libs.mockk.android)
            implementation(libs.robolectric)
            implementation(libs.truth)
            implementation(libs.turbine)
        }
    }
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Billing"
    description = "Android Platform Billing"
    url = "https://github.com/raxden/android-platform-billing"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-billing")
}
