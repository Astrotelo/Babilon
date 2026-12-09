package app.babilon.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Every synced table has a string id, an updatedAt timestamp and (where rows can be removed)
 * a deleted flag. Sync merges row by row: the higher updatedAt wins; deletions are tombstones.
 */

@Entity(tableName = "language_settings")
data class LanguageSettings(
    @PrimaryKey val code: String,
    val enabled: Boolean,
    val reverseCards: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "videos", indices = [Index("language"), Index("youtubeId")])
data class Video(
    @PrimaryKey val id: String,
    val youtubeId: String,
    val language: String,
    val title: String,
    val addedAt: Long,
    val watched: Boolean = false,
    val lastPositionMs: Long = 0,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/**
 * Subtitles of a video. Fetched ones are a cache and are not synced (the other device fetches
 * them again); ones loaded from a file are synced, since they can't be fetched again.
 */
@Entity(tableName = "subtitles")
data class SubtitleTrack(
    @PrimaryKey val videoId: String,
    val source: String,
    val label: String,
    val cuesJson: String,
    val updatedAt: Long,
) {
    companion object {
        const val SOURCE_YOUTUBE = "youtube"
        const val SOURCE_FILE = "file"
    }
}

@Entity(tableName = "phrases", indices = [Index("language"), Index("videoId")])
data class Phrase(
    @PrimaryKey val id: String,
    val videoId: String,
    val youtubeId: String,
    val language: String,
    val text: String,
    val translation: String,
    val startMs: Long,
    val endMs: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "cards", indices = [Index("phraseId"), Index("due")])
data class Card(
    @PrimaryKey val id: String,
    val phraseId: String,
    /** [DIRECTION_LISTEN]: hear the original and understand. [DIRECTION_PRODUCE]: Spanish → target language. */
    val direction: Int,
    val due: Long,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReview: Long = 0,
    val updatedAt: Long,
    val deleted: Boolean = false,
) {
    val isNew: Boolean get() = reps == 0

    companion object {
        const val DIRECTION_LISTEN = 0
        const val DIRECTION_PRODUCE = 1
    }
}

@Entity(tableName = "review_logs", indices = [Index("reviewedAt")])
data class ReviewLog(
    @PrimaryKey val id: String,
    val cardId: String,
    val rating: Int,
    val wasNew: Boolean,
    val reviewedAt: Long,
    val updatedAt: Long,
)

/** One row per local date ("2026-12-09") on which the app was used to study. */
@Entity(tableName = "activity_days")
data class ActivityDay(
    @PrimaryKey val date: String,
    val updatedAt: Long,
)

/** A card joined with its phrase, for the review screen. */
data class CardWithPhrase(
    @androidx.room.Embedded val card: Card,
    @androidx.room.Relation(parentColumn = "phraseId", entityColumn = "id")
    val phrase: Phrase,
)
