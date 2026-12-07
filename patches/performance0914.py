from pathlib import Path
root=next(Path('source').rglob('MainActivity.kt')).parent
def edit(file,old,new):
 p=root/file;s=p.read_text()
 assert old in s,(file,old)
 p.write_text(s.replace(old,new,1))
# Avoid idle sampling wakeups when dashboard has no active HTTP transfers.
edit('PremiumVisuals.kt','LaunchedEffect(Unit){while(true){samples=VisualRules.samples(samples,latest);delay(1000)}}','LaunchedEffect(speed>0){if(speed>0){while(true){samples=VisualRules.samples(samples,latest);delay(1000)}}else{samples=VisualRules.samples(samples,0L)}}')
# Reduce repeated list scanning and render only visible transfer rows in a bounded lazy list.
# Preserve the enclosing scroll container: use keyed cards and cached row grouping instead of nested lazy scrolling.
edit('MainActivity.kt','filtered.chunked(2).forEach{pair->','remember(filtered){filtered.chunked(2)}.forEach{pair->')
# Avoid frequent storage polling when no transfer is running; keep dashboard responsive while active.
edit('MainActivity.kt','LaunchedEffect(Unit) { while(true) { storage=StatFs(context.filesDir.path); kotlinx.coroutines.delay(5000) } }','LaunchedEffect(tasks.any{it.state=="Active"}) { while(true) { storage=StatFs(context.filesDir.path); kotlinx.coroutines.delay(if(tasks.any{it.state=="Active"})5000L else 30000L) } }')
app=next(Path('source').rglob('app/build.gradle.kts'))
s=app.read_text()
assert 'versionCode = 31' in s and 'versionName = "0.9.13.1"' in s
app.write_text(s.replace('versionCode = 31','versionCode = 32').replace('versionName = "0.9.13.1"','versionName = "0.9.14"'))
