package com.raxdenstudios.platform.announcement.domain.model

/** Test fixtures of [AnnouncementMessage]. */
internal object AnnouncementMessageFixture {

    val mock = AnnouncementMessage(
        id = AnnouncementId("new_world_2027_01"),
        destination = "campaign",
        targetId = null,
        titles = mapOf("en" to "A new world is open", "es" to "Hay un mundo nuevo"),
        bodies = mapOf("en" to "Twenty new levels are waiting.", "es" to "Te esperan veinte niveles nuevos."),
    )
}
