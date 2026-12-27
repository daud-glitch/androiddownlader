# Android 1.0.2 Material Connect — development track

Based on Android 1.0.1 (fde41898b877df8080ade7ab57c72a7b2caf859b) and Windows 1.0.2 Connect (86588b72e189696f8d14a63d65ca376a7447c6b4). The existing APK baseline, legacy build chain and main branch remain unchanged. The verified overlay is a separate source directory; source hash guards make accidental drift fail closed.

- Material 3 product palette (blue/navy, light/dark/AMOLED and opt-in Android 12+ wallpaper colors), navigation bar with Connect, adaptive rail for wider displays, compact download UI with quick controls and remaining status filters, grouped Settings, Files tabs and a cleaner browser and add-download sheet.
- Existing HTTP, queue, torrent, storage, media and settings implementations are retained. Plans for a full source-tree migration are intentionally deferred.
- Paired local HTTPS only: pinned PC certificate, Android Keystore-encrypted credentials, no redirects or public host fallback. Send selected local files using Windows receiving approval, 2 MiB chunks and authoritative offsets. Max 512 MiB per file, 1 GiB per session, 20 files. The phone caches a temporary snapshot for the current transfer.
- PC offers can be accepted into the managed Files library. Resume uses exact content length, ETag and Range information; changed offers must be discarded and received again. Approval revocation, expiry, and cancellation are handled without silently retrying unconfirmed bytes.
- Local bounded transfer history; transfer resume stays in the same active app process/PC approval session. No promise of survival after a process kill, PC restart or expiry; no auto-accept, background foreground service, or public Internet transfers.
- Dev APK uses package tech.ddowloader.www.dev, code 70, version 1.0.2, debug signing and a distinct app label. It can run next to the public app without replacing its data; the public updater is disabled for the dev package. A production signed update is not created by this workflow.

## Device verification
1. Install the dev APK beside v1.0.1; verify light/dark/AMOLED and font scaling, portrait/landscape, narrow screen, tablet rail.
2. Start, pause and resume a controlled HTTP fixture; confirm status filters, selection and file actions, advanced settings, browser, file exports and torrent panel with an authorized fixture.
3. Pair to Windows Connect using its QR or visually verified certificate; check old Windows compatibility, unpair and rejected changed certificate.
4. Select two local test documents, verify no uploads without PC approval, then transfer, pause and resume, test rejected offset, paused transfer after navigating away, grant expiry, device revocation and disconnection.
5. Offer a local test file on the PC; receive into Files, compare SHA-256, interrupt/resume using ETag, test changed offer and duplicate-name handling.
6. Verify legitimate APK identity and signature; test low-memory device, actual UI frame pacing and storage behavior before production signing/website update.

## Device feedback follow-up — version 1.0.2, build 70
- Fixed PC → Android offer parsing: Windows supplies `get/<16-hex id>/<32-hex key>/<encoded name>`, not a leading-slash path. Both forms now normalize to the same pinned-PC route; other URLs, mismatched IDs, traversal, query and fragment inputs are rejected. Range, exact ETag/size checks, explicit receive and saved-file acknowledgement remain intact.
- Files offers one search/filter/sort list for private library copies, completed HTTP downloads, and completed selected torrent files. No automatic duplication: opening an original prompts for a library copy; direct export preserves the original. Advanced media/device browsing and background audio stop are in the file-tools menu. Bulk operations are selection-only and destructive actions are restricted to library copies. Conversion and offline media use independent screens.
- Settings has everyday destinations with common controls, single top-bar back behavior, searchable technical controls grouped under Advanced settings, and simpler selectors. The backup reset category chooser replaces the long reset-button list. Existing preference keys are retained.
- Verify PC offers with spaces/Unicode, zero bytes, revoked/stale offers, pause/resume and checksum; search files across source types and verify import/export, rename and bulk move/delete only library copies. Verify Settings back through Advanced and search, navigation from Connect, and font scaling on a phone. Build 70 uses the same development package ID; debug signatures are runner-dependent, so replacement may require reinstalling the development APK. Export any valuable dev files first; do not uninstall the public release.
