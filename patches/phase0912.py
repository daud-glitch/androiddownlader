from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
p=root/'MainActivity.kt';s=p.read_text()
s=s.replace('"Privacy and backup" -> ReleaseSettingsPanel(settings,restore)','"Privacy and backup" -> PrivacyDetailsPanel()')
start=s.index('            "Backup & Restore" -> {')
end=s.index('            "Advanced" -> {',start)
s=s[:start]+'''            "Backup & Restore" -> ComprehensiveBackupPanel(settings,restore)
'''+s[end:]
s=s.replace('Text("This is device-wide available memory, not application PSS or a performance benchmark.",style=MaterialTheme.typography.bodySmall)','Text("This is device-wide available memory, not application PSS or a performance benchmark.",style=MaterialTheme.typography.bodySmall)\n                DiagnosticsExportPanel()')
start=s.index('            "About" -> {')
end=s.index('            "Privacy and backup" ->',start)
s=s[:start]+'''            "About" -> AboutDetailsPanel()
'''+s[end:]
p.write_text(s)
p=next(Path('source').rglob('app/build.gradle.kts'));s=p.read_text().replace('versionCode = 28','versionCode = 29').replace('versionName = "0.9.11.1"','versionName = "0.9.12"');p.write_text(s)
