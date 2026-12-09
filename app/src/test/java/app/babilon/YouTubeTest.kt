package app.babilon

import app.babilon.subtitles.Cue
import app.babilon.subtitles.YouTubeIds
import app.babilon.subtitles.YouTubeSubtitleFetcher
import app.babilon.subtitles.YouTubeSubtitleFetcher.Request
import app.babilon.subtitles.YouTubeSubtitleFetcher.Response
import app.babilon.subtitles.YouTubeSubtitleFetcher.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeTest {

    @Test
    fun `extracts ids from every link shape`() {
        val id = "dQw4w9WgXcQ"
        listOf(
            "https://www.youtube.com/watch?v=$id",
            "https://m.youtube.com/watch?feature=share&v=$id&t=10",
            "https://youtu.be/$id?si=abc",
            "https://youtube.com/shorts/$id",
            "https://www.youtube.com/live/$id",
            "https://www.youtube-nocookie.com/embed/$id",
            "Mira esto: https://youtu.be/$id",
            id,
        ).forEach { assertEquals(it, id, YouTubeIds.extract(it)) }
        assertNull(YouTubeIds.extract("https://example.com/watch"))
    }

    private fun playerJson(vararg tracks: String) =
        """{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[${tracks.joinToString(",")}]}}}"""

    private fun track(lang: String, asr: Boolean, url: String) =
        """{"baseUrl":"$url","languageCode":"$lang","name":{"runs":[{"text":"$lang"}]}${if (asr) ",\"kind\":\"asr\"" else ""}}"""

    private val json3 = """{"events":[{"tStartMs":0,"dDurationMs":1000,"segs":[{"utf8":"Ciao"}]}]}"""

    @Test
    fun `prefers human subtitles and regional variants`() {
        val fetcher = YouTubeSubtitleFetcher { Response(500, "") }
        val tracks = fetcher.parseTracks(org.json.JSONObject(playerJson(track("pt-BR", true, "a"), track("pt-BR", false, "b"), track("en", false, "c"))))
        assertEquals("b", fetcher.pickTrack(tracks, "pt")?.baseUrl)
        assertNull(fetcher.pickTrack(tracks, "it"))
    }

    @Test
    fun `fetches through the player api`() {
        val requests = mutableListOf<Request>()
        val fetcher = YouTubeSubtitleFetcher { r ->
            requests += r
            when {
                "youtubei/v1/player" in r.url -> Response(200, playerJson(track("it", false, "https://www.youtube.com/api/timedtext?v=x&lang=it&fmt=srv3")))
                "timedtext" in r.url && "fmt=json3" in r.url -> Response(200, json3)
                else -> Response(404, "")
            }
        }
        val result = fetcher.fetch("x", "it")
        assertEquals(Result.Success(listOf(Cue(0, 1000, "Ciao")), "it"), result)
        assertTrue("srv3 format is replaced", requests.last().url.endsWith("&fmt=json3") && "srv3" !in requests.last().url)
    }

    @Test
    fun `falls back to the watch page when the api fails`() {
        val fetcher = YouTubeSubtitleFetcher { r ->
            when {
                "youtubei" in r.url -> Response(403, "")
                "watch?v=" in r.url -> Response(200, "<script>var ytInitialPlayerResponse = ${playerJson(track("it", true, "https://t?x=1"))};var other = {};</script>")
                "fmt=json3" in r.url -> Response(200, "")
                r.url == "https://t?x=1" -> Response(200, "<transcript><text start=\"0\" dur=\"1\">Ciao</text></transcript>")
                else -> Response(404, "")
            }
        }
        assertEquals(Result.Success(listOf(Cue(0, 1000, "Ciao")), "it (automáticos)"), fetcher.fetch("x", "it"))
    }

    @Test
    fun `reports languages when the wanted one is missing`() {
        val fetcher = YouTubeSubtitleFetcher { r ->
            if ("youtubei" in r.url) Response(200, playerJson(track("en", false, "u"))) else Response(404, "")
        }
        assertEquals(Result.NoTracksInLanguage(listOf("en")), fetcher.fetch("x", "ja"))
    }

    @Test
    fun `reports failure when nothing works`() {
        val fetcher = YouTubeSubtitleFetcher { Response(429, "") }
        assertTrue(fetcher.fetch("x", "it") is Result.Failure)
    }

    @Test
    fun `extracts balanced json with braces inside strings`() {
        val html = """foo ytInitialPlayerResponse = {"a":"}{\"","b":{"c":1}}; bar"""
        assertEquals("""{"a":"}{\"","b":{"c":1}}""", YouTubeSubtitleFetcher.extractJsonAfter(html, "ytInitialPlayerResponse"))
    }
}
