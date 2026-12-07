# Cinemora

Your cinema. Your library.

Cinemora is an open-source, offline-first personal movie and TV library for Android. Add your films and series, play your own video files, track what you have watched, and keep everything on your phone.

## Features
- **Library**: add, edit and delete movies. Import posters, search, and filter by genre.
- **TV shows**: series, seasons and episodes, with auto-next and automatic folder import that links episodes from file names.
- **Player**: Media3 player with resume, Picture-in-Picture, subtitles (.srt, .vtt, .ass/.ssa) with delay adjustment, and gestures for brightness, volume and seeking.
- **Watch tracking**: watched marks, unwatched and watched filters, and "Continue watching".
- **Ratings, lists, home screen and stats**.
- **Backup and restore**, plus a storage cleaner for unused files.
- **Optional TMDB import** for titles and metadata. Local edits are protected.

## Privacy
Cinemora works without an account, analytics or ads. It requests the INTERNET permission only for the optional TMDB import, which runs when you choose it. See [PRIVACY.md](PRIVACY.md).

## Download

[![Latest release](https://img.shields.io/github/v/release/Novyra-Dev/cinemora?label=latest%20APK&logo=android&color=3DDC84)](https://github.com/Novyra-Dev/cinemora/releases/latest)

- **If a release exists** (the badge above shows a version): download [`cinemora.apk`](https://github.com/Novyra-Dev/cinemora/releases/latest/download/cinemora.apk) from the [latest release](https://github.com/Novyra-Dev/cinemora/releases/latest) and open it.
- **If there is no release yet**: open the [Actions](https://github.com/Novyra-Dev/cinemora/actions/workflows/build.yml) tab, open the latest successful run, and download the `cinemora-apk` artifact (a zip that contains `cinemora.apk`). Unzip it and open the APK.

Android may ask you to allow installing from your browser or file manager.

**Updating:** every build is signed with the same key, so a new APK installs over the old one as an update. Your data stays. Do not uninstall first. (An APK built before the key was fixed was signed with a different key. Remove that one once, then future updates install normally.)

Android cloud backup is off on purpose. Export a backup from Settings first if you ever have to uninstall.

## Build

Push to GitHub. The workflow in `.github/workflows/build.yml` installs JDK 17 and Gradle 8.9, runs the checks and unit tests, builds a signed APK, uploads it as the `cinemora-apk` artifact and publishes it to the GitHub Release `v<versionName>`.

To build locally you need JDK 17, the Android SDK (platform 35) and Gradle 8.9 (there is no Gradle wrapper in the repo): `gradle :app:assembleRelease`. The APK is created in `app/build/outputs/apk/release/`.

**Signing:** the private key is not in the repository. Add these repository secrets (Settings > Secrets and variables > Actions): `KEYSTORE_B64` (the keystore as base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Use the same key in every build and never change it once people have installed the app. Without the secrets the build still works, but it is signed with a temporary debug key and no release is published.

Database changes are described in [CONTRIBUTING.md](CONTRIBUTING.md).

## Changelog
See [CHANGELOG.md](CHANGELOG.md).

## License
Apache License 2.0. See [LICENSE](LICENSE).
