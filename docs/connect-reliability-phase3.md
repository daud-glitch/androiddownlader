# Connect Phase 3 QA

- Pending Android uploads register an idempotent client ID before data is sent; cancel one item without changing another. Cancelled IDs cannot be recreated inside the approval window.
- Device-scoped snapshots include cancellation IDs and queue capability. Windows Options > Remote > select device > Transfer queue provides per-file cancel and withdraw. Targeted withdrawal removes its old URL and stops further streaming reads; legacy broadcasts can be dismissed for the selected recipient, but their shared key remains live for other devices.
- Android has one detailed receive row per file, individual send removal and receive decline; completed files are not deleted by queue cancellation.
- Compatibility: Phase 2 clients still work. Pending queue state remains in the live approval window; process-restart recovery, receiver-byte progress on PC for outgoing offers, full bilateral pause/resume and physical end-to-end tests are not completed by this patch.
- QA only; public version remains 1.0.2.
