# DDownloader v1.0 release gates

Do not mark production ready on compilation alone.

## Controlled device tests
- Run tests/device-smoke.sh with an APK on a low-memory Android device and a mainstream device.
- Record cold startup time, idle and active PSS, dropped frames, crashes.
- Use an owned local HTTP server serving a fixed 100 MiB test file supporting byte ranges; compare 1, 8, 16 connections with three repetitions each. Verify SHA-256 and report median throughput. Test pause/resume and interruption recovery.
- Compare idle and active battery drain under matched screen brightness, network, temperature and workload over a fixed interval; report actual device measurements, not emulator estimates.
- Test owned or openly licensed HLS/DASH resources and legal torrent fixtures.

## Feature gates
- Full folder navigation, custom destination, priority queue, expired link replacement, metadata preview.
- Granular browser permissions, supported standalone MP4 export, detailed torrent peers and live priorities.
- Notification/media/scheduler settings and complete preference backup/restore.
- Consistent theme across dialogs; secure storage, crash handling and regression tests.
- Stable release signing with private key held outside repository; never commit secrets.
- Verify icon and author attribution on launcher, toolbar, drawer and About.
- Only publish final version 1.0 when gates pass.
