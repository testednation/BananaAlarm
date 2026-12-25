<p align="left"><img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="96" alt="BananaAlarm icon"></p>

# Banana Alarm

An Android alarm clock app (Kotlin, Jetpack Compose) with a gentle 10-second natural-sound wake-up, 26+ animal and weather soundscapes, custom music ringtones, quick alarms, weather-adaptive smart snooze and volume, offline Zmanim (Jewish prayer times), and an ambient display mode. The in-app name is Shachar.

## Features

- Alarms with editor and quick-alarm sheets, boot receiver, and a full-screen active-alarm overlay.
- Natural sound engine plus custom ringtones; weather-aware wake-up volume (Open-Meteo) and battery-saver policy.
- Zmanim screen with offline calculation and caching, plus Hebcal/MyZmanim API data; location picker.
- Sounds & weather screen, nightlight screen, and ambient display mode.
- Optional `backend-proxy/` Node server (see its README).

## Build

Android app (minSdk 24, targetSdk 36) built with Gradle (Kotlin DSL, version catalog in `gradle/libs.versions.toml`). Open the project in Android Studio and build/run the `app` module; unit and Robolectric tests are under `app/src/test/`. Note: no `gradlew` wrapper script is committed, so use Android Studio's Gradle or a local Gradle install. See `.env.example` for environment variables.

**Mirrors:** [GitHub](https://github.com/testednation/BananaAlarm) · [GitLab](https://gitlab.com/ibay770/bananaalarm) · [GitFlic](https://gitflic.ru/project/ibay770/bananaalarm)
