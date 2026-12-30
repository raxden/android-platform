package task

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationVariant
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Fails the build when a dex file of the app bundle defines more than [maxClasses] classes.
 *
 * ART on 64-bit Android 10 and 11 cannot find some of the classes of a dex file that defines more than
 * 32,768 of them, so the app crashes on start with `ClassNotFoundException` or `NoClassDefFoundError`.
 * R8 does not prevent it: broad keep rules leave many tiny classes, and then a dex file reaches this
 * limit before the 65,536 method limit that makes R8 open another file.
 */
@DisableCachingByDefault(because = "Reading the dex headers is faster than using the build cache")
abstract class CheckDexClassCount : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val bundle: RegularFileProperty

    @get:Input
    abstract val maxClasses: Property<Int>

    @TaskAction
    fun execute() {
        val bundleFile = bundle.get().asFile
        val classCounts = ZipFile(bundleFile).use { zip -> zip.readDexClassCounts() }
        // Without this, a change in the bundle layout would turn the check off silently
        if (classCounts.isEmpty()) throw GradleException("No dex files found in $bundleFile")

        classCounts.forEach { (dex, count) -> logger.lifecycle("$dex defines $count classes") }

        val limit = maxClasses.get()
        val oversized = classCounts.filterValues { count -> count > limit }
        if (oversized.isNotEmpty()) throw GradleException(oversizedMessage(oversized, limit))
    }

    private fun ZipFile.readDexClassCounts(): Map<String, Int> =
        entries().asSequence()
            .filter { entry -> DEX_ENTRY.matches(entry.name) }
            .associate { entry -> entry.name to getInputStream(entry).use { it.readNBytes(DEX_HEADER_SIZE) } }
            .mapValues { (_, header) ->
                ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(CLASS_DEFS_SIZE_OFFSET)
            }

    private fun oversizedMessage(oversized: Map<String, Int>, limit: Int): String = buildString {
        appendLine("Too many classes in one dex file (limit: $limit):")
        oversized.forEach { (dex, count) -> appendLine("  $dex: $count") }
        appendLine("64-bit Android 10 and 11 lose classes above 32,768 per dex file, and the app crashes on start.")
        append("Look for broad R8 keep rules, in the app or in a library that was added or updated.")
    }

    companion object {

        private const val GROUP_TASK_NAME = "verification"

        // ART fails above 32,768. The margin is for the classes Google Play adds after the upload.
        private const val MAX_CLASSES_PER_DEX = 32_000

        private const val DEX_HEADER_SIZE = 0x70
        private const val CLASS_DEFS_SIZE_OFFSET = 0x60
        private val DEX_ENTRY = Regex("""[^/]+/dex/classes\d*\.dex""")

        /** Registers `check<Variant>DexClassCount` for [variant] and runs it as part of `bundle<Variant>`. */
        fun register(project: Project, variant: ApplicationVariant) {
            val variantName = variant.name.replaceFirstChar(Char::uppercase)
            val check = project.tasks.register<CheckDexClassCount>("check${variantName}DexClassCount") {
                group = GROUP_TASK_NAME
                description = "Fails if a dex file of the ${variant.name} bundle defines too many classes."
                bundle.set(variant.artifacts.get(SingleArtifact.BUNDLE))
                maxClasses.set(MAX_CLASSES_PER_DEX)
            }
            project.tasks.matching { it.name == "bundle$variantName" }.configureEach { dependsOn(check) }
        }
    }
}
