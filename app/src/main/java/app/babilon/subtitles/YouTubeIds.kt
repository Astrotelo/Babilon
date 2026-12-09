package app.babilon.subtitles

object YouTubeIds {
    private val idPattern = Regex("^[A-Za-z0-9_-]{11}$")
    private val patterns = listOf(
        Regex("""youtu\.be/([A-Za-z0-9_-]{11})"""),
        Regex("""[?&]v=([A-Za-z0-9_-]{11})"""),
        Regex("""youtube(?:-nocookie)?\.com/(?:shorts|embed|live|v)/([A-Za-z0-9_-]{11})"""),
    )

    /** Extracts the 11-character video id from a URL, shared text or a bare id. */
    fun extract(text: String): String? {
        val trimmed = text.trim()
        if (idPattern.matches(trimmed)) return trimmed
        return patterns.firstNotNullOfOrNull { it.find(trimmed)?.groupValues?.get(1) }
    }
}
