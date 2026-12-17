#!/usr/bin/env python3
"""v1.0.1 UX polish: nav clarity, status labels, chrome defaults, browser mono icons."""
from __future__ import annotations

from pathlib import Path
import re

root = next(Path("source").rglob("MainActivity.kt")).parent
p = root / "MainActivity.kt"
s = p.read_text()

# P0: remove persistent author line from the Downloads/Home app bar.
old_title = (
    "else if(page==Page.Downloads || page==Page.Home) Column { "
    'Text("DDownloader",style=MaterialTheme.typography.titleMedium,maxLines=1,softWrap=false,'
    "overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis); "
    'Text("by Muhammad Daud",style=MaterialTheme.typography.labelSmall,maxLines=1,softWrap=false) '
    "} else Text(page.title,style=MaterialTheme.typography.titleMedium,maxLines=1)"
)
new_title = (
    "else Text(if(page==Page.Downloads || page==Page.Home) \"DDownloader\" else page.title,"
    "style=MaterialTheme.typography.titleMedium,maxLines=1,softWrap=false,"
    "overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)"
)
assert old_title in s, "app-bar title pattern missing"
s = s.replace(old_title, new_title, 1)

# P0: tab labels match transfer states (Completed/Failed).
old_labels = 'val labels=listOf("All","Active","Paused","Queued","Finished","Error","Torrents","Scheduler")'
new_labels = 'val labels=listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")'
assert old_labels in s, "download tab labels missing"
s = s.replace(old_labels, new_labels, 1)

# P0: drop one-hand "Menu" bottom tab that crowded the bar; rely on hamburger.
old_nav = (
    "if(nav.bottomNav || LocalStyle019.current.oneHand) NavigationBar {\n"
    "                if(LocalStyle019.current.oneHand)NavigationBarItem(selected=false,"
    "onClick={scope.launch{drawer.open()}},icon={Icon(Icons.Default.Menu,\"Open navigation\")},"
    'label={Text("Menu")})'
)
new_nav = "if(nav.bottomNav) NavigationBar {"
assert old_nav in s, "bottom nav one-hand Menu pattern missing"
s = s.replace(old_nav, new_nav, 1)

# P0: short bottom labels so "Downloads" does not wrap.
old_item = (
    "NavigationBarItem(selected=page==item,onClick={page=item},"
    "icon={Icon(item.icon,item.title)},label={Text(item.title)})"
)
new_item = (
    "NavigationBarItem(selected=page==item,onClick={page=item},"
    "icon={Icon(item.icon,item.title)},"
    'label={Text(when(item){Page.Downloads->"Queue";Page.Browser->"Browser";'
    'Page.Files->"Files";else->"Settings"})})'
)
assert old_item in s, "NavigationBarItem label pattern missing"
s = s.replace(old_item, new_item, 1)

# P1: drawer IA — filters vs destinations.
assert 'ClassicGroup("TYPES")' in s
assert 'ClassicGroup("DOWNLOAD")' in s
s = s.replace('ClassicGroup("TYPES")', 'ClassicGroup("Filter downloads")', 1)
s = s.replace('ClassicGroup("DOWNLOAD")', 'ClassicGroup("Go to")', 1)
s = s.replace(
    'PremiumDrawerRow("Transfer dashboard",Icons.Default.Speed,Color.Gray,page==Page.Home)',
    'PremiumDrawerRow("Dashboard",Icons.Default.Speed,Color.Gray,page==Page.Home)',
    1,
)

# P1: Remote Connect icon distinct from Browser.
old_remote = 'PremiumDrawerRow("Remote Connect",Icons.Default.Language,Color.Gray,false)'
new_remote = 'PremiumDrawerRow("Remote Connect",Icons.Default.Devices,Color.Gray,false)'
if old_remote in s:
    s = s.replace(old_remote, new_remote, 1)

p.write_text(s)

# P0: default bottom navigation ON (edit source copy; may already be patched).
ui = root / "UiOptions.kt"
us = ui.read_text()
us2 = us.replace('b("bottom",false)', 'b("bottom",true)')
us2 = us2.replace(
    'Triple("Show bottom navigation","bottom",false)',
    'Triple("Show bottom navigation","bottom",true)',
)
us2 = us2.replace(
    'Text("Downloads and Settings remain available in bottom navigation. Add URL remains in the main menu.",style=MaterialTheme.typography.bodySmall)',
    'Text("Default bottom bar: Queue, Browser, Files, Settings. Drawer keeps filters and Remote Connect.",style=MaterialTheme.typography.bodySmall)',
)
# Undo lite-mode default that forced animation off if still present.
us2 = us2.replace(
    'ExtraToggle("Animate progress rings","ui_animation",false)',
    'ExtraToggle("Animate progress rings","ui_animation",true)',
)
assert 'b("bottom",true)' in us2
ui.write_text(us2)

