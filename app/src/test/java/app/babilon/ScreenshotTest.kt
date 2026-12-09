package app.babilon

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.babilon.data.Language
import app.babilon.data.Phrase
import app.babilon.data.SubtitleTrack
import app.babilon.data.Video
import app.babilon.subtitles.Cue
import app.babilon.subtitles.CueCodec
import app.babilon.ui.BabilonRoot
import app.babilon.ui.BabilonTheme
import app.babilon.ui.PlayerScreen
import app.babilon.ui.ReviewScreen
import app.babilon.ui.SettingsScreen
import app.babilon.ui.VideosScreen
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Renders screens to PNG files for a visual check; it asserts nothing.
 * Runs only with `./gradlew testDebugUnitTest -Pscreenshots=true`; output in app/build/screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun seed() {
        assumeTrue(System.getProperty("screenshots") == "true")
        val app = ApplicationProvider.getApplicationContext<BabilonApp>()
        val dao = app.repository.dao
        runBlocking {
            app.repository.ensureDefaults()
            dao.upsertVideos(
                listOf(
                    Video("1", "aaaaaaaaaaa", Language.ITALIAN.code, "Easy Italian 1: Cosa mangiano gli italiani a colazione?", 1, false, 125_000, 1),
                    Video("2", "bbbbbbbbbbb", Language.ENGLISH.code, "How to sound more natural in English conversations", 2, false, 0, 2),
                    Video("3", "ccccccccccc", Language.ITALIAN.code, "Italiano per principianti: al mercato", 3, true, 0, 3),
                )
            )
            val cues = listOf(
                Cue(118_000, 121_000, "Buongiorno a tutti e benvenuti!"),
                Cue(121_000, 124_500, "Oggi siamo a Roma, in un bar del centro."),
                Cue(124_500, 128_000, "Chiediamo alle persone cosa mangiano a colazione."),
                Cue(128_000, 131_000, "Di solito prendo un cappuccino e un cornetto."),
                Cue(131_000, 134_000, "Io invece preferisco un caffè al banco."),
                Cue(134_000, 137_500, "E lei? Cosa mangia la mattina?"),
            )
            dao.upsertSubtitles(listOf(SubtitleTrack("1", SubtitleTrack.SOURCE_YOUTUBE, "Italiano", CueCodec.encode(cues), 1)))
            dao.upsertPhrases(listOf(Phrase("p", "1", "aaaaaaaaaaa", "it", "Di solito prendo un cappuccino e un cornetto.", "Normalmente tomo un capuchino y un cruasán.", 128_000, 131_000, 1, 1)))
            app.repository.markActiveToday()
        }
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        // Room answers on background threads and some screens animate forever, so the clock is
        // driven by hand instead of waiting for the UI to become idle.
        compose.mainClock.autoAdvance = false
        compose.setContent { BabilonTheme { Surface { content() } } }
        repeat(20) {
            Thread.sleep(50)
            ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeBy(100)
        }
        // Draw the window directly: captureToImage() waits for an idle UI, which never comes here.
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home_phone() = shot("1-inicio-telefono") { BabilonRoot(null) {} }

    @Config(qualifiers = TABLET)
    @Test fun home_tablet() = shot("2-inicio-tablet") { BabilonRoot(null) {} }

    @Test fun videos() = shot("3-videos") { VideosScreen(null, {}, {}) }
    @Test fun review_empty() = shot("4-repaso") { ReviewScreen {} }
    @Test fun settings() = shot("5-ajustes") { SettingsScreen() }
    @Test fun player_phone() = shot("6-video-telefono") { PlayerScreen("1") {} }

    @Config(qualifiers = TABLET)
    @Test fun player_tablet() = shot("7-video-tablet") { PlayerScreen("1") {} }
}

private const val PHONE = "w411dp-h891dp-xxhdpi"
private const val TABLET = "w1280dp-h800dp-land-xhdpi"
