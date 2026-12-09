package app.babilon

import app.babilon.subtitles.Cue
import app.babilon.subtitles.CueCodec
import app.babilon.subtitles.SubtitleParsers
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleParsersTest {

    @Test
    fun `parses srt with tags, multiple lines and windows newlines`() {
        val srt = "\uFEFF1\r\n00:00:01,000 --> 00:00:03,500\r\n<i>Ciao,</i> come\r\nstai?\r\n\r\n2\r\n00:00:04,000 --> 00:00:05,000\r\n{\\an8}Bene &amp; tu?\r\n"
        assertEquals(
            listOf(Cue(1000, 3500, "Ciao, come stai?"), Cue(4000, 5000, "Bene & tu?")),
            SubtitleParsers.parseAny(srt),
        )
    }

    @Test
    fun `parses webvtt without hours and with cue settings`() {
        val vtt = """
            WEBVTT

            NOTE a comment

            intro
            00:01.250 --> 00:02.000 align:start position:10%
            Hallo Welt

            01:00:00.000 --> 01:00:01.000
            Tschüss
        """.trimIndent()
        assertEquals(
            listOf(Cue(1250, 2000, "Hallo Welt"), Cue(3_600_000, 3_601_000, "Tschüss")),
            SubtitleParsers.parseAny(vtt),
        )
    }

    @Test
    fun `parses youtube json3 and skips empty events`() {
        val json = """
            {"events":[
              {"tStartMs":0,"dDurationMs":5000,"id":1,"wpWinPosId":1},
              {"tStartMs":100,"dDurationMs":2000,"segs":[{"utf8":"Olá"},{"utf8":" mundo","tOffsetMs":400}]},
              {"tStartMs":2100,"dDurationMs":10,"segs":[{"utf8":"\n"}]},
              {"tStartMs":2200,"dDurationMs":1500,"segs":[{"utf8":"tudo bem?"}]}
            ]}
        """.trimIndent()
        assertEquals(listOf(Cue(100, 2100, "Olá mundo"), Cue(2200, 3700, "tudo bem?")), SubtitleParsers.parseAny(json))
    }

    @Test
    fun `parses both youtube xml formats`() {
        val legacy = """<?xml version="1.0"?><transcript><text start="1.5" dur="2">it&#39;s &amp;quot;fine&amp;quot;</text></transcript>"""
        assertEquals(listOf(Cue(1500, 3500, "it's \"fine\"")), SubtitleParsers.parseAny(legacy))
        val srv3 = """<timedtext format="3"><body><p t="200" d="900">안녕하세요</p></body></timedtext>"""
        assertEquals(listOf(Cue(200, 1100, "안녕하세요")), SubtitleParsers.parseAny(srv3))
    }

    @Test
    fun `merges repeated lines and trims overlaps`() {
        val cues = listOf(Cue(0, 4000, "a"), Cue(3000, 6000, "a"), Cue(5000, 7000, "b"))
        assertEquals(listOf(Cue(0, 5000, "a"), Cue(5000, 7000, "b")), SubtitleParsers.normalize(cues))
    }

    @Test
    fun `codec round trip and active index`() {
        val cues = listOf(Cue(0, 1000, "uno \"dos\""), Cue(1000, 2000, "tres"), Cue(5000, 6000, "cuatro"))
        assertEquals(cues, CueCodec.decode(CueCodec.encode(cues)))
        assertEquals(-1, CueCodec.activeIndex(cues, -1))
        assertEquals(0, CueCodec.activeIndex(cues, 999))
        assertEquals(1, CueCodec.activeIndex(cues, 3000))
        assertEquals(2, CueCodec.activeIndex(cues, 99_000))
    }
}
