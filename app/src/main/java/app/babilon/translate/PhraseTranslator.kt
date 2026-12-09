package app.babilon.translate

import app.babilon.data.Language
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** On-device translation into Spanish with ML Kit. The first use of a language downloads its model (~30 MB). */
class PhraseTranslator {
    private val translators = mutableMapOf<Language, Translator>()
    private val ready = mutableSetOf<Language>()
    private val cache = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 500
    }
    private val mutex = Mutex()

    suspend fun translate(language: Language, text: String): String {
        val key = "${language.code}|$text"
        mutex.withLock { cache[key] }?.let { return it }
        val translator = mutex.withLock {
            translators.getOrPut(language) {
                Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(language.mlKitCode)
                        .setTargetLanguage(Language.NATIVE_ML_KIT_CODE)
                        .build()
                )
            }
        }
        if (language !in ready) {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            ready += language
        }
        val result = translator.translate(text).await()
        mutex.withLock { cache[key] = result }
        return result
    }
}
