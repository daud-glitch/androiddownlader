# Connect reliability sprint – Phase 1 (v1.0.2)
Development / QA only. No production release or extension changes.

## Scope
- Stable random installation identity, authenticated migration of a legacy pairing, same-record re-pair only after a fresh user-approved pairing code. Never identify a phone by its display name.
- Persist pairing before reporting success; refuse to overwrite an unreadable/corrupt registry.
- Reconnect uses the existing token and authenticated session endpoint.
- Android learns the existing PC's root authority through trusted HTTPS; it can verify rotated leaf certificates on private IPs. Local address hints contain only an authority fingerprint and port; they cannot authorize a device or change trust.
- Keep old saved credentials during transient failures. Explicit unpair remains authoritative. Existing duplicate rows from older builds cannot safely be identified by their names; user may remove obsolete rows after migration.

## Phase 1 release gate
- Windows remote tests and Android unit tests/lint/build must pass.
- Physical Windows/Android: pair once, restart both, switch Wi-Fi, disconnect/reconnect, verify new private IP discovery, certificate rotation after IP change, explicit unpair and rejected credentials. Check only one row for a migrated or newly registered installation. Test both same-name phones. No claim of physical testing from CI.
- Legacy exact leaf pin must still work once to learn the authority, otherwise a verified re-pair is required.

## Phase 2 and 3 acceptance requirements (not implemented here)
- Authoritative per-device bidirectional queue with consistent event IDs and versioned state, plus reconnect snapshots.
- Remove even an unsent Android → Windows item from the queue; server must receive withdrawal/cancellation if offered already, and Windows must remove it in real time. If it never reached Windows, it must never appear there. Mirror behavior for Windows → Android.
- Sender withdraws pending or paused offer; receiver can reject/cancel; neither device resurrects an acknowledged cancellation after restart.
- Do not remove completed file data when dismissing queue/history. Interrupted/chunked transfers must stop cleanly; duplicates must share one transfer ID and one progress display.
- Continue synchronization while transferring, with a secure event protocol and lightweight polling fallback.
- Performance, Windows/Android Connect UI and Android splash remain later sprint work.