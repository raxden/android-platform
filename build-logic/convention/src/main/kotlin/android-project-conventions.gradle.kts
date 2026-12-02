import extension.findLibraryOrThrow
import extension.getProperty
import extension.libs
import org.neotech.plugin.rootcoverage.rootCoverage
import task.DownloadGradleDependencies
import task.DownloadCheckStyles
import task.DownloadDependencies

plugins {
    id("nl.neotech.plugin.rootcoverage")
    id("dev.detekt")
}

// Detekt info ->
// ./gradlew detekt               - Runs a detekt analysis and complexity report on your source files
// ./gradlew detektGenerateConfig - Generates a default detekt configuration file into your project directory.
// ./gradlew detektBaseline       - Similar to detekt, but creates a code smell baseline. Further detekt runs will
//                                      only feature new smells not in this list.
// More info -> https://detekt.dev/docs/gettingstarted/gradle/
detekt {
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    // Builds the AST in parallel. Rules are always executed in parallel. Can lead to speedups in larger projects.
    parallel = true
    // Android: Don't create tasks for the specified build types (e.g. "release")
    ignoredBuildTypes = listOf("release")
    // Specify the base path for file paths in the formatted reports.
    basePath.set(rootProject.layout.projectDirectory)
}

rootCoverage {
    // The default build variant for every module
    buildVariant = getProperty("buildType", "debug")

    // Class & package exclude patterns (Ant-style, matched against compiled class file paths)
    excludes = listOf(
        // Android generated resources and build config
        "**/R.class",
        "**/R\$*.class",
        "**/BuildConfig.*",
        // Compose compiler lambdas and kotlinx.serialization generated serializers
        "**/*ComposableSingletons*",
        "**/*\$\$serializer*",
        // Compose @Preview code
        "**/preview/**",
        // Compose UI (composables, theme, motion, top-level view functions): covered by screenshot
        // tests, not unit tests
        "**/composable/**",
        "**/theme/**",
        "**/motion/**",
        "**/view/*Kt.class",
        "**/view/*Kt\$*.class",
        // Koin modules / DI wiring
        "**/di/**",
        // Room generated DAO and database implementations
        "**/*_Impl*.class",
        // Application and Activity entry points
        "**/App.class",
        "**/*Activity.*",
    )

    // Since 1.1 generateHtml is by default true
    generateCsv = false
    generateHtml = true
    generateXml = true

    // Since 1.2: Same as executeTests except that this only affects the instrumented Android tests
    executeAndroidTests = false

    // Since 1.2: Same as executeTests except that this only affects the unit tests
    executeUnitTests = false

    // Since 1.2: When true include results from instrumented Android tests into the coverage report
    includeAndroidTestResults = true

    // Since 1.2: When true include results from unit tests into the coverage report
    includeUnitTestResults = true

    // Since 1.4: Sets jacoco.includeNoLocationClasses, so you don't have to. Helpful when using Robolectric
    // which usually requires this attribute to be true
    includeNoLocationClasses = true
}

subprojects {
    apply(plugin = "dev.detekt")
    // https://docs.gradle.org/current/userguide/project_report_plugin.html#sec:project_reports_tasks
    apply(plugin = "project-report")

    // coverageReport reads the unit test execution data from build/ without depending on the
    // test tasks (executeUnitTests = false lets CI run it on downloaded test outputs). Declare the
    // ordering so `./gradlew testDebugUnitTest coverageReport` works in a single invocation.
    tasks.matching { it.name == "coverageReport" }.configureEach {
        mustRunAfter(tasks.withType<Test>())
    }
    rootProject.tasks.matching { it.name == "rootCodeCoverageReport" }.configureEach {
        mustRunAfter(tasks.withType<Test>())
    }

    afterEvaluate {
        dependencies {
            // This rule set provides wrappers for rules implemented by ktlint - https://ktlint.github.io/.
            // https://detekt.dev/docs/rules/formatting/
            "detektPlugins"(libs.findLibraryOrThrow("detekt-formatting").get())

            // Compose Rules for detekt - https://mrmans0n.github.io/compose-rules/detekt/
            "detektPlugins"(libs.findLibraryOrThrow("detekt-compose").get())
        }
    }
}

tasks {
    DownloadGradleDependencies.register(project)
    DownloadCheckStyles.register(project)
    DownloadDependencies.register(project)
}
