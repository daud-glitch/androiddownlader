# Android roadmap Phase 2 — Browser integration

Parent: 01efb1b77abc0c875809c4543e813dae9ba450f8 (Phase 1 successful CI).
The public Android app, Windows repo, website, and official store listing remain unchanged.

- Universal Firefox QA candidate keeps its official Gecko ID. Version 1.0.2.1
  is separate from the existing submitted 1.0.2, and Android app remains 1.0.2.
  The binary base is the exact previous unsigned universal package, SHA-256 pinned
  by the build script. Desktop scripts, icons, localization, native messages,
  permissions, and existing desktop content script declarations are preserved.
- Mobile direct file offers are OFF by default. When enabled, an ordinary trusted
  tap on a file-like anchor offers explicit Open DDownloader, Android Share,
  Continue in Firefox, or Cancel. Continue activates the original anchor.
  No background browser download cancellation, no cookies, no stream extraction.
- Explicit ddownloader://download?url=... hands a validated HTTP(S) link to the
  existing Phase 1 confirmation queue; never creates a transfer directly.
  Custom schemes are not verified app links: Android may prompt, refuse, or offer
  another installed handler. Share to the desired app is the supported fallback.
  Do not include credentials in links. Ordinary browser Share is unchanged.
- User-initiated page scan lists visible direct file anchors, not streaming media.
- Normal pages, modified clicks, subframes and desktop platform are not intercepted
  by the new mobile module. The feature does not offer system-wide capture in
  Chrome, Brave, Samsung Internet or Opera. Their existing Share flow remains.

QA gates: Node regression tests, deterministic package/desktop byte verification,
Android compilation/unit tests/lint, QA APK signature and draft asset checks.
On an actual Android device: verify opt-in, click PDF/ZIP/EXE link from a trusted
source, explicit open and Share, Continue in Firefox, Cancel, URL validation,
disable toggle, page links, rotating and returning to browser, normal desktop
integration and controls. Use a Mozilla-signed test candidate for Firefox stable.
No public release and no claims of universal automatic interception.
