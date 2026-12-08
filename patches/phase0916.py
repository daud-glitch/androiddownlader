from pathlib import Path
p=next(Path('source').rglob('app/build.gradle.kts'))
s=p.read_text()
assert 'versionCode = 39' in s
s=s.replace('versionCode = 39','versionCode = 40').replace('versionName = "0.9.15.6"','versionName = "0.9.16"')
# Ensure the local JVM test runner has JUnit.
if 'junit:junit:' not in s:
    s=s.replace('dependencies {','dependencies {\n    testImplementation("junit:junit:4.13.2")',1)
p.write_text(s)
test=p.parent/'src/test/java/com/ddownloader/app'
test.mkdir(parents=True,exist_ok=True)
(test/'Regression016Test.kt').write_text(Path('tests/Regression016Test.kt').read_text())
