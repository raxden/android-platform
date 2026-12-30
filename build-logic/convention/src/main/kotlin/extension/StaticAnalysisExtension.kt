package extension

import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Makes the plain `detekt` and `detektBaseline` tasks check every source set of a Kotlin
 * Multiplatform module, main and test, including the ones the module adds later.
 *
 * By default these tasks only look at `src/main` and `src/test`, which do not exist in a KMP module,
 * so they pass without checking anything. Generated sources under `build/` are left out.
 */
fun Project.checkMultiplatformSourceSets() {
    pluginManager.withPlugin("dev.detekt") {
        val kotlin = extensions.getByType(KotlinMultiplatformExtension::class.java)
        val buildDirectory = layout.buildDirectory
        extensions.configure(DetektExtension::class.java) {
            // Read lazily: the module declares its targets and source sets after this block runs.
            source.setFrom(
                provider {
                    val generatedDir = buildDirectory.get().asFile
                    kotlin.sourceSets
                        .flatMap { sourceSet -> sourceSet.kotlin.srcDirs }
                        .filterNot { sourceDir -> sourceDir.startsWith(generatedDir) }
                }
            )
        }
    }
}
