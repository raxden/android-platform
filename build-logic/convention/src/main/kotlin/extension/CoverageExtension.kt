package extension

import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import com.android.build.api.variant.ScopedArtifacts
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.neotech.plugin.rootcoverage.CustomJacocoReportTask
import java.io.File

/**
 * Whether JaCoCo coverage is collected for the debug build type, read from the `coverage` Gradle
 * property (`-Pcoverage=false`). Defaults to `true`, which `coverageReport` needs. CI jobs that
 * only run tests (PR checks, cache warm-up) pass `false` to skip the instrumentation.
 */
val Project.isCoverageEnabled: Boolean
    get() = getProperty("coverage", "true").toBoolean()

/**
 * Turns off the JaCoCo agent on this project's test tasks. The rootCoverage plugin applies the
 * `jacoco` plugin to every Android module, so tests would still write a `build/jacoco/` exec file
 * even with `enableUnitTestCoverage = false`.
 */
fun Project.disableJacocoTestAgent() {
    pluginManager.withPlugin("jacoco") {
        tasks.withType(Test::class.java).configureEach {
            extensions.configure(JacocoTaskExtension::class.java) { isEnabled = false }
        }
    }
}

/**
 * Adds the Android host tests of a Kotlin Multiplatform module to its `coverageReport` and to the
 * root `rootCoverageReport`.
 *
 * The rootCoverage plugin creates both tasks but only fills them for `com.android.application` and
 * `com.android.library` modules, so a KMP module would be skipped without an error. This does the
 * same wiring for the single variant of a KMP module: Android and common classes, their sources and
 * the execution data of the host tests. The exclude patterns of `rootCoverage` apply as usual.
 */
fun Project.includeHostTestsInCoverageReport() {
    val module = this
    rootProject.pluginManager.withPlugin("nl.neotech.plugin.rootcoverage") {
        // Without it the report task has no JaCoCo classpath; Android modules get it from rootCoverage.
        module.pluginManager.apply("jacoco")

        val reportTasks = listOf(
            module.tasks.named(MODULE_COVERAGE_TASK, CustomJacocoReportTask::class.java),
            rootProject.tasks.named(ROOT_COVERAGE_TASK, CustomJacocoReportTask::class.java),
        )
        val sources = module.provider { module.androidMainSourceDirs() }
        val executionData = module.fileTree(module.layout.buildDirectory) { include(HOST_TEST_EXECUTION_DATA) }

        reportTasks.forEach { reportTask ->
            reportTask.configure {
                sourceDirectories.from(sources)
                this.executionData.from(executionData)
            }
        }
        module.extensions.configure(KotlinMultiplatformAndroidComponentsExtension::class.java) {
            onVariants { variant ->
                reportTasks.forEach { reportTask ->
                    variant.artifacts.forScope(ScopedArtifacts.Scope.PROJECT).use(reportTask).toGet(
                        ScopedArtifact.CLASSES,
                        CustomJacocoReportTask::allJars,
                        CustomJacocoReportTask::allDirectories,
                    )
                }
            }
        }
    }
}

/** Source folders compiled into the Android artifact: `androidMain` and the source sets it depends on. */
private fun Project.androidMainSourceDirs(): Set<File> =
    extensions.getByType(KotlinMultiplatformExtension::class.java)
        .targets.getByName("android")
        .compilations.getByName("main")
        .allKotlinSourceSets
        .flatMapTo(mutableSetOf()) { sourceSet -> sourceSet.kotlin.srcDirs }

private const val MODULE_COVERAGE_TASK = "coverageReport"
private const val ROOT_COVERAGE_TASK = "rootCoverageReport"
private const val HOST_TEST_EXECUTION_DATA = "outputs/unit_test_code_coverage/*/*.exec"
