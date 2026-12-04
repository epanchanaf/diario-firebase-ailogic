# VoiceFlow Diary — Android

Aplicación Android nativa escrita en Kotlin y Jetpack Compose.

## Arquitectura

La aplicación usa MVVM por funcionalidad:

```text
feature/diary/
  data/       Room, repositorio, modelo y servicio de Firebase AI
  state/      estados inmutables de UI
  viewmodel/  coordinación de estado y operaciones
  ui/         pantallas y componentes de Compose
feature/a2ui/
  data/       acceso a Firebase AI para recuerdos
  state/      estado inmutable de la consulta
  viewmodel/  coordinación de la generación
  ui/         pantalla Compose de A2UI
```

## Requisitos

- Android Studio compatible con AGP 9.5.1.
- Android SDK 37.1.
- JDK 17.
- Un proyecto Firebase configurado para `com.example.example`, Gemini y App Check.

## Compilación

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

En depuración, registra en Firebase el token de App Check que emite el proveedor de depuración si el proyecto lo exige. Antes de distribuir una versión, configura Play Integrity y verifica la migración de datos si corresponde.
