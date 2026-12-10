package app.babilon.data

import androidx.room.withTransaction
import app.babilon.srs.Fsrs
import app.babilon.srs.MemoryState
import app.babilon.srs.Rating
import app.babilon.subtitles.Cue
import app.babilon.subtitles.CueCodec
import app.babilon.subtitles.SubtitleParsers
import app.babilon.subtitles.YouTubeIds
import app.babilon.subtitles.YouTubeSubtitleFetcher
import app.babilon.sync.Snapshot
import app.babilon.sync.SyncCodec
import app.babilon.translate.PhraseTranslator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class Repository(
    private val db: BabilonDatabase,
    private val fetcher: YouTubeSubtitleFetcher = YouTubeSubtitleFetcher(),
    val translator: PhraseTranslator = PhraseTranslator(),
    private val fsrs: Fsrs = Fsrs(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    internal val dao = db.dao()

    // ---------- Languages ----------

    val languageSettings: Flow<List<LanguageSettings>> = dao.observeLanguageSettings()

    /** First run: English (maintenance, with production cards) and Italian (first new language). */
    suspend fun ensureDefaults() {
        val existing = dao.languageSettings().map { it.code }.toSet()
        val now = clock()
        val missing = Language.entries.filter { it.code !in existing }.map {
            LanguageSettings(
                code = it.code,
                enabled = it == Language.ENGLISH || it == Language.ITALIAN,
                reverseCards = it == Language.ENGLISH,
                updatedAt = if (existing.isEmpty()) 0 else now,
            )
        }
        if (missing.isNotEmpty()) dao.upsertLanguageSettings(missing)
    }

    /**
     * Sequential learning: one new language in focus at a time (English is maintained separately).
     * [language] null leaves no new language in focus.
     */
    suspend fun setFocusLanguage(language: Language?) {
        val now = clock()
        val changed = dao.languageSettings()
            .filter { it.code != Language.ENGLISH.code }
            .mapNotNull { s ->
                val focus = s.code == language?.code
                if (s.enabled != focus) s.copy(enabled = focus, updatedAt = now) else null
            }
        if (changed.isNotEmpty()) dao.upsertLanguageSettings(changed)
    }

    suspend fun updateLanguage(settings: LanguageSettings) =
        dao.upsertLanguageSettings(listOf(settings.copy(updatedAt = clock())))

    // ---------- Videos ----------

    val videos: Flow<List<Video>> = dao.observeVideos()
    fun video(id: String): Flow<Video?> = dao.observeVideo(id)

    sealed interface AddResult {
        data class Added(val videoId: String) : AddResult
        data class AlreadyThere(val videoId: String) : AddResult
        data object InvalidLink : AddResult
    }

    suspend fun addVideo(link: String, language: Language): AddResult {
        val youtubeId = YouTubeIds.extract(link) ?: return AddResult.InvalidLink
        dao.videoByYoutubeId(youtubeId)?.let { return AddResult.AlreadyThere(it.id) }
        val title = withContext(Dispatchers.IO) { YouTubeSubtitleFetcher.fetchTitle(youtubeId) } ?: "Video $youtubeId"
        val now = clock()
        val video = Video(UUID.randomUUID().toString(), youtubeId, language.code, title, addedAt = now, updatedAt = now)
        dao.upsertVideos(listOf(video))
        return AddResult.Added(video.id)
    }

    suspend fun setWatched(video: Video, watched: Boolean) =
        dao.upsertVideos(listOf(video.copy(watched = watched, updatedAt = clock())))

    suspend fun savePosition(videoId: String, positionMs: Long) {
        val video = dao.video(videoId) ?: return
        if (kotlin.math.abs(video.lastPositionMs - positionMs) < 5_000) return
        dao.upsertVideos(listOf(video.copy(lastPositionMs = positionMs, updatedAt = clock())))
    }

    suspend fun deleteVideo(video: Video) =
        dao.upsertVideos(listOf(video.copy(deleted = true, updatedAt = clock())))

    // ---------- Subtitles ----------

    fun subtitles(videoId: String): Flow<SubtitleTrack?> = dao.observeSubtitles(videoId)

    sealed interface SubtitleLoad {
        data object Ok : SubtitleLoad
        data class NotInLanguage(val available: List<String>) : SubtitleLoad
        data class Failed(val reason: String) : SubtitleLoad
    }

    suspend fun fetchSubtitles(video: Video): SubtitleLoad = withContext(Dispatchers.IO) {
        when (val result = fetcher.fetch(video.youtubeId, video.language)) {
            is YouTubeSubtitleFetcher.Result.Success -> {
                storeCues(video.id, SubtitleTrack.SOURCE_YOUTUBE, result.label, result.cues)
                SubtitleLoad.Ok
            }
            is YouTubeSubtitleFetcher.Result.NoTracksInLanguage -> SubtitleLoad.NotInLanguage(result.available)
            is YouTubeSubtitleFetcher.Result.Failure -> SubtitleLoad.Failed(result.reason)
        }
    }

    /** Returns the number of lines read from the file. */
    suspend fun importSubtitleFile(videoId: String, fileName: String, content: String): Int {
        val cues = SubtitleParsers.parseAny(content)
        if (cues.isNotEmpty()) storeCues(videoId, SubtitleTrack.SOURCE_FILE, fileName, cues)
        return cues.size
    }

    private suspend fun storeCues(videoId: String, source: String, label: String, cues: List<Cue>) =
        dao.upsertSubtitles(listOf(SubtitleTrack(videoId, source, label, CueCodec.encode(cues), clock())))

    // ---------- Phrases ----------

    fun phrasesForVideo(videoId: String): Flow<List<Phrase>> = dao.observePhrasesForVideo(videoId)

    /** Saves a phrase and its two cards. The production card only shows up where it's enabled. */
    suspend fun savePhrase(video: Video, text: String, translation: String, startMs: Long, endMs: Long) {
        val now = clock()
        val phrase = Phrase(
            id = UUID.randomUUID().toString(), videoId = video.id, youtubeId = video.youtubeId,
            language = video.language, text = text.trim(), translation = translation.trim(),
            startMs = startMs, endMs = maxOf(endMs, startMs + 1000), createdAt = now, updatedAt = now,
        )
        dao.upsertPhrases(listOf(phrase))
        dao.upsertCards(
            listOf(Card.DIRECTION_LISTEN, Card.DIRECTION_PRODUCE).map {
                Card(UUID.randomUUID().toString(), phrase.id, it, due = now, updatedAt = now)
            }
        )
        markActiveToday()
    }

    suspend fun updatePhrase(phrase: Phrase, text: String, translation: String) =
        dao.upsertPhrases(listOf(phrase.copy(text = text.trim(), translation = translation.trim(), updatedAt = clock())))

    suspend fun deletePhrase(phrase: Phrase) {
        val now = clock()
        dao.upsertPhrases(listOf(phrase.copy(deleted = true, updatedAt = now)))
        dao.upsertCards(dao.cardsForPhrase(phrase.id).map { it.copy(deleted = true, updatedAt = now) })
    }

    // ---------- Review ----------

    /** Due reviews first, then new cards up to the daily limit. */
    suspend fun reviewQueue(): List<CardWithPhrase> {
        val now = clock()
        val due = dao.dueCards(now)
        val newToday = dao.newCardsReviewedSince(startOfToday())
        val newAllowed = (NEW_CARDS_PER_DAY - newToday).coerceAtLeast(0)
        val (fresh, review) = due.partition { it.card.isNew }
        return review + fresh.take(newAllowed)
    }

    fun dueCount(): Flow<Int> = dao.observeDueCount(clock())

    fun previewIntervals(card: Card): Map<Rating, Long> = fsrs.preview(card.memoryState(), clock())

    /** Records the answer and returns the card with its new schedule. */
    suspend fun rate(card: Card, rating: Rating): Card {
        val now = clock()
        val next = fsrs.review(card.memoryState(), rating, now)
        val updated = card.copy(
            due = next.due, stability = next.stability, difficulty = next.difficulty,
            reps = next.reps, lapses = next.lapses, lastReview = next.lastReview, updatedAt = now,
        )
        dao.upsertCards(listOf(updated))
        dao.insertReviewLog(ReviewLog(UUID.randomUUID().toString(), card.id, rating.value, card.isNew, now, now))
        markActiveToday()
        return updated
    }

    private fun Card.memoryState(): MemoryState? =
        if (isNew) null else MemoryState(stability, difficulty, reps, lapses, lastReview, due)

    // ---------- Progress ----------

    suspend fun markActiveToday() = dao.insertActivityDay(ActivityDay(LocalDate.now(zone).toString(), clock()))

    fun activeDaysThisWeek(): Flow<Int> = dao.observeActiveDaysSince(startOfWeek().toString())
    fun phraseCount(): Flow<Int> = dao.observePhraseCount()
    fun reviewsThisWeek(): Flow<Int> =
        dao.observeReviewCountSince(startOfWeek().atStartOfDay(zone).toInstant().toEpochMilli())

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun startOfWeek(): LocalDate = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private fun startOfToday(): Long = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    // ---------- Sync and backup ----------

    suspend fun snapshot(): Snapshot = Snapshot(
        languages = dao.languageSettings(),
        videos = dao.allVideos(),
        subtitles = dao.subtitlesBySource(SubtitleTrack.SOURCE_FILE),
        phrases = dao.allPhrases(),
        cards = dao.allCards(),
        reviewLogs = dao.allReviewLogs(),
        activityDays = dao.allActivityDays(),
    )

    suspend fun exportJson(): String = SyncCodec.encode(snapshot())

    /** Merges another copy into the local data: for each row, the most recent change wins. */
    suspend fun merge(incoming: Snapshot) {
        val local = snapshot()
        db.runInTransactionSuspending {
            dao.upsertLanguageSettings(SyncCodec.newer(local.languages, incoming.languages, { it.code }, { it.updatedAt }))
            dao.upsertVideos(SyncCodec.newer(local.videos, incoming.videos, { it.id }, { it.updatedAt }))
            dao.upsertSubtitles(SyncCodec.newer(local.subtitles, incoming.subtitles, { it.videoId }, { it.updatedAt }))
            dao.upsertPhrases(SyncCodec.newer(local.phrases, incoming.phrases, { it.id }, { it.updatedAt }))
            dao.upsertCards(SyncCodec.newer(local.cards, incoming.cards, { it.id }, { it.updatedAt }))
            dao.upsertReviewLogs(SyncCodec.newer(local.reviewLogs, incoming.reviewLogs, { it.id }, { it.updatedAt }))
            dao.upsertActivityDays(SyncCodec.newer(local.activityDays, incoming.activityDays, { it.date }, { it.updatedAt }))
        }
    }

    suspend fun importJson(json: String) = merge(SyncCodec.decode(json))

    companion object {
        const val NEW_CARDS_PER_DAY = 20
    }
}

private suspend fun BabilonDatabase.runInTransactionSuspending(block: suspend () -> Unit) =
    withTransaction { block() }
