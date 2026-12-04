# VoiceFlow Diary — Android

Diario personal nativo para Android, escrito en Kotlin y Jetpack Compose. Guarda entradas con texto, fotos y audio; Gemini las analiza, transcribe notas de voz, responde consultas sobre los recuerdos y ofrece un asistente de voz con acciones controladas.

> Aunque el directorio se llama `agentic-flutter-vertex`, este repositorio es un proyecto Android/Gradle nativo, no Flutter.

## Funcionalidades y conceptos

- Entradas locales con título, texto, fecha, fotos y nota de voz.
- Análisis multimodal con Gemini: sentimiento, de 2 a 5 etiquetas y resumen para textos de 300 caracteres o más.
- Transcripción de audios de hasta 15 MB y análisis de hasta 3 imágenes de menos de 5 MB por entrada.
- Búsqueda local y una vista de recuerdos generada con A2UI.
- Asistente Gemini Live en español: puede crear y resumir entradas, solicitar confirmación antes de borrar, cambiar el color y abrir recuerdos.

```text
UI Compose → ViewModel → repositorio → Room (diary_native.db)
                       └→ Firebase AI Logic → Agent Platform Gemini API → Gemini
```

| Componente | Responsabilidad |
| --- | --- |
| Jetpack Compose | UI, navegación y permisos. |
| MVVM | Separa la interfaz, estado y operaciones de datos. |
| Room | Guarda el diario y rutas de medios localmente; no hay sincronización cloud. |
| Firebase AI Logic | SDK cliente para llamar a Gemini desde Android. |
| Agent Platform Gemini API | Proveedor de Google Cloud, antes Vertex AI en Firebase. El código usa `us-central1`. |
| Firebase App Check | Protege llamadas de IA: debug durante desarrollo y Play Integrity en producción. |

El código configura `gemini-2.5-flash` para análisis, texto y transcripción, y `gemini-live-2.5-flash-native-audio` para voz en tiempo real.

## Datos y privacidad

Room almacena las entradas y las rutas de archivos en el dispositivo. La app no implementa Firebase Authentication, Cloud Firestore ni Cloud Storage. Cuando se pide una función de IA, se envían a Gemini el título y texto de la entrada, las imágenes permitidas o el audio a transcribir; Gemini Live transmite audio. Informa de ello a las personas usuarias y define una política de privacidad antes de publicar.

## Requisitos

- Android Studio actualizado, Android SDK 37.1 y JDK 17.
- Dispositivo o emulador con Google Play services.
- `minSdk` 24, `targetSdk` 36 y el `applicationId` actual `com.example.example`.
- Una cuenta de Google capaz de crear proyectos Firebase/Google Cloud. Agent Platform Gemini API requiere facturación habilitada.

## Configurar recursos propios de Firebase y Google Cloud

No uses el archivo de configuración de otra persona. `app/google-services.json` está en `.gitignore`: cada implementación debe generar y colocar su propio archivo para conectarse a sus propios recursos, facturación y App Check.

### 1. Crear el proyecto y habilitar Gemini

