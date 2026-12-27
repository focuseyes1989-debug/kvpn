"""Archive source and intentionally public setup assets; exclude personal profiles and signing keys."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
root = Path(__file__).resolve().parent.parent
output = root / 'dist' / 'K-VPN-source.zip'
output.parent.mkdir(exist_ok=True)
root_files = ['.gitignore','.gitattributes','settings.gradle','build.gradle','gradle.properties','gradlew','gradlew.bat','build-apk.ps1','create-signing-key.ps1','README.md','CHANGELOG.md','TESTING.md','THIRD_PARTY_NOTICES.md']
files = [root / name for name in root_files]
for folder in ['app/src', 'gradle', 'LICENSES', 'tools', 'docs', 'windows', 'android-engine', 'psiphon', '.github']:
    files += [p for p in (root / folder).rglob('*') if p.is_file() and not {'__pycache__','bin','obj','engine-cache','libs'}.intersection(p.relative_to(root).parts)]
files.append(root / 'app/build.gradle')
with ZipFile(output, 'w', compression=ZIP_DEFLATED) as archive:
    for path in sorted(set(files)):
        archive.write(path, 'Kvpn/' + path.relative_to(root).as_posix())
print('Created source ZIP with', len(set(files)), 'files; public setup assets included, personal profiles and signing material excluded.')
