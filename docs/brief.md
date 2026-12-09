# Babilon: brief de la versión 1

App Android personal para aprender idiomas con contenido real de YouTube: ver, entender con ayuda, guardar frases y repasarlas con repetición espaciada.

## Para quién

Un solo usuario (el dueño del repo). No se publica en Play Store. Se instala como `.apk` compilado por GitHub Actions.

## Idiomas y ritmo

- 10 a 20 minutos al día.
- Idiomas en secuencia, no en paralelo:
  - **Inglés (nivel B2):** mantenimiento diario, de 5 a 10 minutos.
  - **Un idioma nuevo en foco:** primero **italiano**. Después vienen portugués, alemán, japonés y coreano, en un orden por decidir.
- El idioma de la interfaz y de las traducciones es el **español**.

## Método

Input comprensible, que es como el usuario aprendió inglés: películas con subtítulos y videojuegos.

1. **Ver o escuchar** un video corto en el idioma.
2. **Entenderlo con ayuda:** transcripción sincronizada y traducción al tocar una frase o una palabra.
3. **Guardar frases** con su fragmento exacto del video.
4. **Repasar** las frases con repetición espaciada (FSRS), escuchando el audio original.

Para empezar un idioma desde cero se usan canales de YouTube para principiantes (por ejemplo, la red Easy Languages o canales de input comprensible). El módulo de alfabetos (kana y hangul) se construye cuando llegue el japonés o el coreano, no en la versión 1.

## Funciones de la versión 1

### Videos
- Recibir enlaces de YouTube con **Compartir → Babilon** desde la app de YouTube, o pegarlos a mano.
- **Lista de videos guardados por idioma**, para preparar la semana y abrir el siguiente en la sesión diaria.
- Reproductor oficial de YouTube incrustado.

### Subtítulos (estrategia combinada)
1. Obtención automática de los subtítulos del video por vía no oficial. Es frágil y puede romperse si YouTube cambia algo.
2. Si falla, se puede **cargar un archivo `.srt` o `.vtt`**.
3. Si no hay subtítulos, está el botón **"Guardar este momento"**, que guarda el tramo actual del video y deja escribir la frase a mano.

### Transcripción interactiva
- Las líneas se resaltan al ritmo del video. Al tocar una línea, el video salta a ese momento.
- Traducción de la línea y de palabras sueltas con **Google ML Kit**: gratis, en el dispositivo y sin internet una vez descargado el modelo de cada idioma.
- Botón para guardar la línea como frase. Se guardan el texto, la traducción, el video y los tiempos de inicio y fin.

### Repaso
- Algoritmo **FSRS** con los parámetros por defecto y retención objetivo del 90 %.
- **Tarjeta de comprensión:** primero se escucha el fragmento original sin texto, después se muestran el texto y la traducción, y el usuario se califica con Otra vez, Difícil, Bien o Fácil.
- **Tarjeta inversa (producción):** se ve la traducción en español y hay que decir o escribir la frase. Se **activa por idioma**: encendida para inglés y apagada para italiano al empezar.
- Sin conexión, la tarjeta se muestra solo con texto.

### Progreso
Solo tres números:
- Días usados esta semana.
- Frases guardadas.
- Frases repasadas (esta semana).

### Datos y sincronización
- Base de datos local (Room).
- **Sincronización con Google Drive** en la carpeta privada de la app (`appDataFolder`). La combinación se hace registro por registro: gana el cambio más reciente, y los borrados se marcan en vez de eliminarse.
- **Exportar e importar** un archivo JSON como respaldo manual.

### Pantallas
- Adaptada a **teléfono y tablet**. En pantallas anchas, el video va a un lado y la transcripción al otro.

## Fuera de la versión 1

| Versión | Función |
|---|---|
| 1.1 | Biblioteca de canales favoritos por idioma (API de YouTube) |
| 1.1 | Selección de palabras en idiomas sin espacios (japonés) |
| 2 | Práctica de situaciones de viaje (diálogos, pedir comida, direcciones) |
| 2 | IA (historias a tu nivel, explicaciones) con la API de Claude, si se decide pagarla |
| Por decidir | Módulo de alfabetos (hiragana, katakana, hangul) |
| Por decidir | Archivos de video propios |

## Criterio de éxito (primeras 4 semanas con italiano)

1. **Hábito:** usar la app al menos 5 días por semana. Si no se cumple, se arregla el flujo diario antes de añadir funciones.
2. **Progreso:** al final del mes, entender la idea general de un video nuevo de italiano para principiantes sin traducción.

## Decisiones técnicas

- **Lenguaje y UI:** Kotlin y Jetpack Compose (Material 3). minSdk 26, targetSdk 35.
- **Reproductor:** la librería `android-youtube-player`, que envuelve el reproductor IFrame oficial.
- **Subtítulos:** endpoint interno de YouTube (`youtubei/v1/player`) más el parser de `json3`. Respaldo con parsers propios de SRT y VTT.
- **Traducción:** ML Kit Translation, con el idioma del video hacia el español.
- **Repaso:** implementación propia de FSRS-5.
- **Base de datos:** Room. Cada registro tiene `id` (UUID), `updatedAt` y `deleted`, para poder sincronizar.
- **Drive:** Google Identity Authorization API (alcance `drive.appdata`) más la API REST de Drive v3.
- **Compilación:** GitHub Actions genera el `.apk` en cada push. Se firma con un keystore fijo guardado en el repo, para que cada versión se instale encima de la anterior y para que la huella SHA-1 que pide Google Drive no cambie.

## Supuestos

- El usuario usa un dispositivo a la vez, así que los conflictos de sincronización son raros.
- Se acepta que la obtención automática de subtítulos se rompa de vez en cuando y haya que arreglarla.
- El teléfono permite instalar `.apk` de fuentes externas.
- Para repasar con audio hace falta internet.

## Pendientes

- Orden de los idiomas después del italiano.
- Cómo marcar un idioma como "terminado" y pasar al siguiente.
- Configurar el proyecto de Google Cloud para Drive (pasos en `docs/configuracion-drive.md`).
