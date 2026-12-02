import com.android.build.api.dsl.LibraryExtension
import extension.findBundleOrThrow
import extension.libs
import extension.testImplementationBundle

// Screenshot (Shot) tests on the JVM: Roborazzi captures Compose UI rendered by Robolectric native graphics.
// Apply it next to an Android library convention plugin. Tasks it adds:
//   ./gradlew <:module>:recordRoborazziDebug - records (overwrites) the golden images
//   ./gradlew <:module>:verifyRoborazziDebug - fails when a capture differs from its golden image
//   ./gradlew <:module>:compareRoborazziDebug - writes the diff images without failing
// The plain testDebugUnitTest run also executes the Shot tests, but captures nothing.
// More info -> https://github.com/takahirom/roborazzi and docs/screenshot-tests.md
plugins {
    id("io.github.takahirom.roborazzi")
}

// Robolectric renders the real layouts, so it needs the merged Android resources (strings, drawables, fonts).
pluginManager.withPlugin("com.android.library") {
    extensions.configure<LibraryExtension> {
        testOptions.unitTests.isIncludeAndroidResources = true
    }
}

roborazzi {
    // Golden images live in the repository, next to the tests that produce them.
    outputDir.set(layout.projectDirectory.dir("src/test/snapshots"))
}

dependencies {
    testImplementationBundle(libs.findBundleOrThrow("test-screenshot"))
}
