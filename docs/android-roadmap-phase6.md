# Phase 6 — Connect
Android 1.0.2, QA package only, existing Windows 1.0.2 API remains unchanged.

- Explicit PC offers may be selected individually or in batches of up to 20; selected files receive sequentially, with queue and current-file progress. A fresh authenticated list must contain the exact offer before starting/resuming each entry. Existing pinned HTTPS, Range/ETag checks, approved local-file uploads and file-size limits are retained.
- Pausing or network interruption preserves the pending queue and current private partial during the current app process. Resume is explicit. Acknowledgement is separate from saving; retry won't make a second copy after a successful local save. Discard confirmation removes only pending partials, not saved files.
- Poll retries are bounded (up to 30 seconds), Refresh interrupts backoff, revoked pairing stops polling until explicit retry/re-pair. Offline controls cannot enqueue new PC downloads or accept cached offers. Open Files opens the existing library.
- Test coverage: strict current offer matching, explicit selection, duplicate handling, queue order and limits, cache-space accounting including overflow, reconnect delay boundaries. Previous CI tests remain enabled.

## QA device checklist
Pair with PC QR and verify pin. Send permitted test files in both directions. Receive 3 files including Unicode/zero-byte, verify checksums; pause/resume between and within files, disconnect/reconnect, reject expired/changed and revoked offers, retry acknowledgement without duplicate file, discard remainder without removing saved files. Try insufficient storage and navigation away, then return. Verify unpair/re-pair and PC downloads interaction. Confirm same Wi-Fi, no public relay. Queue state is process-scoped, not durable across OS process kill; no automatic receive or new background service. No Windows or browser extension changes.
