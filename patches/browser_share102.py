"""Apply browser-share receiving after the tested Material 3 overlay. No PC changes."""
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

root = next(Path("source").rglob("MainActivity.kt")).parent
project = next(Path("source").rglob("app/build.gradle.kts")).parent.parent
main = root / "MainActivity.kt"
code = main.read_text()

def change(old, new):
    global code
    assert code.count(old) == 1, f"Unexpected baseline: {old[:90]}"
    code = code.replace(old, new, 1)

change("class MainActivity : ComponentActivity() {", """class MainActivity : ComponentActivity() {
    private val sharedBrowserLink = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private fun receiveBrowserShare(incoming: android.content.Intent?) {
        if (incoming == null || incoming.action != android.content.Intent.ACTION_SEND || incoming.type != "text/plain") return
        val draft = BrowserShare102.fromText(incoming.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT))
        if (draft == null) {
            android.widget.Toast.makeText(this, "Share one valid web link with DDownloader.", android.widget.Toast.LENGTH_LONG).show()
        } else {
            sharedBrowserLink.value = draft
        }
        // Consume the share once; a rotation must not reopen an already confirmed draft.
        incoming.action = null
        incoming.removeExtra(android.content.Intent.EXTRA_TEXT)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("dd_pending_browser_share", sharedBrowserLink.value)
        super.onSaveInstanceState(outState)
    }
""")
change("override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);WidgetLaunch024.consume(intent)}", "override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);WidgetLaunch024.consume(intent);receiveBrowserShare(intent)}")
change("        WidgetLaunch024.consume(intent)\n        setContent {", """        WidgetLaunch024.consume(intent)
        if (savedInstanceState != null) {
            sharedBrowserLink.value = savedInstanceState.getString("dd_pending_browser_share")?.let(BrowserShare102::validLink)
            // Restored Compose state owns a previously displayed draft.
            intent?.takeIf { it.action == android.content.Intent.ACTION_SEND }?.apply {
                action = null
                removeExtra(android.content.Intent.EXTRA_TEXT)
            }
        } else receiveBrowserShare(intent)
        setContent {""")
change("var showStartup by remember { mutableStateOf(savedInstanceState==null) }", "var showStartup by remember { mutableStateOf(savedInstanceState==null && sharedBrowserLink.value==null) }")
change("}else DDownloader()", "}else DDownloader(sharedBrowserLink)")
change("@Composable private fun DDownloader() {", "@Composable private fun DDownloader(sharedBrowserLink: kotlinx.coroutines.flow.MutableStateFlow<String?>) {")
change('    var urls by rememberSaveable { mutableStateOf("") }', '''    var urls by rememberSaveable { mutableStateOf("") }
    val incomingBrowserLink by sharedBrowserLink.collectAsState()
    LaunchedEffect(incomingBrowserLink, addMode) {
        val link = incomingBrowserLink
        if (link != null && addMode == null) {
            page = Page.Downloads
            downloadTab = 0
            urls = link
            addMode = "Browser download"
            sharedBrowserLink.compareAndSet(link, null)
        }
    }''')
main.write_text(code)
shutil.copyfile("patches/BrowserShare102.kt", root / "BrowserShare102.kt")
test = project / "app/src/test/java/com/ddownloader/app/BrowserShare102Test.kt"
test.parent.mkdir(parents=True, exist_ok=True)
shutil.copyfile("tests/BrowserShare102Test.kt", test)

manifest = project / "app/src/main/AndroidManifest.xml"
android = "{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android", android[1:-1])
ET.register_namespace("tools", "http://schemas.android.com/tools")
tree = ET.parse(manifest)
activity = next(a for a in tree.getroot().find("application").findall("activity")
                if a.get(android+"name") == ".MainActivity")
assert not any(x.get(android+"name") == "android.intent.action.SEND"
               for x in activity.findall("intent-filter/action"))
activity.set(android+"launchMode", "singleTop")
share = ET.SubElement(activity, "intent-filter")
ET.SubElement(share, "action", {android+"name": "android.intent.action.SEND"})
ET.SubElement(share, "category", {android+"name": "android.intent.category.DEFAULT"})
ET.SubElement(share, "data", {android+"mimeType": "text/plain"})
tree.write(manifest, encoding="unicode", xml_declaration=True)
print("Android browser share receiver applied; desktop unaffected")
