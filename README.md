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

## Install
Build it yourself (see below). Prebuilt APKs will be listed under [Releases](https://github.com/Novyra-Dev/cinemora/releases) when available.

## Build
Open the project in Android Studio (Ladybug or newer), sync Gradle and run.

No Gradle wrapper is bundled yet. Run `gradle wrapper --gradle-version 8.9` once (Gradle 8.9 or newer), or open the project in Android Studio. CI builds with Gradle 8.9, runs unit tests and builds debug and release (minified) APKs.

Database changes are described in [CONTRIBUTING.md](CONTRIBUTING.md).

## Changelog
See [CHANGELOG.md](CHANGELOG.md).

## License
Apache License 2.0. See [LICENSE](LICENSE).
