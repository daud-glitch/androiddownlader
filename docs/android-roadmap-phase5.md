# Phase 5 — Material 3 UI & file management
Based on verified Phase 4. Android version remains 1.0.2; separate debug application ID and draft-only QA artifacts. Windows and extension code unchanged.

- Download list: direct All, Active, Queued and Completed filters; remaining statuses, Torrents and Scheduler remain in More. Overview shown only in unfiltered All view. Clear status/type filters from empty results. Bulk actions limited to matching visible tasks.
- Files: distinct source chips (all locations, imported/received, downloads, torrents), independent type filter, sort and explicit Tools menu; filtered result count. Bulk selection limited to visible managed files and reset when source/type/search changes. Existing import, export, sharing, rename, confirmed deletion and playback preserved.
- Settings: related download, browser, appearance and player subpages under their relevant categories; less common options retained in Advanced. Search ranks title matches and retains all existing routes. Back returns to the originating category or search list.
- Unit tests cover status destination preservation, related routes, ranking, location labels and selection intersection. CI runs all previous tests, Android lint, APK signature/identity and artifact checks.

Device QA: check narrow phone, tablet, dark/light, large font, search/reset, back navigation, every file source, selection reset, safe bulk operations, and previous phase behavior. Do not interpret a CI pass as device verification.
