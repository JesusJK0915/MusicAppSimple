# MusicAppSimple

Reproductor de música local para Android — Material 3 Expressive, compilable con GitHub Actions.

## ✨ Características

- 🎵 Escanea MediaStore (canciones locales MP3, FLAC, etc.)
- 🎨 **Material 3 Expressive** — colores, tipografía, shapes 28dp
- ▶️ Reproductor con `MediaPlayer` + `MediaSession`
- 🔔 Servicio foreground + notificación MediaStyle (controles en lockscreen)
- 📱 Mini-player persistente + Panel "Now Playing" completo
- ⏯️ Controles: play/pause, anterior, siguiente, seekbar, tiempo
- 🔐 Permisos Android 13+ (`READ_MEDIA_AUDIO`)

## 🚀 Compilar con GitHub Actions (sin PC)

### 1. Crear repositorio en GitHub
1. Ve a [github.com/new](https://github.com/new)
2. Nombre: `MusicAppSimple` (o el que quieras)
3. Público o privado → **Create repository**

### 2. Subir el código
Desde tu móvil con **Termux** (o GitHub Desktop en PC):

```bash
cd /storage/emulated/0/MusicAppSimple
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/TU_USUARIO/MusicAppSimple.git
git push -u origin main
```

### 3. ¡La acción corre sola!
- Ve a la pestaña **Actions** en tu repo GitHub
- Verás el workflow "Build Debug APK" corriendo
- Espera ~3-5 minutos

### 4. Descargar el APK
1. En la corrida del workflow → click en **build**
2. En **Artifacts** → **MusicAppSimple-debug-apk**
3. Descarga → transfiere a tu móvil → instala

## 📱 Instalar en el móvil
1. Abre el `.apk` descargado
2. Permite "Instalar apps desconocidas" si pide
4. ¡Listo!

## 🛠 Estructura del proyecto

```
MusicAppSimple/
├── .github/workflows/android.yml   # GitHub Actions workflow
├── app/
│   ├── src/main/
│   │   ├── java/com/musicapp/
│   │   │   ├── MainActivity.java
│   │   │   ├── PlayerService.java
│   │   │   ├── MediaButtonReceiver.java
│   │   │   ├── MusicApp.java
│   │   │   └── Song.java
│   │   ├── res/
│   │   │   ├── layout/
│   │   │   ├── values/
│   │   │   └── drawable/
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
└── gradle/wrapper/
```

## 🔧 Compilar localmente (si tienes PC)

```bash
# Requisitos: JDK 21, Android SDK
./gradlew assembleDebug
# APK en: app/build/outputs/apk/debug/app-debug.apk
```

## 📄 Licencia
MIT — úsalo libremente. (build: gradle-wrapper.jar 43KB OK)

---

**¿Problemas?** Revisa la pestaña **Actions** en GitHub para ver logs de compilación.