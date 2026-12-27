"use strict";
(() => {
  const suffix = /\.(?:pdf|zip|7z|rar|tar|gz|iso|exe|msi|deb|rpm|apk|txt|csv|json|docx?|xlsx?|pptx?|odt|ods|epub|png|jpe?g|webp|gif|svg|mp4|webm|ogg|wav|mp3)$/i;
  function valid(raw, base) {
    if (typeof raw !== "string" || !raw || raw.length > 8192 || /[\s\u0000-\u001f\u007f]/.test(raw)) return null;
    try {
      const url = new URL(raw, base);
      if (!["https:", "http:"].includes(url.protocol) || !url.hostname || url.username || url.password || url.href.length > 8192) return null;
      return url.href;
    } catch { return null; }
  }
  function isDirect(raw, downloadable = false) {
    const url = valid(raw);
    return !!url && (downloadable || suffix.test(new URL(url).pathname));
  }
  function appLink(raw) {
    const url = valid(raw);
    if (!url) return null;
    const handoff = "ddownloader://download?url=" + encodeURIComponent(url);
    return handoff.length <= 25000 ? handoff : null;
  }
  function candidate(event) {
    if (!event.isTrusted || event.defaultPrevented || event.button !== 0 ||
        event.ctrlKey || event.metaKey || event.altKey || event.shiftKey) return null;
    const anchor = event.target?.closest?.("a[href]");
    if (!anchor || anchor.hasAttribute("onclick") || (anchor.target && anchor.target !== "_self")) return null;
    const url = valid(anchor.href);
    return isDirect(url, anchor.hasAttribute("download")) ? {anchor, url} : null;
  }
  globalThis.DDMobileFileRules = Object.freeze({valid, isDirect, appLink, candidate});
})();
