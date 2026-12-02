package extension

import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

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
