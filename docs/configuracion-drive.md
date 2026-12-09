# Configurar la sincronización con Google Drive

La app guarda tus datos en una carpeta privada de tu Google Drive (`appDataFolder`). No la ves en Drive y solo Babilon puede leerla. Para que Google permita a la app pedir ese acceso, hay que registrarla **una sola vez** en Google Cloud. Son unos 10 minutos y es gratis.

Mientras no lo hagas, la app funciona igual. Solo el botón "Conectar Google Drive" dará error, y puedes usar **Exportar e Importar** como respaldo.

## Datos que vas a necesitar

| Dato | Valor |
|---|---|
| Nombre del paquete | `app.babilon` |
| Huella SHA-1 del certificado | `36:6E:C0:0E:27:12:B2:44:14:BA:2D:F4:96:D7:5C:B3:52:98:34:C7` |

La huella es la de la clave con la que GitHub Actions firma el APK (`app/keystore/babilon.jks`). No cambia entre versiones.

## Pasos

1. Entra a **console.cloud.google.com** con tu cuenta de Google y crea un proyecto nuevo, por ejemplo "Babilon".
2. **Activa la API de Drive:** menú *APIs y servicios → Biblioteca*, busca "Google Drive API" y pulsa *Habilitar*.
3. **Pantalla de consentimiento de OAuth:** en *APIs y servicios → Pantalla de consentimiento de OAuth* (puede aparecer como *Google Auth Platform*):
   - Tipo de usuario: **Externo**.
   - Nombre de la app: Babilon. Correo de asistencia: el tuyo.
   - En *Público* o *Usuarios de prueba*, **agrega tu propio correo de Google** como usuario de prueba.
   - En *Acceso a los datos* (o *Permisos*), agrega el permiso `.../auth/drive.appdata`.
4. **Credencial de Android:** en *APIs y servicios → Credenciales → Crear credenciales → ID de cliente de OAuth*:
   - Tipo de aplicación: **Android**.
   - Nombre del paquete: `app.babilon`.
   - Huella SHA-1: la de la tabla de arriba.
   - No hace falta copiar ningún dato de vuelta a la app: Google reconoce la app por el paquete y la huella.
5. En el teléfono, abre Babilon → **Ajustes → Conectar Google Drive**, elige tu cuenta y acepta. Repite lo mismo en la tablet.

## Si algo falla

- **"DEVELOPER_ERROR" o código 10:** el paquete o la huella SHA-1 no coinciden con la credencial del paso 4. Revisa que estén copiados exactamente.
- **"Acceso bloqueado" o "app no verificada":** tu correo no está en *Usuarios de prueba* (paso 3). En la advertencia de "app no verificada", toca *Continuar*: es tu propia app.
- **Te pide reconectar cada cierto tiempo:** las apps en modo *Prueba* pueden caducar el permiso a los pocos días. Para evitarlo, en la pantalla de consentimiento pulsa *Publicar app*. Si Google pide una verificación que no quieres hacer, déjala en *Prueba* y reconecta cuando lo pida desde Ajustes.

## Cómo funciona la sincronización

- Se sincroniza al **abrir** y al **salir** de la app, y con el botón "Sincronizar ahora".
- Primero descarga el archivo de Drive, lo combina con los datos del dispositivo y sube el resultado.
- Al combinar, para cada frase, tarjeta o video **gana el cambio más reciente**. Lo borrado se marca como borrado en vez de desaparecer, para que el borrado también llegue al otro dispositivo.
- Los subtítulos que la app obtiene de YouTube no se suben (cada dispositivo los vuelve a obtener). Los que cargaste desde un archivo `.srt` o `.vtt` sí se suben.
