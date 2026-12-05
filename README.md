# CINEMORA
Your cinema. Your library. An open-source, offline-first personal movie & TV library for Android.

**Status: V1.0 Advanced** (lists, ratings, home, backup, stats) on top of V0.5 Metadata** (optional TMDB import with local-edit protection) on top of V0.4 TV Shows** (series, seasons, episodes, auto-next) on top of V0.3 Media Engine** (video import: link or copy, Media3 player, resume) on top of V0.2 Library** — manual movie add/edit/delete, poster import, search, genre filter. Built on V0.1: Compose + Material 3 theme, bottom navigation (5 tabs), Room schema, Hilt DI.
Open in Android Studio (Ladybug or newer), sync Gradle, run. License: Apache 2.0.
Roadmap: V0.2 Library → V0.3 Media Engine → V0.4 TV Shows → V0.5 TMDB → V1.0 Advanced.

## What is new in 1.0.12
- **New app icon:** a film strip with a red play button on a dark background. It is an adaptive icon, so it fits round and rounded-square launchers, and it has a single-colour layer for Android 13+ themed icons. The same mark appears in the Home header.
- **Tidier interface:** every main screen now has the same header, the Settings screen is grouped into cards (Library, Backup and restore, Library file, Storage cleaner, TMDB, About), posters have rounded corners and a placeholder icon when there is no poster, search boxes have an icon and a clear button, empty screens show a short hint, and the detail screen shows genres as chips and each season in its own card. Colours, text weights and shapes were refined for dark and light themes, and the window no longer flashes white in dark mode.
- No database change in this version.

## What is new in 1.0.11
- **Storage cleaner:** Settings > Scan for unused files. Finds posters, copied videos and subtitle files inside Cinemora that no item uses, shows the size, and deletes them if you confirm. Files newer than one hour are skipped, and your own video files elsewhere are never touched.
- **Player:** Picture-in-Picture (press Home while playing, or the new button), rotation button (follow phone / landscape / locked), and gestures: swipe up/down on the left for brightness, on the right for volume, swipe left/right to seek, double-tap the sides for -10 s / +10 s, double-tap the middle for play/pause. The video now pauses when the app goes to the background, and rotating the phone no longer restarts it.
- **Remembers per video:** playback speed, audio track and subtitle track (kept on this phone, not part of backups).
- **Import folder:** in a series, tap "Import folder (auto-link episodes)" and pick the folder. Names like S01E02, 1x02, Episode 5, "05 - Title" or a folder called Season 2 are linked to episodes, and missing seasons and episodes are created. Episodes that already have a file are skipped. Files stay where they are (Link mode).
- No database change in this version.

## What is new in 1.0.10
- **Subtitle delay:** in the player, tap the subtitles button, adjust the delay (-1s, -0.1s, +0.1s, +1s) and tap Apply. Works with .srt, .vtt and .ass/.ssa. The original subtitle file is never changed, the delay is remembered per video, and adding a new subtitle file resets it.
- **Sort and filter:** the Movies and Series screens have chips for All / Unwatched / Watched / Has video, and a Sort menu (recently added, title, year newest or oldest, my rating). "Unwatched" means not finished, so a series you only started is still unwatched. Genre chips combine with these.
- No database change in this version.

## What is new in 1.0.9
- **Watched marks:** mark a movie or an episode as watched by hand (with the date), or a whole season at once. Items marked watched leave "Continue watching" and restart from the beginning when played again. Included in backups.
- **Relink file:** when a video file is MISSING or its access was lost, tap "Relink file" in the edit screen and pick the file again. Watch progress, subtitle and the movie/episode stay as they are.
- Database version 2 (new `watched` table, migration 1 -> 2; existing libraries are kept).

## Build
No Gradle wrapper jar is bundled. Run `gradle wrapper --gradle-version 8.9` once (Gradle 8.9+ installed) to create `gradlew`, or just open the project in Android Studio. CI builds with Gradle 8.9, runs unit tests, and builds debug and release (minified) APKs.

## Database changes
Bump `version` in `CinemoraDatabase`, add a `Migration` to `core/database/Migrations.kt`, and commit the schema JSON from `app/schemas`. Destructive fallback is intentionally not used.
