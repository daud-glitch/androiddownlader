"use strict";
(async () => {
  // Never use the desktop native-message or download interception bridge here.
  let android = /Android/i.test(navigator.userAgent);
  try { android = (await browser.runtime.getPlatformInfo()).os === "android"; } catch {}
  if (!android || window.top !== window || !globalThis.DDMobileFileRules) return;
  const rules = globalThis.DDMobileFileRules;
  const key = "androidOfferFileLinks";
  const modeKey = "androidDirectOpen";
  const formatsKey = "androidCaptureFormats";
  let enabled = false;
  let directOpen = false;
  let formats = rules.parseFormats(rules.defaults);
  let panel = null;
  let original = null;
  function close() {
    panel?.remove();
    panel = null;
    original = null;
  }
  try {
    const saved = await browser.storage.local.get([key,modeKey,formatsKey]);
    enabled = saved[key] === true;
    directOpen = saved[modeKey] === true;
    formats = rules.parseFormats(saved[formatsKey]) ?? rules.parseFormats(rules.defaults);
    browser.storage.onChanged.addListener((changes, area) => {
      if (area !== "local") return;
      if (modeKey in changes) directOpen = changes[modeKey].newValue === true;
      if (formatsKey in changes) formats = rules.parseFormats(changes[formatsKey].newValue) ?? rules.parseFormats(rules.defaults);
      if (key in changes) {
        enabled = changes[key].newValue === true;
        if (!enabled) close();
      }
    });
  } catch { return; }
  function show({anchor, url}) {
    close();
    original = anchor;
    const host = document.createElement("div");
    host.style.cssText = "all:initial;position:fixed;inset:auto 12px 12px;z-index:2147483647;max-width:440px;margin:auto";
    const shadow = host.attachShadow({mode:"closed"});
    const style = document.createElement("style");
    style.textContent = ":host{color-scheme:light dark}section{box-sizing:border-box;background:#14243b;color:#fff;padding:16px;border:1px solid #4774a6;border-radius:16px;font:15px system-ui,sans-serif;box-shadow:0 4px 24px #0006}h2{font-size:17px;margin:0 0 8px}p{margin:8px 0;overflow-wrap:anywhere}button,a{box-sizing:border-box;display:block;width:100%;min-height:44px;margin:6px 0;padding:10px;border-radius:10px;border:0;background:#2167c9;color:#fff;text-align:center;font:600 15px system-ui,sans-serif;text-decoration:none}button.secondary{background:#32445d}input{box-sizing:border-box;width:100%;padding:10px;border-radius:8px;font:14px system-ui,sans-serif}button:focus-visible,a:focus-visible{outline:2px solid #fff}";
    const section = document.createElement("section");
    section.setAttribute("role","dialog");
    section.setAttribute("aria-label","Download file with DDownloader");
    const title = document.createElement("h2");
    title.textContent = "Download with DDownloader?";
    const desc = document.createElement("p");
    const u = new URL(url);
    desc.textContent = ((u.pathname.split("/").pop() || "File").slice(0,100)) + " · " + u.hostname;
    const status = document.createElement("p");
    status.setAttribute("role","status");
    status.textContent = "Confirm the file in DDownloader. Your browser download is still available.";
    function button(label, secondary = false) {
      const b = document.createElement("button");
      b.type = "button";
      b.textContent = label;
      if (secondary) b.className = "secondary";
      return b;
    }
    const open = document.createElement("a");
    open.textContent = "Open DDownloader";
    open.href = rules.appLink(url);
    open.addEventListener("click", () => {
      status.textContent = "If Android does not open DDownloader, use Share or continue in Firefox.";
    });
    const share = button("Share to DDownloader", true);
    const copyField = document.createElement("input");
    copyField.type = "text";
    copyField.readOnly = true;
    copyField.value = url;
    copyField.hidden = true;
    copyField.setAttribute("aria-label","File link for manual copying");
    function fallback() {
      copyField.hidden = false;
      copyField.focus();
      copyField.select();
      status.textContent = "Copy this link and paste it into DDownloader, or continue in Firefox.";
    }
    share.addEventListener("click", async () => {
      if (typeof navigator.share !== "function") { fallback(); return; }
      try { await navigator.share({text:url}); status.textContent = "Check the app you chose to confirm the download."; }
      catch (error) { if (error?.name === "AbortError") status.textContent = "Sharing cancelled."; else fallback(); }
    });
    const proceed = button("Continue in Firefox", true);
    proceed.addEventListener("click", () => {
      // Preserve the original anchor's download attribute and handlers. Synthetic
      // clicks are intentionally ignored by our trusted-click detector.
      const a = original;
      close();
      if (a?.isConnected) a.click();
      else location.assign(url);
    });
    const dismiss = button("Cancel", true);
    dismiss.addEventListener("click", close);
    section.append(title,desc,open,share,proceed,dismiss,copyField,status);
    shadow.append(style,section);
    document.documentElement.append(host);
    panel = host;
    open.focus();
  }
  document.addEventListener("click", event => {
    if (!enabled) return;
    const match = rules.candidate(event, formats);
    if (!match || !rules.appLink(match.url)) return;
    // Only opt-in, ordinary clicks on explicit file-like links. No interception
    // of forms, scripts, media streams, browser download events or other pages.
    event.preventDefault();
    event.stopImmediatePropagation();
    show(match);
    // Only explicit opt-in, a trusted user click and an enabled known extension.
    // The original browser choice remains visible if Android refuses external launch.
    if (directOpen && rules.extension(match.url) && formats.has(rules.extension(match.url))) {
      const handoff = rules.appLink(match.url, true);
      if (handoff) try { location.assign(handoff); } catch {}
    }
  }, true);
})();
