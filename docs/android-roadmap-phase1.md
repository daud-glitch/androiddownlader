# Android roadmap — Phase 1: intake and confirmation

Baseline: Android browser-integration QA at a00a6083e74b192d07ffe3ec001df2037255cd4f.
Public app version 1.0.2, Windows, store extensions, and website are not changed.
The side-by-side Phase 1 QA application is never a public upgrade.

Implemented:
- Bounded FIFO queue for valid shared HTTP(S) links, exact pending duplicate suppression, saved pending queue across activity recreation.
- Share received during splash goes directly to downloads; widget cannot replace an open editor.
- Browser-origin metadata check starts without the typing debounce; dialog shown while checking.
- Prevent confirmation using stale metadata, distinguish HTML pages, require explicit HTML save or browser navigation, and require acknowledgement for an unverified link before creating a transfer.
- Retry metadata, shorter per-connection probe timeouts, and distinct filename and content type handling.
- JVM tests for queue policy, confirmation policy, and controlled HTTP responses (PDF, HTML, redirect, HEAD fallback).
- Existing engine, Material 3 UI foundation, app identity for production, and desktop code unchanged.

Gate: GitHub Actions must complete assembleDebug, testDebugUnitTest, lintDebug,
APK signature verification and draft upload. Then device QA: cold/warm sharing of
an authorized PDF/ZIP, a normal webpage, a signed/expiring URL, inaccessible link,
multiple distinct shares, rapid repeat, back/rotation, and normal download controls.
Confirm transfer starts only after the user presses Start. No claim of automatic
capture or full Firefox integration in this phase; phase 2 remains gated.
