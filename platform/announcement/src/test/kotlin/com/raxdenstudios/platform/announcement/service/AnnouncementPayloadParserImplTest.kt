package com.raxdenstudios.platform.announcement.service

import com.raxdenstudios.platform.announcement.domain.model.AnnouncementAudience
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementId
import com.raxdenstudios.platform.announcement.domain.model.AnnouncementTargetId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class AnnouncementPayloadParserImplTest {

    private val parser = AnnouncementPayloadParserImpl()

    private fun parse(
        json: String,
    ) = parser.parse(JSONObject(json))

    @Test
    fun `Given a complete payload When parsed Then every field is carried`() {
        val message = parse(
            """
            {"type":"announcement","id":"new_world_2027_01","destination":"campaign",
             "titles":{"en":"A new world","es":"Un mundo nuevo"},
             "bodies":{"en":"Open now","es":"Abierto ya"}}
            """.trimIndent(),
        )

        assertNotNull(message)
        assertEquals(AnnouncementId("new_world_2027_01"), message?.id)
        assertEquals("campaign", message?.destination)
        assertEquals(mapOf("en" to "A new world", "es" to "Un mundo nuevo"), message?.titles)
        assertEquals(mapOf("en" to "Open now", "es" to "Abierto ya"), message?.bodies)
    }

    @Test
    fun `Given any destination string When parsed Then it is kept as sent`() {
        listOf("campaign", "Campaign", "https://evil.example", "store", "daily_game").forEach { destination ->
            val message = parse("""{"id":"a","destination":"$destination"}""")

            assertEquals(destination, message?.destination)
        }
    }

    @Test
    fun `Given a missing destination When parsed Then it is home`() {
        assertEquals("home", parse("""{"id":"a"}""")?.destination)
    }

    @Test
    fun `Given a non string destination When parsed Then it is home`() {
        assertEquals("home", parse("""{"id":"a","destination":42}""")?.destination)
        assertEquals("home", parse("""{"id":"a","destination":null}""")?.destination)
    }

    @Test
    fun `Given a target id When parsed Then it is carried`() {
        val message = parse("""{"id":"a","target_id":"station:123.x-y_z"}""")

        assertEquals(AnnouncementTargetId("station:123.x-y_z"), message?.targetId)
    }

    @Test
    fun `Given no target id When parsed Then it is null`() {
        assertNull(parse("""{"id":"a"}""")?.targetId)
    }

    @Test
    fun `Given an invalid target id When parsed Then the message is valid without it`() {
        val message = parse("""{"id":"a","target_id":"has/slash","titles":{"en":"T"}}""")

        assertNotNull(message)
        assertNull(message?.targetId)
        assertEquals(AnnouncementId("a"), message?.id)
    }

    @Test
    fun `Given direct true When parsed Then direct is requested`() {
        assertTrue(parse("""{"id":"a","direct":true}""")?.isDirectRequested == true)
    }

    @Test
    fun `Given direct as a string When parsed Then direct is not requested`() {
        assertFalse(parse("""{"id":"a","direct":"true"}""")?.isDirectRequested == true)
    }

    @Test
    fun `Given direct false or missing When parsed Then direct is not requested`() {
        assertFalse(parse("""{"id":"a","direct":false}""")?.isDirectRequested == true)
        assertFalse(parse("""{"id":"a"}""")?.isDirectRequested == true)
    }

    @Test
    fun `Given a missing id When parsed Then the message is invalid`() {
        assertNull(parse("""{"type":"announcement","titles":{"en":"T"},"bodies":{"en":"B"}}"""))
    }

    @Test
    fun `Given an id that is not a string When parsed Then the message is invalid`() {
        assertNull(parse("""{"id":123}"""))
        assertNull(parse("""{"id":null}"""))
        assertNull(parse("""{"id":["a"]}"""))
        assertNull(parse("""{"id":true}"""))
    }

    @Test
    fun `Given a bad id When parsed Then the message is invalid`() {
        assertNull(parse("""{"id":""}"""))
        assertNull(parse("""{"id":"has space"}"""))
        assertNull(parse("""{"id":"slash/../id"}"""))
        assertNull(parse("""{"id":"${"a".repeat(AnnouncementId.MAX_LENGTH + 1)}"}"""))
    }

    @Test
    fun `Given no titles and bodies When parsed Then both maps are empty`() {
        val message = parse("""{"id":"a"}""")

        assertTrue(message?.titles?.isEmpty() == true)
        assertTrue(message?.bodies?.isEmpty() == true)
    }

    @Test
    fun `Given titles that are not an object When parsed Then they are empty`() {
        val message = parse("""{"id":"a","titles":"Hello","bodies":["Hello"]}""")

        assertTrue(message?.titles?.isEmpty() == true)
        assertTrue(message?.bodies?.isEmpty() == true)
    }

    @Test
    fun `Given a title of exactly the maximum length When parsed Then it is kept whole`() {
        val title = "t".repeat(AnnouncementPayloadParserImpl.MAX_TITLE_LENGTH)

        val message = parse("""{"id":"a","titles":{"en":"$title"}}""")

        assertEquals(title, message?.titles?.get("en"))
    }

    @Test
    fun `Given a title longer than 80 When parsed Then it is cut to 80 ending with an ellipsis`() {
        val title = "t".repeat(AnnouncementPayloadParserImpl.MAX_TITLE_LENGTH + 20)

        val cut = parse("""{"id":"a","titles":{"en":"$title"}}""")?.titles?.get("en").orEmpty()

        assertEquals(80, cut.length)
        assertTrue(cut.endsWith("…"))
        assertEquals("t".repeat(79) + "…", cut)
    }

    @Test
    fun `Given a body longer than 240 When parsed Then it is cut to 240 ending with an ellipsis`() {
        val body = "b".repeat(AnnouncementPayloadParserImpl.MAX_BODY_LENGTH + 1)

        val cut = parse("""{"id":"a","bodies":{"en":"$body"}}""")?.bodies?.get("en").orEmpty()

        assertEquals(240, cut.length)
        assertEquals("b".repeat(239) + "…", cut)
    }

    @Test
    fun `Given a body of exactly 240 When parsed Then it is kept whole`() {
        val body = "b".repeat(240)

        assertEquals(body, parse("""{"id":"a","bodies":{"en":"$body"}}""")?.bodies?.get("en"))
    }

    @Test
    fun `Given a text of 200 When parsed Then the title is cut and the body is not`() {
        val text = "x".repeat(200)

        val message = parse("""{"id":"a","titles":{"en":"$text"},"bodies":{"en":"$text"}}""")

        assertEquals(80, message?.titles?.get("en")?.length)
        assertEquals(200, message?.bodies?.get("en")?.length)
    }

    @Test
    fun `Given a cut that ends in spaces When parsed Then the spaces before the ellipsis are dropped`() {
        val title = "a".repeat(70) + " ".repeat(20) + "tail"

        val cut = parse("""{"id":"a","titles":{"en":"$title"}}""")?.titles?.get("en")

        assertEquals("a".repeat(70) + "…", cut)
    }

    @Test
    fun `Given a cut that would split a surrogate pair When parsed Then the pair is dropped whole`() {
        // 78 letters, then an emoji (2 chars) lands on positions 78 and 79: the cut keeps 79 chars and ends mid-pair.
        val title = "a".repeat(78) + "😀" + "z".repeat(10)

        val cut = parse("""{"id":"a","titles":{"en":"$title"}}""")?.titles?.get("en").orEmpty()

        assertEquals("a".repeat(78) + "…", cut)
        assertTrue(cut.none { char -> char.isHighSurrogate() })
    }

    @Test
    fun `Given control characters When parsed Then they become spaces`() {
        val message = parse("""{"id":"a","titles":{"en":"Hi\tthere\nfriend\u0000x\u001b"}}""")

        assertEquals("Hi there friend x", message?.titles?.get("en"))
    }

    @Test
    fun `Given a C1 control character When parsed Then it becomes a space`() {
        val message = parse("""{"id":"a","titles":{"en":"Hi\u0085there"}}""")

        assertEquals("Hi there", message?.titles?.get("en"))
    }

    @Test
    fun `Given bidi override and isolate characters When parsed Then they become spaces`() {
        val message = parse("""{"id":"a","titles":{"en":"a\u202Eb\u2066c"}}""")

        assertEquals("a b c", message?.titles?.get("en"))
    }

    @Test
    fun `Given a zero width space and a BOM When parsed Then they become spaces`() {
        val message = parse("""{"id":"a","titles":{"en":"a\u200Bb\uFEFFc"}}""")

        assertEquals("a b c", message?.titles?.get("en"))
    }

    @Test
    fun `Given line and paragraph separators When parsed Then they become spaces`() {
        val message = parse("""{"id":"a","titles":{"en":"a\u2028b\u2029c"}}""")

        assertEquals("a b c", message?.titles?.get("en"))
    }

    @Test
    fun `Given a zero width joiner inside an emoji sequence When parsed Then it is kept`() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"

        val message = parse("""{"id":"a","titles":{"en":"$family"}}""")

        assertEquals(family, message?.titles?.get("en"))
    }

    @Test
    fun `Given accented text When parsed Then it is kept`() {
        val message = parse("""{"id":"a","titles":{"es":"¡Canción nueva, señor Müller!"}}""")

        assertEquals("¡Canción nueva, señor Müller!", message?.titles?.get("es"))
    }

    @Test
    fun `Given a text with surrounding whitespace When parsed Then it is trimmed`() {
        val message = parse("""{"id":"a","titles":{"en":"  Hello  "}}""")

        assertEquals("Hello", message?.titles?.get("en"))
    }

    @Test
    fun `Given blank or empty texts When parsed Then those languages are dropped`() {
        val message = parse("""{"id":"a","titles":{"en":"   ","es":"","fr":"\n\t","de":"Hallo"}}""")

        assertEquals(mapOf("de" to "Hallo"), message?.titles)
    }

    @Test
    fun `Given values that are not strings When parsed Then those languages are dropped`() {
        val message = parse("""{"id":"a","titles":{"en":5,"es":null,"fr":{"x":1},"de":["a"],"it":"Ciao"}}""")

        assertEquals(mapOf("it" to "Ciao"), message?.titles)
    }

    @Test
    fun `Given keys that are not language tags When parsed Then they are dropped`() {
        val titles = """{"en":"A","pt-BR":"B","pt_BR":"C","e":"D","english":"E","en-":"F","../x":"G","":"H"}"""

        val message = parse("""{"id":"a","titles":$titles}""")

        assertEquals(mapOf("en" to "A", "pt-BR" to "B", "pt_BR" to "C"), message?.titles)
    }

    @Test
    fun `Given more languages than the maximum When parsed Then only the maximum is kept`() {
        val titles = (0 until 30).joinToString(",") { index ->
            val tag = "a" + ('a' + index / 26) + ('a' + index % 26)
            "\"$tag\":\"T$index\""
        }

        val message = parse("""{"id":"a","titles":{$titles}}""")

        assertEquals(AnnouncementPayloadParserImpl.MAX_LANGUAGES, message?.titles?.size)
    }

    @Test
    fun `Given a payload without English When parsed Then it is still a valid message`() {
        val message = parse("""{"id":"a","titles":{"es":"Hola"},"bodies":{"es":"Mundo"}}""")

        assertEquals(mapOf("es" to "Hola"), message?.titles)
        assertEquals(mapOf("es" to "Mundo"), message?.bodies)
    }

    @Test
    fun `Given a title in one language and a body in another When parsed Then both are kept apart`() {
        val message = parse("""{"id":"a","titles":{"es":"Hola"},"bodies":{"en":"World"}}""")

        assertEquals(mapOf("es" to "Hola"), message?.titles)
        assertEquals(mapOf("en" to "World"), message?.bodies)
    }

    private fun audienceOf(
        audience: String,
    ) = parse("""{"id":"a","audience":$audience}""")

    @Test
    fun `Given no audience When parsed Then it is for everyone`() {
        assertEquals(AnnouncementAudience.Everyone, parse("""{"id":"a"}""")?.audience)
    }

    @Test
    fun `Given an empty audience object When parsed Then it is for everyone`() {
        assertEquals(AnnouncementAudience.Everyone, audienceOf("{}")?.audience)
    }

    @Test
    fun `Given a complete audience When parsed Then every part is carried`() {
        val message = audienceOf("""{"languages":["es","pt-BR"],"min_version_code":100,"max_version_code":200}""")

        assertEquals(
            AnnouncementAudience(languages = listOf("es", "pt-BR"), minVersionCode = 100L, maxVersionCode = 200L),
            message?.audience,
        )
    }

    @Test
    fun `Given only languages When parsed Then the version bounds are null`() {
        val audience = audienceOf("""{"languages":["es"]}""")?.audience

        assertEquals(AnnouncementAudience(languages = listOf("es")), audience)
    }

    @Test
    fun `Given only a minimum version When parsed Then the other parts are null`() {
        val audience = audienceOf("""{"min_version_code":12400000}""")?.audience

        assertEquals(AnnouncementAudience(minVersionCode = 12_400_000L), audience)
    }

    @Test
    fun `Given only a maximum version When parsed Then the other parts are null`() {
        val audience = audienceOf("""{"max_version_code":12400000}""")?.audience

        assertEquals(AnnouncementAudience(maxVersionCode = 12_400_000L), audience)
    }

    @Test
    fun `Given equal minimum and maximum versions When parsed Then the audience is kept`() {
        val audience = audienceOf("""{"min_version_code":5,"max_version_code":5}""")?.audience

        assertEquals(AnnouncementAudience(minVersionCode = 5L, maxVersionCode = 5L), audience)
    }

    @Test
    fun `Given a version code above the Int range When parsed Then it is kept as a Long`() {
        val audience = audienceOf("""{"min_version_code":5000000000}""")?.audience

        assertEquals(5_000_000_000L, audience?.minVersionCode)
    }

    @Test
    fun `Given a minimum above the maximum When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"min_version_code":200,"max_version_code":100}"""))
    }

    @Test
    fun `Given an audience that is not an object When parsed Then the message is invalid`() {
        assertNull(audienceOf("null"))
        assertNull(audienceOf("""["es"]"""))
        assertNull(audienceOf(""""es""""))
        assertNull(audienceOf("42"))
        assertNull(audienceOf("true"))
    }

    @Test
    fun `Given empty languages When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"languages":[]}"""))
    }

    @Test
    fun `Given languages that are not a list When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"languages":"es"}"""))
        assertNull(audienceOf("""{"languages":null}"""))
        assertNull(audienceOf("""{"languages":{"es":true}}"""))
    }

    @Test
    fun `Given a language that is not a string When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"languages":["es",42]}"""))
        assertNull(audienceOf("""{"languages":[null]}"""))
    }

    @Test
    fun `Given a language that is not a language tag When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"languages":["es","english"]}"""))
        assertNull(audienceOf("""{"languages":["e"]}"""))
        assertNull(audienceOf("""{"languages":[""]}"""))
        assertNull(audienceOf("""{"languages":["es-"]}"""))
    }

    @Test
    fun `Given language tags with underscore or another case When parsed Then they are kept as sent`() {
        val audience = audienceOf("""{"languages":["pt_BR","ES"]}""")?.audience

        assertEquals(listOf("pt_BR", "ES"), audience?.languages)
    }

    @Test
    fun `Given a version code that is not a whole number When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"min_version_code":"100"}"""))
        assertNull(audienceOf("""{"min_version_code":1.5}"""))
        assertNull(audienceOf("""{"min_version_code":null}"""))
        assertNull(audienceOf("""{"min_version_code":true}"""))
        assertNull(audienceOf("""{"max_version_code":"100"}"""))
        assertNull(audienceOf("""{"max_version_code":2.5}"""))
        assertNull(audienceOf("""{"max_version_code":[1]}"""))
    }

    @Test
    fun `Given a version code that is not positive When parsed Then the message is invalid`() {
        assertNull(audienceOf("""{"min_version_code":0}"""))
        assertNull(audienceOf("""{"min_version_code":-1}"""))
        assertNull(audienceOf("""{"max_version_code":0}"""))
        assertNull(audienceOf("""{"max_version_code":-5}"""))
    }

    @Test
    fun `Given one invalid part among valid ones When parsed Then the whole message is invalid`() {
        assertNull(audienceOf("""{"languages":["es"],"min_version_code":"x"}"""))
        assertNull(audienceOf("""{"languages":[],"max_version_code":10}"""))
    }

    @Test
    fun `Given unknown audience keys When parsed Then they are ignored`() {
        val audience = audienceOf("""{"countries":["ES"],"min_version_code":10}""")?.audience

        assertEquals(AnnouncementAudience(minVersionCode = 10L), audience)
    }

    @Test
    fun `Given an invalid audience and a valid id When parsed Then the message is invalid`() {
        assertNull(parse("""{"id":"a","audience":{"languages":[]},"titles":{"en":"T"},"bodies":{"en":"B"}}"""))
    }

    @Test
    fun `Given a missing id and a valid audience When parsed Then the message is invalid`() {
        assertNull(parse("""{"audience":{"languages":["es"]}}"""))
    }
}
