# Babilon

App Android personal para aprender idiomas con videos de YouTube: ver, entender con ayuda, guardar frases y repasarlas con repetición espaciada.

Las decisiones del proyecto están en [`docs/brief.md`](docs/brief.md).

## Instalar en el teléfono o la tablet

1. Cada push a `main` o a una rama `claude/...` compila la app en GitHub Actions.
2. La última versión queda en la página de *Releases* del repositorio, con el nombre **ultima-version**. Descarga `Babilon.apk` desde el teléfono (con la sesión de GitHub iniciada, porque el repositorio es privado).
3. Ábrelo. La primera vez Android pedirá permiso para instalar apps de esa fuente (el navegador o el gestor de archivos).
4. Las versiones nuevas se instalan encima y conservan tus datos, porque todas se firman con la misma clave.

## Uso diario

- **Añadir videos:** en la app de YouTube, *Compartir → Babilon*. También puedes pegar un enlace en *Videos → Añadir video*.
- **Ver:** la transcripción sigue al video. Toca una línea para ir a ese momento, ver su traducción y tocar palabras sueltas. Usa *Guardar frase* para guardarla.
- **Sin subtítulos:** carga un archivo `.srt` o `.vtt` desde el menú ⋮, o usa *Guardar este momento* y escribe la frase a mano.
- **Repasar:** la pestaña *Repaso* te muestra las frases que tocan hoy, con el audio original. Las tarjetas "Decirlo" (español → idioma) se activan por idioma en *Ajustes*.
- **Teléfono y tablet:** configura Google Drive una vez siguiendo [`docs/configuracion-drive.md`](docs/configuracion-drive.md).

## Desarrollo

- Kotlin y Jetpack Compose, Room, ML Kit Translation y `android-youtube-player`.
- Pruebas: `./gradlew :app:testDebugUnitTest`
- APK: `./gradlew :app:assembleRelease` (genera `app/build/outputs/apk/release/app-release.apk`).
- Si los subtítulos de YouTube dejan de funcionar, el código a revisar está en `app/src/main/java/app/babilon/subtitles/YouTubeSubtitleFetcher.kt`.

### Sobre la clave de firma

`app/keystore/babilon.jks` está en el repositorio a propósito. La app es personal y no se publica en Play Store. Una clave fija permite instalar versiones nuevas encima de las anteriores y mantiene la huella SHA-1 que Google Drive necesita. Si algún día la app se publica, hay que crear una clave nueva y guardarla como secreto, fuera del repositorio.
