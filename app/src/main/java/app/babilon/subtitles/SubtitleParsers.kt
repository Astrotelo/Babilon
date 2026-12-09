package app.babilon.subtitles

import org.json.JSONObject

object SubtitleParsers {

    private val timeLine = Regex(
        """(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})\s*-->\s*(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})"""
    )
    private val tags = Regex("""<[^>]+>|\{\\[^}]*\}""")

    /** Parses SRT or WebVTT text. Cue numbers, headers, notes and styling are ignored. */
    fun parseSrtOrVtt(content: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        val blocks = content.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n').split(Regex("\n\\s*\n"))
        for (block in blocks) {
            val lines = block.lines()
            val timeIndex = lines.indexOfFirst { timeLine.containsMatchIn(it) }
            if (timeIndex < 0) continue
            val m = timeLine.find(lines[timeIndex]) ?: continue
            val g = m.groupValues
            val start = toMs(g[1], g[2], g[3], g[4])
            val end = toMs(g[5], g[6], g[7], g[8])
            val text = clean(lines.drop(timeIndex + 1).joinToString(" "))
            if (text.isNotEmpty()) cues += Cue(start, end, text)
        }
        return normalize(cues)
    }

    /** YouTube's json3 caption format. */
    fun parseJson3(content: String): List<Cue> {
        val events = JSONObject(content).optJSONArray("events") ?: return emptyList()
        val cues = mutableListOf<Cue>()
        for (i in 0 until events.length()) {
            val e = events.getJSONObject(i)
            val segs = e.optJSONArray("segs") ?: continue
            val text = buildString {
                for (j in 0 until segs.length()) append(segs.getJSONObject(j).optString("utf8"))
            }.let(::clean)
            if (text.isEmpty()) continue
            val start = e.optLong("tStartMs")
            val end = start + e.optLong("dDurationMs", 2000)
            cues += Cue(start, end, text)
        }
        return normalize(cues)
    }

    /** YouTube's XML caption formats: `<text start dur>` (seconds) and srv3 `<p t d>` (ms). */
    fun parseTimedTextXml(content: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        Regex("""<text\s+start="([\d.]+)"(?:\s+dur="([\d.]+)")?[^>]*>(.*?)</text>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(content).forEach { m ->
                val start = (m.groupValues[1].toDouble() * 1000).toLong()
                val dur = m.groupValues[2].toDoubleOrNull()?.times(1000)?.toLong() ?: 2000
                val text = clean(decodeEntities(m.groupValues[3]))
                if (text.isNotEmpty()) cues += Cue(start, start + dur, text)
            }
        if (cues.isEmpty()) {
            Regex("""<p\s+t="(\d+)"(?:\s+d="(\d+)")?[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(content).forEach { m ->
                    val start = m.groupValues[1].toLong()
                    val dur = m.groupValues[2].toLongOrNull() ?: 2000
                    val text = clean(decodeEntities(m.groupValues[3]))
                    if (text.isNotEmpty()) cues += Cue(start, start + dur, text)
                }
        }
        return normalize(cues)
    }

    /** Detects the format from the content. */
    fun parseAny(content: String): List<Cue> {
        val trimmed = content.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            trimmed.startsWith("{") -> parseJson3(trimmed)
            trimmed.startsWith("<") -> parseTimedTextXml(trimmed)
            else -> parseSrtOrVtt(trimmed)
        }
    }

    private fun toMs(h: String, m: String, s: String, frac: String): Long {
        val ms = frac.padEnd(3, '0').take(3).toLong()
        return ((h.ifEmpty { "0" }.toLong() * 60 + m.toLong()) * 60 + s.toLong()) * 1000 + ms
    }

    private fun clean(text: String): String =
        decodeEntities(tags.replace(text, "")).replace('\n', ' ').replace(Regex("\\s+"), " ").trim()

    private fun decodeEntities(text: String): String = text
        .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { it.groupValues[1].toInt(16).toChar().toString() }
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&nbsp;", " ").replace("&amp;", "&")

    /**
     * Sorts cues, merges consecutive duplicates (common in auto-generated captions)
     * and trims each cue so it ends no later than the next one starts.
     */
    internal fun normalize(cues: List<Cue>): List<Cue> {
        val sorted = cues.sortedBy { it.startMs }
        val merged = mutableListOf<Cue>()
        for (cue in sorted) {
            val last = merged.lastOrNull()
            if (last != null && last.text == cue.text) {
                merged[merged.lastIndex] = last.copy(endMs = maxOf(last.endMs, cue.endMs))
            } else {
                merged += cue
            }
        }
        return merged.mapIndexed { i, cue ->
            val next = merged.getOrNull(i + 1)
            if (next != null && cue.endMs > next.startMs && next.startMs > cue.startMs) cue.copy(endMs = next.startMs) else cue
        }
    }
}
