import com.raxdenstudios.publishing.model.Coordinates
import com.raxdenstudios.publishing.model.Developer
import extension.implementationBundle

plugins {
    alias(libs.plugins.android.versioning)
    alias(libs.plugins.android.library.conventions)
    alias(libs.plugins.android.publish.library)
}

android {
    namespace = "com.raxdenstudios.platform.announcement"
}

versioning {
    filePath = "version.properties"
}

publishLibrary {
    name = "Android Platform Announcement"
    description = "Android Platform Announcement"
    url = "https://github.com/raxden/android-platform-announcement"
    developer = Developer(
        id = "raxden",
        name = "Ángel Gómez",
        email = "raxden.dev@gmail.com",
    )
    coordinates = Coordinates.default.copy(artifactId = "platform-announcement")
}

dependencies {
    implementation(projects.platform.core)
    // api: the public handler takes a RemoteMessage, returns NotificationData and the config holds a NotificationChannel.
    api(projects.platform.device)
    // implementation: AreNotificationsEnabledUseCase checks the permission before posting.
    implementation(projects.platform.notification)

    implementation(platform(libs.commons.bom))
    implementation(libs.commons.android)
    implementation(libs.commons.core)
    implementation(libs.commons.coroutines)

    // api: the public AnnouncementTopicInitializer implements Initializer, so apps that reference it need it too.
    api(libs.androidx.startup)
    implementation(libs.androidx.core.ktx)
    implementation(libs.timber)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging)

    implementationBundle(libs.bundles.koin)

    testImplementation(libs.commons.coroutines.test)
    testImplementation(libs.truth)
    testImplementation(libs.mockk.android)
    testImplementation(libs.robolectric)
    testImplementation(libs.json)
}
