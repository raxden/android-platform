import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import org.jetbrains.kotlin.gradle.plugin.KotlinDependencyHandler

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.kmp.library.conventions)
    alias(libs.plugins.android.publish.library)
}

kotlin {

    android {
        namespace = "com.raxdenstudios.platform.core"
    }

    sourceSets {
        commonMain.dependencies {
            api(project.dependencies.platform(libs.commons.bom))
            implementation(libs.commons.core)
            implementation(libs.commons.coroutines)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            api(libs.commons.android)
            // api: the public DIInitializer implements Initializer, so apps that reference it need it too.
            api(libs.androidx.startup)

            implementation(libs.play.services.location)
            implementation(libs.play.review.ktx)
            implementation(libs.coroutines.play.services)

            implementationBundle(libs.bundles.android.material)
            implementationBundle(libs.bundles.android.compose)
            implementationBundle(libs.bundles.room)
            implementationBundle(libs.bundles.koin)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.commons.coroutines.test)
            implementation(libs.truth)
            implementation(libs.mockk.android)
        }
    }
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Core"
    description = "Android Platform Core"
    url = "https://github.com/raxden/android-platform-core"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-core")
}

// Same as `extension.implementationBundle`, which only works in the `dependencies` block of an Android module.
// Compilers are skipped: this module runs no annotation processor.
fun KotlinDependencyHandler.implementationBundle(
    bundle: Provider<ExternalModuleDependencyBundle>,
) {
    bundle.get()
        .filterNot { dependency -> dependency.name.contains("compiler") }
        .forEach { dependency ->
            val isBom = dependency.name.contains("bom")
            implementation(if (isBom) project.dependencies.platform(dependency) else dependency)
        }
}
