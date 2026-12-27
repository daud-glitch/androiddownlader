"use strict";
const rules = globalThis.DDMobileFileRules;
const link = document.querySelector("#link");
const status = document.querySelector("#status");
const files = document.querySelector("#files");
const open = document.querySelector("#open");
const offers = document.querySelector("#offers");
const key = "androidOfferFileLinks";
let activeTab;
function syncOpen() {
  const href = rules.appLink(link.value.trim());
  if (href) { open.href = href; open.setAttribute("aria-disabled","false"); }
  else { open.removeAttribute("href"); open.setAttribute("aria-disabled","true"); }
}
link.addEventListener("input", syncOpen);
open.addEventListener("click", e => {
  if (!rules.appLink(link.value.trim())) { e.preventDefault(); status.textContent = "Enter a valid HTTP or HTTPS link."; return; }
  status.textContent = "If Android does not open DDownloader, use Share instead.";
});
async function init() {
  try {
    [activeTab] = await browser.tabs.query({active:true,currentWindow:true});
    link.value = rules.valid(activeTab?.url) || "";
  } catch { status.textContent = "Paste a web link to share."; }
  try { offers.checked = (await browser.storage.local.get(key))[key] === true; }
  catch { offers.disabled = true; }
  syncOpen();
}
void init();
offers.addEventListener("change", async () => {
  try {
    await browser.storage.local.set({[key]:offers.checked});
    status.textContent = offers.checked ? "Direct-file offers enabled. Tap a file link on a web page." : "Direct-file offers disabled.";
  } catch { offers.checked = !offers.checked; status.textContent = "Unable to change the preference."; }
});
document.querySelector("#share").addEventListener("click", async () => {
  const url = rules.valid(link.value.trim());
  if (!url) { status.textContent = "Enter a valid HTTP or HTTPS link."; return; }
  function fallback() { link.focus(); link.select(); status.textContent = "Copy this link and paste it into DDownloader."; }
  if (typeof navigator.share !== "function") { fallback(); return; }
  try { await navigator.share({text:url}); status.textContent = "Check the app you chose to confirm the download."; }
  catch (e) { if (e?.name === "AbortError") status.textContent = "Sharing cancelled."; else fallback(); }
});
document.querySelector("#scan").addEventListener("click", async () => {
  files.replaceChildren();
  if (!activeTab?.id || !rules.valid(activeTab.url)) { status.textContent = "Open a supported web page first."; return; }
  try {
    const [{result = []} = {}] = await browser.scripting.executeScript({
      target:{tabId:activeTab.id},
      func:() => {
        // Gather ordinary user-visible anchor links only. No media stream extraction.
        const candidates = [];
        for (const el of document.querySelectorAll("a[href]")) {
          if (candidates.length >= 250) break;
          if (!el.getClientRects().length) continue;
          candidates.push({url:el.href, downloadable:el.hasAttribute("download"),
            label:(el.textContent?.trim() || "").slice(0,100)});
        }
        return candidates;
      }
    });
    const found = new Set();
    for (const file of result) {
      const url = rules.valid(file.url);
      if (!url || !rules.isDirect(url, file.downloadable) || found.has(url)) continue;
      found.add(url);
      const button = document.createElement("button");
      button.textContent = file.label || new URL(url).pathname.split("/").pop() || "File";
      button.addEventListener("click", () => { link.value = url; syncOpen(); status.textContent = "File selected. Open or share it to DDownloader."; });
      files.append(button);
      if (found.size >= 30) break;
    }
    status.textContent = found.size ? "Choose an available file link." : "No direct file links found. A webpage link is not necessarily a downloadable file.";
  } catch { status.textContent = "This page cannot be scanned. You can still share or paste a link."; }
});
