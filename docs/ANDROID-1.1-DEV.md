# Android 1.1.0 development candidate (version code 69)
This branch keeps the patch-based assembly and existing Android branding. It is not a production release.

## Candidate changes
- Compact queue categories and clearer waiting/failure states, focused notification entry, scheduled download presets and per-download mobile-data approval subject to global limits.
- Android text sharing with explicit review, duplicate link warning, storage estimation, metadata inspection and atomic batch submission.
- Expired-link repair checks same resource, strong ETag, length, supported range and checkpoint layout before indicating potentially reusable segments. Engine checks remain authoritative.
- Searchable completed files, open/share from private storage through individual URI grants, separate library and media tools.
- Single-link handoff to an existing explicitly paired PC. This is not an offline PC queue or multi-PC redesign.
- Unified browser video/audio/file picker, bounded visible-document scan, HLS quality choices where available, existing clear HLS/DASH offline tools. YouTube links open official offline/creator options; no extraction of protected or hidden media.
- Persistent in-app official update banner, startup prompt, background system notification and notification deep link. Later dismisses the prompt while retaining the banner. About check reuses the same update dialog. Signature, package, code, size and SHA-256 checks remain mandatory and Android handles installation.

## Validation
- Replay the complete base ZIP patch chain with the added phase110 patch and version setting.
- GitHub debug CI: assembleDebug, testDebugUnitTest and lintDebug. New JVM regression tests cover share parsing, signed URL distinctions, storage arithmetic, checkpoint matching, network waiting and media classification.
- Release signing is restricted to the main branch and explicitly authorized release trigger. Do not merge or publish until CI and device tests pass.

## Device acceptance remaining
- Install/update with the real release certificate on Android API 26, 33 and 35; test cold/warm notification taps, denied notifications, offline checks, Later, failed verification and installer approval.
- Real WebView sites with authorized MP4, MP3, clear HLS/DASH, no links, subtitles or inaccessible media; confirm link sharing via YouTube and browser.
- Test queue recovery after process death/network changes, paused/resumed files, storage pressure, exported files and paired PC on the same LAN.
- Benchmark startup, CPU/RAM and large queues on low-end hardware. Validate torrent and media playback regression.
- Deferred: durable offline PC queue, multi-PC management, richer storage cleanup/trash, device benchmarks and signed production deployment.
