[English](README.md) | [Español](README.es.md)

# CowSynthBass

**Sintetizador de bajo monofónico** nativo para Android con caja de ritmos integrada, impulsado por **Kotlin**, **Jetpack Compose** y un motor de audio de baja latencia en **C++17 / Oboe**.

## Características
- **Motor de síntesis C++17 / Oboe**: Audio en tiempo real de baja latencia mediante `com.google.oboe:oboe` (`arm64-v8a`, `armeabi-v7a`, `x86_64`).
- **Oscilador y suboscilador**: Forma de onda principal seleccionable (`Saw`, `Square`, `Triangle`, `Sine`), suboscilador (`Sine`/`Square`, `-1` o `-2` octavas) con control de nivel y *portamento glide*.
- **Filtro, drive y modulación**: Filtro resonante (`Cutoff`, `Resonance`, cantidad de envolvente), `Drive`, doble envolvente ADSR (amplificador y filtro) y LFO (destino `Filter`, `Pitch` o `Amp`).
- **Teclado de bajo tocable**: Deslizamiento *legato* multitáctil con pila de notas sostenidas segura entre octavas, *slide/glissando*, pantalla completa inmersiva fija y exclusión de gestos del sistema.
- **Acompañamiento de batería integrado**: 4 kits de batería distintos (`P-Funk`, `Ghost`, `Disco`, `Break`) con `Kick`, `Snare`, `ClosedHat` y `OpenHat` y control de volumen dedicado.
- **Comprobador de actualizaciones en la app**: Comprueba si hay versiones más recientes directamente desde la aplicación.

## Descargas y plataformas compatibles
- **Última versión**: [`v2.2.0`](https://github.com/OmgItsThecow/CowSynthBass/releases/latest) (`versionCode 13`)
- **Artefacto**: `CowSynthBass-v*.apk` (Android 8.0 / API 26+, SDK destino 35)

## Compilar desde el código fuente

Requiere **JDK 17**, **Gradle 8.9**, **Android SDK 35**, **NDK 26.3.11579264** y **CMake 3.22.1** (según `.github/workflows/release.yml`).

```bash
git clone https://github.com/OmgItsThecow/CowSynthBass.git
cd CowSynthBass
gradle :app:assembleDebug --no-daemon
```

Las versiones automatizadas se activan al hacer *push* de una etiqueta `v*` y adjuntan el archivo `CowSynthBass-<tag>.apk` (firmado si los secretos del *keystore* están configurados) a GitHub Releases.

## Parte de Cow Music Suite
Explora el resto de la suite en [omgitsthecow.github.io](https://omgitsthecow.github.io).
