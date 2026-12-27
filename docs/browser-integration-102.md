# Android browser integration (1.0.2 QA)

Only the Android repository is involved. Existing production APK, PC release and
desktop browser store packages are not changed. The new Android QA workflow
applies an additive overlay after the verified Material 3 changes and runs
unit tests and lint without signing or publishing a release.

- From any Android browser, share one HTTP(S) link as text and choose DDownloader.
  The existing editable download dialog opens; no transfer starts until confirmed.
- Firefox Android companion (separate add-on ID) can share the active web address
  or selected directly available file links found on the active page after user
  interaction. It requests no persistent website access.
- If native sharing is unavailable in the extension popup, it selects the URL
  for copying and pasting. It does not bypass access restrictions or pass cookies.
- Does not include desktop-native integration, automatic background interception,
  stream quality extraction, or a guarantee that every page URL is a direct file.

Device QA: cold/warm app launch, rotation, share during editing, invalid and
ambiguous links, Android Firefox Add-ons menu and Android sharesheet, cancellation,
and verify normal downloads, Settings, Files and Connect still work.
