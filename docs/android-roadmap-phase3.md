# Android roadmap Phase 3 — built-in browser

Base: 6f2d8e55569c88bf002df1de9d5f6d3a0a06e650 (Phase 2 CI pass).
Public Windows, Android, extension listing and website are unchanged.

- WebView's ordinary HTTP(S) download event, explicit file picker and long-press
  Download link feed the existing Phase 1 confirmation directly. The redundant
  alert is removed; downloads never start without confirmation.
- Browser-side pending drafts are bounded, exact-deduplicated, only dequeued
  after opening the editor, and saved as activity UI state across recreation.
  Confirming while browsing keeps the browser open. User can view progress in
  the Downloads tab. External shares continue through their existing queue.
- Long-press choices: Open here, Open in new tab, Copy link, Download link.
- Find file links uses visible ordinary anchors, including explicit download
  attributes, with 500 examined anchors and 50 results; no background capture,
  extraction of media sources, stream manifest processing, or credentials.
  Existing separate offline-media screens are untouched. Authenticated,
  blob/JS-only downloads may still require the website/browser's own workflow.
- Remove the floating file-finder button obstructing pages; finder lives in
  the toolbar and browser menu. Back/forward buttons reflect navigation state;
  stop/reload and retry are available. Existing bookmarks, history, home and
  focus mode remain. Tab desktop-mode choice is restored after recreation or
  app restart when session restore is enabled. WebView retention uses recency;
  evicted tabs retain URL/mode, not full WebView navigation history.
- Add pure JVM tests for file anchors, bounded queue, URL validation, and restored
  tabs. Preserve Phase 1/2 tests and rebuild the identical Firefox QA candidate.

Gate: GitHub Actions compilation, all unit tests, lint, APK signature, checksum
and draft asset validation. Device tests: native file link, links with download
attribute, unsupported schemes, repeated taps, rotate with pending drafts,
confirm/cancel, navigate/close/restore tabs, desktop mode, bookmark/history,
error retry, normal downloads, and no regression of Phase 2. Actual Android
WebView behavior is not certified by JVM tests alone.
