# Changelog

## Unreleased
- Signing key moved to GitHub secrets (the repository is public); CI publishes the release APK to GitHub Releases.

## 1.0.16
- Latest release. See the version history below for earlier changes.

## 1.0.12
- New app icon: a film strip with a red play button. Adaptive icon with a themed (monochrome) layer for Android 13+.
- Tidier interface: consistent headers, grouped Settings, rounded posters with placeholders, search with clear button, and refined dark and light themes.
- No database change.

## 1.0.11
- Storage cleaner: Settings > Scan for unused files. Finds and removes unused posters, copied videos and subtitle files inside Cinemora. Your own videos elsewhere are never touched.
- Player: Picture-in-Picture, rotation lock, brightness and volume gestures, seek gestures, and double-tap skip.
- Per-video memory of playback speed, audio track and subtitle track.
- Import folder: auto-links episodes from names like S01E02, 1x02 or "05 - Title".
- No database change.

## 1.0.10
- Subtitle delay adjustment for .srt, .vtt and .ass/.ssa.
- Sort and filter chips on Movies and Series.
- No database change.

## 1.0.9
- Watched marks for movies, episodes and whole seasons.
- Relink file for missing or inaccessible videos.
- Database version 2 (new `watched` table, with migration).

## Earlier versions
- 1.0 Advanced: lists, ratings, home screen, backup, stats.
- 0.5 Metadata: optional TMDB import with local-edit protection.
- 0.4 TV Shows: series, seasons, episodes and auto-next.
- 0.3 Media Engine: video import by link or copy, Media3 player, resume.
- 0.2 Library: manual add, edit and delete, poster import, search and genre filter.
- 0.1 Foundation: Compose and Material 3, bottom navigation, Room, Hilt.
