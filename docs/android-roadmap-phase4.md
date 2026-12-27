# Android roadmap Phase 4 — ordinary HTTP engine

Base: 35488efc52b96ac35e03520fb39666736d14cc5b (Phase 3 successful CI).
Windows, public Android version 1.0.2, public store extensions and website unchanged.
The separate Phase 4 QA APK and unchanged Phase 2 XPI remain unpublished.

- Adaptive range count: roughly 2 MiB minimum useful split, never exceeding user's
  connection setting or 32. Existing valid strong-ETag checkpoint count remains
  compatible. Non-range and weak-validator files restart on retry rather than
  claiming resumability. Exact Content-Range and ETag are checked before writes.
- Resume starts progress at actual saved segment lengths, avoiding false speed
  spikes. Remaining-plus-merge storage calculation accommodates checkpoint bytes.
  A single segment is finalized by rename, avoiding a second full copy.
  Segment writes are synced, and final size and existing SHA-256 checks retained.
- Bind ordinary HTTP attempts to the selected default Android network.
  Reconnect on detected default-network handover only if the new network is
  allowed. Wi-Fi-only waits for Wi-Fi; global unmetered, charging and budget
  restrictions still apply. Wi-Fi-only is separate from unmetered WorkManager
  constraints. No automatic switching of device Wi-Fi or mobile data settings.
- Transient HTTP/network errors use bounded exponential retry delays; permanent
  HTTP errors, TLS failures and changed range identity do not silently retry.
  Existing WorkManager durable foreground worker handles recovery when allowed.
  Android may defer background work; no guarantee of immediate failover.
- New download confirmation: Eco (512 KiB/s), Balanced (2048 KiB/s), Unlimited
  and existing custom cap, plus visible Wi-Fi-only policy. Default profile in
  settings; active ordinary HTTP speed profile selectable in download details.
  Task and global pacing run concurrently rather than adding delays sequentially;
  small caps use smaller buffers. No measured speed improvement claimed.
- Existing specialized media transfer behavior unchanged. These changes cover
  ordinary authorized HTTP(S) file downloads only.

CI: all earlier tests, range parsing, adaptive segmentation, existing layout
compatibility, storage math, rate calculation, retry classification, network
consent policy, and real loopback HTTP range/partial-prefix reconstruction
against known bytes and hash. The loopback test verifies the shared HTTP planning
rules, not the Android Network API or actual device throughput.

Physical QA: download zero-byte, small, large range and no-range files,
pause/resume and compare checksums, Wi-Fi to cellular only with consent,
Wi-Fi-only wait and resume, meter/charging constraints, network interruption,
screen off/background, reboot recovery, low storage and speed caps. No public
release until device testing. Android may suspend workers under OS policies.