1. Entra a la [consola de Firebase](https://console.firebase.google.com/) con tu cuenta de Google y elige **Add project**.
2. Asigna un nombre y termina el asistente. Firebase creará un proyecto de Google Cloud asociado; también puedes usar **Add Firebase to Google Cloud project** para uno existente.
3. En Google Cloud, activa la facturación del proyecto. Agent Platform Gemini API la necesita.
4. En Firebase ve a **AI Services → AI Logic → Get started**. Elige **Agent Platform Gemini API** (anteriormente Vertex AI) y completa el flujo para habilitar sus APIs y recursos.
5. Conserva la región `us-central1`, que usa el código mediante `GenerativeBackend.agentPlatform("us-central1")`, o cambia ese valor en `DiaryAiService.kt`, `A2uiRepository.kt` y `LiveVoiceViewModel.kt` a una región admitida que hayas configurado.

La [guía oficial de Firebase AI Logic](https://firebase.google.com/docs/ai-logic/get-started?api=vertex) explica el flujo y el requisito de facturación del proveedor Agent Platform.

### 2. Obtener tu propio `google-services.json`

Este archivo vincula la build Android con **tu** app registrada en **tu** proyecto Firebase. No se crea a mano y no se obtiene desde Google Cloud Console: se descarga desde Firebase Console.

1. Abre tu proyecto en Firebase Console y pulsa el icono Android o **Project settings → General → Your apps → Add app → Android**.
2. En **Android package name**, escribe exactamente el valor de `applicationId` de `app/build.gradle.kts`. En este repositorio, sin cambios, es `com.example.example`.
3. Opcionalmente añade un apodo de la aplicación. Registra la app.
4. En la pantalla siguiente pulsa **Download `google-services.json`**. Si ya registraste la app, abre **Project settings → General**, localízala en **Your apps** y pulsa de nuevo **Download `google-services.json`**.
5. Guarda el archivo con ese nombre exacto, sin sufijos como `(1)`, en esta ruta del repositorio:

   ```text
   app/google-services.json
   ```

6. En Android Studio ejecuta **Sync Project with Gradle Files** o compila la app. El plugin `com.google.gms.google-services`, ya declarado en este proyecto, leerá el archivo e inyectará la configuración en la build.

Antes de compilar, verifica dos cosas: el JSON está en `app/`, no en la raíz del repositorio; y su cliente `package_name` coincide carácter por carácter con `applicationId`. Si cambias de proyecto Firebase, descarga otro archivo y reemplaza el anterior.

El archivo contiene identificadores de configuración, no una clave privada, pero no debe versionarse: evita mezclar entornos o publicar datos de proyecto por accidente. La [documentación oficial de Firebase para Android](https://firebase.google.com/docs/android/setup) describe este registro y la ubicación del archivo.

### Usar un identificador de paquete propio

Para distribuir la app con una identidad propia, por ejemplo `ec.tudominio.voiceflow`, hazlo **antes** de registrar la aplicación en Firebase:

1. Cambia `namespace` y `applicationId` en `app/build.gradle.kts`.
2. Mueve el código Kotlin de `com/example/example` a tu paquete y actualiza las declaraciones `package` e imports.
3. Registra ese mismo identificador en Firebase y descarga un JSON nuevo siguiendo la sección anterior.

El package name de una app Android ya registrada en Firebase no se puede modificar; se debe registrar una nueva aplicación para el nuevo valor.

### 3. Configurar App Check en desarrollo

La build debug instala `DebugAppCheckProviderFactory`. Para permitirla en tu proyecto:

1. Coloca tu `google-services.json` y ejecuta la app una vez.
2. Busca en Logcat el mensaje de `DebugAppCheckProvider` y copia el token de depuración.
3. En Firebase abre **Security → App Check → Apps**, busca tu app y usa **Manage debug tokens** para registrar ese token.
4. Prueba el análisis de una entrada o el asistente de voz.

No subas tokens debug ni distribuyas una build debug. La [guía del proveedor debug](https://firebase.google.com/docs/app-check/android/debug-provider) detalla cómo obtener y revocar estos tokens.

### 4. Preparar producción

1. Crea o selecciona la aplicación en Google Play Console.
2. En **Release → App integrity**, enlaza el proyecto Google Cloud y habilita Play Integrity.
3. Registra Play Integrity como proveedor de tu app en Firebase App Check.
4. Prueba con una pista interna antes de aplicar enforcement de App Check para IA.
5. Configura una firma release propia: actualmente el bloque `release` usa la firma debug como marcador de posición y no debe publicarse así.

Sigue la [configuración oficial de Play Integrity](https://firebase.google.com/docs/app-check/android/play-integrity-provider) para los requisitos completos.

## Compilación

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Antes de crear una distribución, configura su keystore y firma de producción. Después:

```bash
./gradlew :app:assembleRelease
```

## Estructura

```text
feature/diary/  Room, repositorio, Firebase AI, estados, ViewModel y UI Compose
feature/a2ui/   generación y pantalla de recuerdos con A2UI
feature/live/   Gemini Live, funciones de voz y confirmaciones
```

## Diagnóstico rápido

| Síntoma | Comprobación |
| --- | --- |
| Error de Firebase o paquete no encontrado | Confirma `app/google-services.json` y que el `package_name` coincide con `applicationId`. |
| `App Check token rejected` | Registra el token debug o completa Play Integrity. |
| Error de modelo, región o permisos | Repite el flujo de AI Logic, revisa facturación y la región `us-central1`. |
| El asistente de voz no empieza | Acepta el permiso de micrófono, comprueba Internet y App Check. |
