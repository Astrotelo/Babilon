package app.babilon.data

import com.google.mlkit.nl.translate.TranslateLanguage

/** Languages the app supports. Spanish is the user's native language and the translation target. */
enum class Language(val code: String, val displayName: String, val mlKitCode: String) {
    ENGLISH("en", "Inglés", TranslateLanguage.ENGLISH),
    ITALIAN("it", "Italiano", TranslateLanguage.ITALIAN),
    PORTUGUESE("pt", "Portugués", TranslateLanguage.PORTUGUESE),
    GERMAN("de", "Alemán", TranslateLanguage.GERMAN),
    JAPANESE("ja", "Japonés", TranslateLanguage.JAPANESE),
    KOREAN("ko", "Coreano", TranslateLanguage.KOREAN);

    /** Japanese and Korean subtitles are not split into words by spaces in a useful way yet. */
    val splitsWordsBySpaces: Boolean get() = this != JAPANESE

    companion object {
        const val NATIVE_ML_KIT_CODE = TranslateLanguage.SPANISH
        fun fromCode(code: String): Language? = entries.firstOrNull { it.code == code }
    }
}
