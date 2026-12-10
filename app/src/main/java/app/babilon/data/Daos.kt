package app.babilon.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BabilonDao {
    // Languages
    @Query("SELECT * FROM language_settings")
    fun observeLanguageSettings(): Flow<List<LanguageSettings>>

    @Query("SELECT * FROM language_settings")
    suspend fun languageSettings(): List<LanguageSettings>

    @Upsert
    suspend fun upsertLanguageSettings(items: List<LanguageSettings>)

    // Videos
    @Query("SELECT * FROM videos WHERE deleted = 0 ORDER BY watched ASC, addedAt ASC")
    fun observeVideos(): Flow<List<Video>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun video(id: String): Video?

    @Query("SELECT * FROM videos WHERE id = :id")
    fun observeVideo(id: String): Flow<Video?>

    @Query("SELECT * FROM videos WHERE youtubeId = :youtubeId AND deleted = 0 LIMIT 1")
    suspend fun videoByYoutubeId(youtubeId: String): Video?

    @Upsert
    suspend fun upsertVideos(items: List<Video>)

    // Subtitles
    @Query("SELECT * FROM subtitles WHERE videoId = :videoId")
    fun observeSubtitles(videoId: String): Flow<SubtitleTrack?>

    @Query("SELECT * FROM subtitles WHERE source = :source")
    suspend fun subtitlesBySource(source: String): List<SubtitleTrack>

    @Upsert
    suspend fun upsertSubtitles(items: List<SubtitleTrack>)

    // Phrases
    @Query("SELECT * FROM phrases WHERE videoId = :videoId AND deleted = 0 ORDER BY startMs")
    fun observePhrasesForVideo(videoId: String): Flow<List<Phrase>>

    @Query("SELECT COUNT(*) FROM phrases WHERE deleted = 0")
    fun observePhraseCount(): Flow<Int>

    @Query("SELECT * FROM phrases WHERE language = :language AND deleted = 0")
    suspend fun phrasesForLanguage(language: String): List<Phrase>

    @Upsert
    suspend fun upsertPhrases(items: List<Phrase>)

    // Cards
    @Query("SELECT * FROM cards WHERE phraseId = :phraseId")
    suspend fun cardsForPhrase(phraseId: String): List<Card>

    @Upsert
    suspend fun upsertCards(items: List<Card>)

    /**
     * Cards due before [now] in every language, including ones no longer in focus, so earlier
     * languages keep being reviewed. Production cards only where enabled for the language.
     */
    @Transaction
    @Query(
        """
        SELECT cards.* FROM cards
        JOIN phrases ON phrases.id = cards.phraseId
        JOIN language_settings ls ON ls.code = phrases.language
        WHERE cards.deleted = 0 AND phrases.deleted = 0
          AND (cards.direction = 0 OR ls.reverseCards = 1)
          AND cards.due <= :now
        ORDER BY cards.reps = 0, cards.due
        """
    )
    suspend fun dueCards(now: Long): List<CardWithPhrase>

    @Query(
        """
        SELECT COUNT(*) FROM cards
        JOIN phrases ON phrases.id = cards.phraseId
        JOIN language_settings ls ON ls.code = phrases.language
        WHERE cards.deleted = 0 AND phrases.deleted = 0
          AND (cards.direction = 0 OR ls.reverseCards = 1)
          AND cards.due <= :now
        """
    )
    fun observeDueCount(now: Long): Flow<Int>

    // Logs and activity
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewLog(log: ReviewLog)

    @Query("SELECT COUNT(*) FROM review_logs WHERE reviewedAt >= :since")
    fun observeReviewCountSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM review_logs WHERE reviewedAt >= :since AND wasNew = 1")
    suspend fun newCardsReviewedSince(since: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivityDay(day: ActivityDay)

    @Query("SELECT COUNT(*) FROM activity_days WHERE date >= :fromDate")
    fun observeActiveDaysSince(fromDate: String): Flow<Int>

    // Full dumps for sync and export
    @Query("SELECT * FROM videos") suspend fun allVideos(): List<Video>
    @Query("SELECT * FROM phrases") suspend fun allPhrases(): List<Phrase>
    @Query("SELECT * FROM cards") suspend fun allCards(): List<Card>
    @Query("SELECT * FROM review_logs") suspend fun allReviewLogs(): List<ReviewLog>
    @Query("SELECT * FROM activity_days") suspend fun allActivityDays(): List<ActivityDay>

    @Upsert suspend fun upsertReviewLogs(items: List<ReviewLog>)
    @Upsert suspend fun upsertActivityDays(items: List<ActivityDay>)
}
