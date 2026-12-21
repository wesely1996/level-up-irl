"""Updates content/lessons/manifest.json after lessons were added or edited.

Usage: python3 tools/lessons/build_manifest.py

Id, sub-stat, level (1 = basics, 2 = next step) and summary are edited in the manifest itself; title, size,
reading time and checksum come from the lesson files. The app downloads a saved lesson again when its
checksum changed, so run this after every edit (LessonContentTest checks it).
"""
import hashlib
import json
import pathlib

folder = pathlib.Path(__file__).resolve().parents[2] / 'content' / 'lessons'
path = folder / 'manifest.json'
manifest = json.loads(path.read_text(encoding='utf-8'))
for lesson in manifest['lessons']:
    text = (folder / lesson['file']).read_bytes()
    lesson['title'] = text.decode().split('\n', 1)[0].removeprefix('# ')
    lesson['bytes'] = len(text)
    lesson['minutes'] = max(1, len(text.decode().split()) // 150)
    lesson['sha256'] = hashlib.sha256(text).hexdigest()
missing = {f.name for f in folder.glob('*.md')} - {l['file'] for l in manifest['lessons']}
if missing: raise SystemExit(f'Not in the manifest: {sorted(missing)}')
path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
print(len(manifest['lessons']), 'lessons,', sum(l['bytes'] for l in manifest['lessons']) // 1024, 'KB')
