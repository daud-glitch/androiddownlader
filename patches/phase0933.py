#!/usr/bin/env python3
"""Show an in-app update dialog on startup, not only in About."""
from pathlib import Path
import shutil

root = next(Path("source").rglob("MainActivity.kt")).parent
shutil.copyfile(Path("patches/OfficialUpdates.kt"), root / "OfficialUpdates.kt")

p = root / "MainActivity.kt"
s = p.read_text()
old = "        if(remoteOpen){RemoteConnect031{remoteOpen=false}}else "
assert old in s, "remote connect gate missing"
if "OfficialUpdateStartupHost()" not in s:
    s = s.replace(old, "        OfficialUpdateStartupHost()\n" + old, 1)
p.write_text(s)
print("phase0933 startup update prompt applied")
