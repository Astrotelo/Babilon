package app.babilon.subtitles

import org.json.JSONArray

/** One subtitle line. */
data class Cue(val startMs: Long, val endMs: Long, val text: String)

object CueCodec {
    fun encode(cues: List<Cue>): String {
        val array = JSONArray()
        cues.forEach { array.put(JSONArray().put(it.startMs).put(it.endMs).put(it.text)) }
        return array.toString()
    }

    fun decode(json: String): List<Cue> {
        val array = JSONArray(json)
        return (0 until array.length()).map {
            val row = array.getJSONArray(it)
            Cue(row.getLong(0), row.getLong(1), row.getString(2))
        }
    }

    /** Index of the cue playing at [positionMs], or the last one that started before it. */
    fun activeIndex(cues: List<Cue>, positionMs: Long): Int {
        var lo = 0
        var hi = cues.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (cues[mid].startMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}
