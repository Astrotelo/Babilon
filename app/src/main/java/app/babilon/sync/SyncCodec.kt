package app.babilon.sync

import app.babilon.data.ActivityDay
import app.babilon.data.Card
import app.babilon.data.LanguageSettings
import app.babilon.data.Phrase
import app.babilon.data.ReviewLog
import app.babilon.data.SubtitleTrack
import app.babilon.data.Video
import org.json.JSONArray
import org.json.JSONObject

/** Everything that travels between devices (Drive) or to a backup file. */
data class Snapshot(
    val languages: List<LanguageSettings> = emptyList(),
    val videos: List<Video> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val phrases: List<Phrase> = emptyList(),
    val cards: List<Card> = emptyList(),
    val reviewLogs: List<ReviewLog> = emptyList(),
    val activityDays: List<ActivityDay> = emptyList(),
)

object SyncCodec {
    const val FORMAT_VERSION = 1

    /**
     * Rows of [incoming] that should be written locally: new ones, and ones changed later than the
     * local copy. Ties keep the local row. This is the whole conflict rule: last change wins.
     */
    fun <T> newer(local: List<T>, incoming: List<T>, key: (T) -> String, updatedAt: (T) -> Long): List<T> {
        val localByKey = local.associateBy(key)
        return incoming.filter { row ->
            val existing = localByKey[key(row)]
            existing == null || updatedAt(row) > updatedAt(existing)
        }
    }

    fun encode(s: Snapshot): String = JSONObject()
        .put("format", FORMAT_VERSION)
        .put("languages", JSONArray(s.languages.map {
            JSONObject().put("code", it.code).put("enabled", it.enabled).put("reverseCards", it.reverseCards).put("updatedAt", it.updatedAt)
        }))
        .put("videos", JSONArray(s.videos.map {
            JSONObject().put("id", it.id).put("youtubeId", it.youtubeId).put("language", it.language).put("title", it.title)
                .put("addedAt", it.addedAt).put("watched", it.watched).put("lastPositionMs", it.lastPositionMs)
                .put("updatedAt", it.updatedAt).put("deleted", it.deleted)
        }))
        .put("subtitles", JSONArray(s.subtitles.map {
            JSONObject().put("videoId", it.videoId).put("source", it.source).put("label", it.label)
                .put("cuesJson", it.cuesJson).put("updatedAt", it.updatedAt)
        }))
        .put("phrases", JSONArray(s.phrases.map {
            JSONObject().put("id", it.id).put("videoId", it.videoId).put("youtubeId", it.youtubeId).put("language", it.language)
                .put("text", it.text).put("translation", it.translation).put("startMs", it.startMs).put("endMs", it.endMs)
                .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
        }))
        .put("cards", JSONArray(s.cards.map {
            JSONObject().put("id", it.id).put("phraseId", it.phraseId).put("direction", it.direction).put("due", it.due)
                .put("stability", it.stability).put("difficulty", it.difficulty).put("reps", it.reps).put("lapses", it.lapses)
                .put("lastReview", it.lastReview).put("updatedAt", it.updatedAt).put("deleted", it.deleted)
        }))
        .put("reviewLogs", JSONArray(s.reviewLogs.map {
            JSONObject().put("id", it.id).put("cardId", it.cardId).put("rating", it.rating).put("wasNew", it.wasNew)
                .put("reviewedAt", it.reviewedAt).put("updatedAt", it.updatedAt)
        }))
        .put("activityDays", JSONArray(s.activityDays.map { JSONObject().put("date", it.date).put("updatedAt", it.updatedAt) }))
        .toString()

    fun decode(json: String): Snapshot {
        val o = JSONObject(json)
        val format = o.optInt("format", 0)
        require(format in 1..FORMAT_VERSION) { "Formato de archivo no reconocido ($format)" }
        return Snapshot(
            languages = o.objects("languages").map {
                LanguageSettings(it.getString("code"), it.getBoolean("enabled"), it.getBoolean("reverseCards"), it.getLong("updatedAt"))
            },
            videos = o.objects("videos").map {
                Video(
                    it.getString("id"), it.getString("youtubeId"), it.getString("language"), it.getString("title"),
                    it.getLong("addedAt"), it.optBoolean("watched"), it.optLong("lastPositionMs"),
                    it.getLong("updatedAt"), it.optBoolean("deleted"),
                )
            },
            subtitles = o.objects("subtitles").map {
                SubtitleTrack(it.getString("videoId"), it.getString("source"), it.optString("label"), it.getString("cuesJson"), it.getLong("updatedAt"))
            },
            phrases = o.objects("phrases").map {
                Phrase(
                    it.getString("id"), it.getString("videoId"), it.getString("youtubeId"), it.getString("language"),
                    it.getString("text"), it.optString("translation"), it.getLong("startMs"), it.getLong("endMs"),
                    it.getLong("createdAt"), it.getLong("updatedAt"), it.optBoolean("deleted"),
                )
            },
            cards = o.objects("cards").map {
                Card(
                    it.getString("id"), it.getString("phraseId"), it.getInt("direction"), it.getLong("due"),
                    it.optDouble("stability", 0.0), it.optDouble("difficulty", 0.0), it.optInt("reps"), it.optInt("lapses"),
                    it.optLong("lastReview"), it.getLong("updatedAt"), it.optBoolean("deleted"),
                )
            },
            reviewLogs = o.objects("reviewLogs").map {
                ReviewLog(it.getString("id"), it.getString("cardId"), it.getInt("rating"), it.optBoolean("wasNew"), it.getLong("reviewedAt"), it.getLong("updatedAt"))
            },
            activityDays = o.objects("activityDays").map { ActivityDay(it.getString("date"), it.getLong("updatedAt")) },
        )
    }

    private fun JSONObject.objects(name: String): List<JSONObject> {
        val array = optJSONArray(name) ?: return emptyList()
        return (0 until array.length()).map { array.getJSONObject(it) }
    }
}
