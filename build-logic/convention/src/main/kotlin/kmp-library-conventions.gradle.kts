import extension.checkMultiplatformSourceSets
import extension.disableJacocoTestAgent
import extension.includeHostTestsInCoverageReport
import extension.isCoverageEnabled
import extension.libs
import extension.preloadByteBuddyAgent
import extension.registerDebugUnitTestTask
import extension.versions
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

// JaCoCo coverage for the host tests; `-Pcoverage=false` turns it off (see CoverageExtension.kt)
val coverageEnabled = isCoverageEnabled
if (coverageEnabled) includeHostTestsInCoverageReport() else disableJacocoTestAgent()

// MockK needs the Byte Buddy agent; loading it at JVM start avoids the flaky self-attach (see UnitTestExtension.kt)
preloadByteBuddyAgent()

// CI runs `testDebugUnitTest` and `detekt`. Without these two lines both pass in a KMP module without checking anything
registerDebugUnitTestTask()
checkMultiplatformSourceSets()

kotlin {

    jvmToolchain(jdkVersion = libs.versions.jdk.asInt())

    android {
        compileSdk = libs.versions.compileSdk
        minSdk = libs.versions.minSdk

        compilerOptions {
            jvmTarget = JvmTarget.fromTarget(libs.versions.targetCompatibility.toString())
        }

        withHostTest {
            enableCoverage = coverageEnabled
        }

        packaging {
            resources {
                excludes.add("META-INF/LICENSE.md")
                excludes.add("META-INF/LICENSE-notice.md")
            }
        }
    }

    iosArm64()
    iosSimulatorArm64()
}
