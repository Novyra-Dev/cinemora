# Contributing to Cinemora

## Database changes
Bump `version` in `CinemoraDatabase`, add a `Migration` in `core/database/Migrations.kt`, and commit the schema JSON from `app/schemas`. Destructive fallback is intentionally not used, so existing libraries are always kept.
