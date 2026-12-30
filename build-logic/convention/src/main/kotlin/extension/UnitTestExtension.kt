package extension

import org.gradle.api.Project
import org.gradle.api.file.FileCollection
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.testing.Test
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.process.CommandLineArgumentProvider
import java.util.concurrent.Callable

/**
 * Starts every unit-test JVM with the Byte Buddy agent that MockK needs, found on the test classpath.
 *
 * Without it MockK attaches the agent after the JVM has started, through the attach API, which
 * signals the JVM with `SIGQUIT`. On macOS, once a Robolectric test has run a large multi-row SQLite
 * insert (seen in RadioSquare's `RadioStationBulkWriterRoomTest`) the test JVM no longer answers that signal, the attach
 * times out and every later MockK test fails with `Could not self-attach to current VM`. Loading
 * the agent at startup needs no attach, so test order cannot break it. Test tasks whose classpath
 * has no `byte-buddy-agent` jar are left untouched.
 */
fun Project.preloadByteBuddyAgent() {
    tasks.withType(Test::class.java).configureEach {
        // Read lazily: the Android plugin replaces the task classpath after this block runs.
        jvmArgumentProviders.add(ByteBuddyAgentArgumentProvider(files(Callable { classpath })))
    }
}

/**
 * Adds a `testDebugUnitTest` task that runs every JVM test of a Kotlin Multiplatform module: the
 * Android host tests and the tests of a `jvm()` target when the module has one.
 *
 * CI runs `testDebugUnitTest` in all modules. A KMP module has no build types, so without this task
 * Gradle skips the module and its tests never run. It has no test options of its own: to filter with
 * `--tests`, run `testAndroidHostTest`. Kotlin/Native tests are not included, because they need macOS.
 */
fun Project.registerDebugUnitTestTask() {
    tasks.register("testDebugUnitTest") {
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        description = "Runs the JVM tests of this Kotlin Multiplatform module."
        dependsOn(tasks.withType(Test::class.java))
    }
}

/** Resolves the `-javaagent` argument for the Byte Buddy agent jar when the test run starts. */
internal class ByteBuddyAgentArgumentProvider(
    // The test task already declares its classpath as an input, so it is not declared twice here.
    @get:Internal val testClasspath: FileCollection,
) : CommandLineArgumentProvider {

    override fun asArguments(): Iterable<String> = testClasspath.files
        .firstOrNull { file -> file.name.startsWith(AGENT_JAR_PREFIX) && file.extension == "jar" }
        ?.let { agentJar -> listOf("-javaagent:${agentJar.absolutePath}") }
        .orEmpty()

    private companion object {

        const val AGENT_JAR_PREFIX = "byte-buddy-agent-"
    }
}
