package app.babilon

import app.babilon.data.ActivityDay
import app.babilon.data.Card
import app.babilon.data.LanguageSettings
import app.babilon.data.Phrase
import app.babilon.data.ReviewLog
import app.babilon.data.SubtitleTrack
import app.babilon.data.Video
import app.babilon.sync.Snapshot
import app.babilon.sync.SyncCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncCodecTest {

    private val snapshot = Snapshot(
        languages = listOf(LanguageSettings("it", true, false, 5)),
        videos = listOf(Video("v1", "abcdefghijk", "it", "Título \"raro\" ñ", 1, true, 42_000, 7, false)),
        subtitles = listOf(SubtitleTrack("v1", SubtitleTrack.SOURCE_FILE, "a.srt", "[[0,1000,\"Ciao\"]]", 3)),
        phrases = listOf(Phrase("p1", "v1", "abcdefghijk", "it", "Ciao", "Hola", 0, 1000, 1, 2, false)),
        cards = listOf(Card("c1", "p1", Card.DIRECTION_LISTEN, 99, 3.17, 5.2, 1, 0, 50, 51, false)),
        reviewLogs = listOf(ReviewLog("r1", "c1", 3, true, 50, 50)),
        activityDays = listOf(ActivityDay("2026-12-09", 50)),
    )

    @Test
    fun `round trip keeps every field`() {
        assertEquals(snapshot, SyncCodec.decode(SyncCodec.encode(snapshot)))
    }

    @Test
    fun `last change wins row by row`() {
        val local = listOf(Phrase("a", "v", "y", "it", "local", "", 0, 1, 0, updatedAt = 10), Phrase("b", "v", "y", "it", "local", "", 0, 1, 0, updatedAt = 30))
        val remote = listOf(
            Phrase("a", "v", "y", "it", "remote", "", 0, 1, 0, updatedAt = 20), // newer: wins
            Phrase("b", "v", "y", "it", "remote", "", 0, 1, 0, updatedAt = 30), // tie: local stays
            Phrase("c", "v", "y", "it", "remote", "", 0, 1, 0, updatedAt = 1, deleted = true), // new tombstone: taken
        )
        val toWrite = SyncCodec.newer(local, remote, { it.id }, { it.updatedAt })
        assertEquals(listOf("a", "c"), toWrite.map { it.id })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects files from the future`() {
        SyncCodec.decode("""{"format": 99}""")
    }
}
