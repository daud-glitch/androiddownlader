"use strict";
(() => {
  const suffix = /\.(?:pdf|zip|7z|rar|tar|gz|iso|exe|msi|deb|rpm|apk|txt|csv|json|docx?|xlsx?|pptx?|odt|ods|epub|png|jpe?g|webp|gif|svg|mp4|webm|ogg|wav|mp3)$/i;
  const defaults = "pdf zip 7z rar tar gz iso exe msi deb rpm apk txt csv json doc docx xls xlsx ppt pptx odt ods epub png jpg jpeg webp gif svg mp4 webm ogg wav mp3";
  function parseFormats(raw) {
    if (typeof raw !== "string" || raw.length > 1024) return null;
    const parts = raw.split(/[,;\s]+/).filter(Boolean).map(x=>x.replace(/^\./,"").toLowerCase());
    if (parts.length > 64 || parts.some(x=>!/^[a-z0-9]{1,12}$/.test(x))) return null;
    return new Set(parts);
  }
  function extension(raw) {
    const url = valid(raw);
    if (!url) return null;
    try {
      const name = decodeURIComponent(new URL(url).pathname.split("/").pop());
      const match = name.match(/\.([a-z0-9]{1,12})$/i);
      return match ? match[1].toLowerCase() : null;
    } catch { return null; }
  }
  function valid(raw, base) {
    if (typeof raw !== "string" || !raw || raw.length > 8192 || /[\s\u0000-\u001f\u007f]/.test(raw)) return null;
    try {
      const url = new URL(raw, base);
      if (!["https:", "http:"].includes(url.protocol) || !url.hostname || url.username || url.password || url.href.length > 8192) return null;
      return url.href;
    } catch { return null; }
  }
  function isDirect(raw, downloadable = false, formats = parseFormats(defaults)) {
    const url = valid(raw);
    return !!url && (extension(url) ? formats.has(extension(url)) : downloadable);
  }
  function appLink(raw, automatic = false) {
    const url = valid(raw);
    if (!url) return null;
    const handoff = "ddownloader://download?url=" + encodeURIComponent(url) + (automatic ? "&source=auto" : "");
    return handoff.length <= 25000 ? handoff : null;
  }
  function candidate(event, formats = parseFormats(defaults)) {
    if (!event.isTrusted || event.defaultPrevented || event.button !== 0 ||
        event.ctrlKey || event.metaKey || event.altKey || event.shiftKey) return null;
    const anchor = event.target?.closest?.("a[href]");
    if (!anchor || anchor.hasAttribute("onclick") || (anchor.target && anchor.target !== "_self")) return null;
    const url = valid(anchor.href);
    return isDirect(url, anchor.hasAttribute("download"), formats) ? {anchor, url} : null;
  }
  globalThis.DDMobileFileRules = Object.freeze({valid, isDirect, appLink, candidate, defaults, parseFormats, extension});
})();
