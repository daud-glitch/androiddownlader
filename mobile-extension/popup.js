"use strict";
const link = document.querySelector("#link");
const status = document.querySelector("#status");
const files = document.querySelector("#files");
let activeTab;
function validUrl(raw) {
  try {
    if (!raw || raw.length > 8192 || /\s/.test(raw)) return null;
    const u = new URL(raw);
    return ["http:", "https:"].includes(u.protocol) && !u.username && !u.password ? u.href : null;
  } catch { return null; }
}

async function init() {
  try {
    [activeTab] = await browser.tabs.query({active:true,currentWindow:true});
    link.value = validUrl(activeTab?.url) || "";
  } catch { status.textContent = "Paste a web link to share."; }
}
void init();

document.querySelector("#share").addEventListener("click", async () => {
  const url = validUrl(link.value.trim());
  if (!url) { status.textContent = "Enter a valid HTTP or HTTPS link."; return; }
  if (typeof navigator.share !== "function") {
    link.focus(); link.select();
    status.textContent = "Sharing is unavailable here. Copy this link, then paste it into DDownloader.";
    return;
  }
  try {
    await navigator.share({text:url});
    status.textContent = "Choose DDownloader to confirm the download.";
  } catch (e) {
    if (e?.name === "AbortError") { status.textContent = "Share cancelled."; return; }
    link.focus(); link.select();
    status.textContent = "Could not open Android sharing. Copy the link and paste it into DDownloader.";
  }
});

document.querySelector("#scan").addEventListener("click", async () => {
  files.replaceChildren();
  if (!activeTab?.id || !validUrl(activeTab.url)) { status.textContent = "Open a supported web page first."; return; }
  try {
    const [{result = []} = {}] = await browser.scripting.executeScript({
      target:{tabId:activeTab.id},
      func:() => {
        const candidates = Array.from(document.querySelectorAll("a[href], video[src], video source[src], audio[src], audio source[src]"));
        const found = new Map();
        for (const el of candidates) {
          try {
            const raw = el.href || el.src, u = new URL(raw,document.baseURI);
            if (!["http:","https:"].includes(u.protocol) || u.username || u.password) continue;
            if (!/\.(pdf|zip|7z|txt|csv|png|jpg|jpeg|webp|mp4|webm|mp3|ogg|wav)$/i.test(u.pathname)) continue;
            const label = (el.textContent?.trim() || u.pathname.split("/").pop() || "File").slice(0,100);
            found.set(u.href, {url:u.href,label});
            if (found.size >= 30) break;
          } catch {}
        }
        return Array.from(found.values());
      }
    });
    for (const file of result) {
      if (!validUrl(file.url)) continue;
      const button = document.createElement("button");
      button.textContent = file.label;
      button.addEventListener("click", () => { link.value = file.url; status.textContent = "Link selected. Tap Share to DDownloader."; });
      files.append(button);
    }
    status.textContent = files.children.length ? "Select an available file link." : "No direct file links found. You can share the page link instead.";
  } catch { status.textContent = "This page cannot be scanned. You can still share a valid link."; }
});