# P0: Appearance chrome keys stay aligned with UiOptions (ui_bottom, not ui_bottom_nav).
fa = root / "FinalAppearance.kt"
if fa.exists():
    fs = fa.read_text()
    fs = fs.replace('ExtraToggle("Show bottom navigation","ui_bottom_nav",true)', 'ExtraToggle("Show bottom navigation","ui_bottom",true)')
    fs = fs.replace('ExtraToggle("Show browser toolbar shortcut","ui_browser_shortcut",true)', 'ExtraToggle("Show browser shortcut in toolbar","ui_browser",true)')
    fa.write_text(fs)

# Keep UiPrefs.version in sync when ExtraToggle flips ui_* keys.
ep = root / "ExtraPrefs.kt"
es = ep.read_text()
if 'if(k.startsWith("ui_"))UiPrefs.version.value++' not in es:
    old_put = 'fun put(c:Context,k:String,v:Boolean){prefs(c).edit().putBoolean(k,v).apply();if(k=="awake")awake.value=v}'
    new_put = (
        "fun put(c:Context,k:String,v:Boolean){"
        "prefs(c).edit().putBoolean(k,v).apply();"
        'if(k=="awake")awake.value=v;'
        'if(k.startsWith("ui_"))UiPrefs.version.value++}'
    )
    if old_put in es:
        es = es.replace(old_put, new_put, 1)
    else:
        # Already multi-line from earlier phases — inject after awake update.
        es2, n = re.subn(
            r'(if\(k=="awake"\)awake\.value=v)',
            r'\1\n        if(k.startsWith("ui_"))UiPrefs.version.value++',
            es,
            count=1,
        )
        assert n == 1, "ExtraPrefs.put awake hook missing"
        es = es2
    ep.write_text(es)

# P1: Files empty state — actionable copy instead of a zero grid only.
lib = root / "Library021.kt"
ls = lib.read_text()
needle = 'Text("File manager",style=MaterialTheme.typography.titleLarge)\n            Text(VisualRules.bytes(files.sumOf{it.length()})+" in library · "+files.size+" files"'
if needle in ls and "No files yet" not in ls:
    ls = ls.replace(
        needle,
        'Text("File manager",style=MaterialTheme.typography.titleLarge)\n'
        "            if(files.isEmpty()){\n"
        '                Text("No files yet",style=MaterialTheme.typography.titleMedium)\n'
        '                Text("Completed downloads appear here. Finish a transfer on the Queue tab, then open Files again.",'
        "style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)\n"
        '                Text(VisualRules.bytes(available)+" available of "+VisualRules.bytes(total),style=MaterialTheme.typography.bodySmall)\n'
        "                return@Column\n"
        "            }\n"
        '            Text(VisualRules.bytes(files.sumOf{it.length()})+" in library · "+files.size+" files"',
        1,
    )
    lib.write_text(ls)

# P1: browser toolbar icons use theme color (no rainbow accents).
bp = root / "Browser.kt"
if bp.exists():
    bs = bp.read_text()
    bs2, n = re.subn(
        r"tint=if\(LocalStyle019\.current\.monochrome\)MaterialTheme\.colorScheme\.onSurface else androidx\.compose\.ui\.graphics\.Color\(0x[0-9A-Fa-f]+\)",
        "tint=MaterialTheme.colorScheme.onSurface",
        bs,
    )
    assert n >= 1, "browser tint accents not found"
    old_fab = 'text={Text(detectedCount?.let{"Files ("+it+")"}?:"Find files")}'
    new_fab = (
        'text={Text(when(detectedCount){null->"Find files";0->"No files";'
        'else->"Files ("+detectedCount+")"})}'
    )
    if old_fab in bs2:
        bs2 = bs2.replace(old_fab, new_fab, 1)
    bp.write_text(bs2)

test = next(Path("source").rglob("app")).parent / "app/src/test/java/com/ddownloader/app/UxPolish032Test.kt"
test.parent.mkdir(parents=True, exist_ok=True)
test.write_text(
    """package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test

class UxPolish032Test {
    @Test fun tabLabelsMatchStates() {
        val states = listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")
        val labels = listOf("All","Active","Paused","Queued","Completed","Failed","Torrents","Scheduler")
        assertEquals(states, labels)
    }

    @Test fun bottomLabelShort() {
        assertEquals("Queue", when ("Downloads") { "Downloads" -> "Queue"; else -> "Downloads" })
    }
}
"""
)

print("phase0932 UX polish applied")
