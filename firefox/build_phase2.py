"""Package a reproducible universal candidate; only Android files are changed."""
from pathlib import Path
import hashlib, json, zipfile

root = Path(__file__).resolve().parent
base = root / "base-universal-1.0.2.zip"
assert hashlib.sha256(base.read_bytes()).hexdigest() == "7ec75cd4c3802003d8f55fadb59c632765bf6d2030d41062d91d5f57a2862d54"
out = root / "DDownloader-1.0.2.1-Firefox-Universal-QA.xpi"
with zipfile.ZipFile(base) as old:
    assert old.testzip() is None
    contents = {name: old.read(name) for name in old.namelist()}
original = json.loads(contents["manifest.json"])
manifest = json.loads(contents["manifest.json"])
assert manifest["version"] == "1.0.2"
assert manifest["browser_specific_settings"]["gecko"]["id"] == "integration@ddownloader.tech"
manifest["version"] = "1.0.2.1"
manifest["content_scripts"].append({
    "matches": ["http://*/*", "https://*/*"],
    "js": ["mobile-file-rules.js", "mobile-capture.js"],
    "all_frames": False,
    "run_at": "document_idle",
})
contents["manifest.json"] = (json.dumps(manifest, indent=2, ensure_ascii=False) + "\n").encode()
for file in sorted((root / "mobile").iterdir()):
    if file.is_file():
        contents[file.name] = file.read_bytes()
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as new:
    for name, content in sorted(contents.items()):
        zi = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        new.writestr(zi, content)
with zipfile.ZipFile(base) as old, zipfile.ZipFile(out) as new:
    assert new.testzip() is None
    changed = [name for name in old.namelist()
               if name != "manifest.json" and not name.startswith("mobile-") and old.read(name) != new.read(name)]
    assert not changed, changed
    for key in original:
        if key not in ("version", "content_scripts"):
            assert original[key] == manifest[key], key
    assert manifest["content_scripts"][:-1] == original["content_scripts"]
print(out)
