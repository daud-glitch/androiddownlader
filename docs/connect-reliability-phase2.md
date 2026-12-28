# Connect reliability Phase 2 — live state synchronization (v1.0.2)

Private QA only. Phase 1 physical testing is still pending; institute Wi-Fi timed out even against the old app. No public publication or installer change.

## Protocol
- Authenticated HTTPS `GET /api/sync?after=<revision>&wait_ms=8000` returns the paired device's current offers, approval state and active incoming transfers (acknowledged byte offsets).
- State changes wake waiting requests via a Tokio watch channel; a bounded heartbeat and periodic recheck cover expiry, lost notifications and token revocation. Snapshots are authoritative; the cursor is a content hash, not a global sequence. A reconnect starts with an empty cursor. No events are required to be replayed.
- Token and server generation are checked while waiting and again before sending; only the caller's data is returned. Hold at most 32 simultaneous sync requests, each at most eight seconds of waiting.
- Android uses separate control and desktop download-list loops. Control does not stop while payload transfers run on the visible Connect screen. Fallback to short polling on transport timeout, or legacy list only when the endpoint is absent (404/405). No authentication bypass.
- Existing Windows Remote settings shows selected device's pending offers and acknowledged incoming bytes; Android lists one upload row with the latest acknowledged offset. No claim of OS-background delivery.

## QA gate
- Prior Windows and Android regressions plus snapshot/no-change, wake on offer, recipient isolation, removal and token revocation. Android cursor/fallback/cadence/offset tests. Physical tests on a trusted private LAN still required.
- Live offer/approval changes, connection loss and reconnect, transfer while sync continues, legacy compatibility.
- Phase 3: shared durable queue, unsent offers, per-file sender withdrawal / receiver rejection, bilateral cancel and pause/resume, PC-to-phone transfer progress and deduplicated UI. Not implemented in Phase 2. Installer/downward-version prevention/data preservation remain later work.
