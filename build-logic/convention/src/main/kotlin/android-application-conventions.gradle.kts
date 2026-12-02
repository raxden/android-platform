import extension.disableJacocoTestAgent
import extension.getSigningConfigProperties
import extension.isCoverageEnabled
import extension.libs
import extension.versions

plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
    id("kotlin-parcelize")
}

// JaCoCo coverage for debug builds/tests; `-Pcoverage=false` turns it off (see CoverageExtension.kt)
val coverageEnabled = isCoverageEnabled
if (!coverageEnabled) disableJacocoTestAgent()

android {

    compileSdk = libs.versions.compileSdk

    compileOptions {
        sourceCompatibility = libs.versions.sourceCompatibility
        targetCompatibility = libs.versions.targetCompatibility
    }

    signingConfigs {
        getByName("debug") {
            storeFile = project.file("${project.rootDir}/config/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            project.getSigningConfigProperties("release").run {
                storeFile = project.file("${project.rootDir}/${getProperty("storeFile")}")
                storePassword = getProperty("storePassword")
                keyAlias = getProperty("keyAlias")
                keyPassword = getProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        minSdk = libs.versions.minSdk
        targetSdk = libs.versions.targetSdk

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("debug")

            // Proguard configuration
            isMinifyEnabled = false

            // Tests configuration
            enableUnitTestCoverage = coverageEnabled
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")

            // Proguard configuration
            isMinifyEnabled = true
            isShrinkResources = true

            // Package native debug symbols into the AAB so Google Play can symbolicate
            // native crashes and ANRs (BUNDLE-METADATA/com.android.tools.build.debugsymbols)
            ndk {
                debugSymbolLevel = "FULL"
            }

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    packaging {
        resources {
            excludes.add("META-INF/LICENSE.md")
            excludes.add("META-INF/LICENSE-notice.md")
            excludes.add("META-INF/*.kotlin_module")
        }
    }
}

kotlin {
    jvmToolchain(jdkVersion = libs.versions.jdk.asInt())
}