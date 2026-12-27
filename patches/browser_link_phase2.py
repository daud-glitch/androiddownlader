"""Add explicit Android application handoff; delegate all requests to Phase 1."""
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

root = next(Path("source").rglob("MainActivity.kt")).parent
project = next(Path("source").rglob("app/build.gradle.kts")).parent.parent
main = root / "MainActivity.kt"
code = main.read_text()
def replace(before, after):
    global code
    assert code.count(before) == 1, f"Phase 2 baseline changed: {before[:90]!r}"
    code = code.replace(before, after, 1)

replace('''if (incoming == null || incoming.action != android.content.Intent.ACTION_SEND || incoming.type != "text/plain") return
        val draft = BrowserShare102.fromText(incoming.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT))''',
        '''if (incoming == null) return
        val draft = when (incoming.action) {
            android.content.Intent.ACTION_SEND -> {
                if (incoming.type != "text/plain") return
                BrowserShare102.fromText(incoming.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT))
            }
            android.content.Intent.ACTION_VIEW -> BrowserLinkPhase2.fromDeepLink(incoming.dataString)
            else -> return
        }''')
replace('''incoming.action = null
        incoming.removeExtra(android.content.Intent.EXTRA_TEXT)''',
        '''incoming.action = null
        incoming.data = null
        incoming.removeExtra(android.content.Intent.EXTRA_TEXT)''')
replace('''intent?.takeIf { it.action == android.content.Intent.ACTION_SEND }?.apply {
                action = null
                removeExtra(android.content.Intent.EXTRA_TEXT)''',
        '''intent?.takeIf { it.action == android.content.Intent.ACTION_SEND || it.action == android.content.Intent.ACTION_VIEW }?.apply {
                action = null
                data = null
                removeExtra(android.content.Intent.EXTRA_TEXT)''')
# Suppress an exact duplicate of the currently displayed browser draft, even if it
# arrives behind another pending request. Distinct pending requests stay FIFO.
replace('''val link = incomingBrowserLink.firstOrNull()
        if (link != null && (addMode == null || (addMode == "Browser download" && urls == link))) {
            if (sharedBrowserLink.compareAndSet(incomingBrowserLink, incomingBrowserLink.drop(1)) && addMode == null) {
                page = Page.Downloads
                downloadTab = 0
                urls = link
                addMode = "Browser download"
            }
        }''',
        '''if (addMode == "Browser download" && urls in incomingBrowserLink) {
            sharedBrowserLink.compareAndSet(incomingBrowserLink, incomingBrowserLink.filterNot { it == urls })
        } else if (addMode == null) {
            val link = incomingBrowserLink.firstOrNull()
            if (link != null && sharedBrowserLink.compareAndSet(incomingBrowserLink, incomingBrowserLink.drop(1))) {
                page = Page.Downloads
                downloadTab = 0
                urls = link
                addMode = "Browser download"
            }
        }''')
main.write_text(code)
shutil.copyfile("patches/BrowserLinkPhase2.kt", root / "BrowserLinkPhase2.kt")
test = project / "app/src/test/java/com/ddownloader/app/BrowserLinkPhase2Test.kt"
shutil.copyfile("tests/BrowserLinkPhase2Test.kt", test)

manifest = project / "app/src/main/AndroidManifest.xml"
android = "{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android", android[1:-1])
ET.register_namespace("tools", "http://schemas.android.com/tools")
tree = ET.parse(manifest)
activity = next(a for a in tree.getroot().find("application").findall("activity")
                if a.get(android+"name") == ".MainActivity")
assert not any(d.get(android+"scheme") == "ddownloader" for d in activity.findall("intent-filter/data"))
intent = ET.SubElement(activity, "intent-filter")
ET.SubElement(intent, "action", {android+"name":"android.intent.action.VIEW"})
ET.SubElement(intent, "category", {android+"name":"android.intent.category.DEFAULT"})
ET.SubElement(intent, "category", {android+"name":"android.intent.category.BROWSABLE"})
ET.SubElement(intent, "data", {android+"scheme":"ddownloader", android+"host":"download"})
tree.write(manifest, encoding="unicode", xml_declaration=True)
print("Explicit Android app handoff applied; all links remain editable drafts.")
