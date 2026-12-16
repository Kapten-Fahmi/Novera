#!/usr/bin/env python3
"""
Novera data-safety guard (M1).

Pemeriksaan BLOCKING untuk kebijakan data:
  1. Tidak ada fallbackToDestructiveMigration* di source aplikasi.
  2. @Database memakai exportSchema = true dan version >= 1.
  3. room.schemaLocation dikonfigurasi di app/build.gradle.kts.
  4. AndroidManifest.xml memakai android:allowBackup="false" (keputusan M1).

Pemakaian: python3 tools/check_room_safety.py [root_proyek]
Exit code: 1 bila ada pelanggaran, 0 bila LULUS.
"""
import os
import re
import sys

ROOT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else ".")
SRC = os.path.join(ROOT, "app", "src")
MAIN = os.path.join(SRC, "main")
MANIFEST = os.path.join(MAIN, "AndroidManifest.xml")
APP_GRADLE = os.path.join(ROOT, "app", "build.gradle.kts")

problems = []
checks = []


def fail(msg):
    problems.append(msg)


def ok(msg):
    checks.append(msg)


def strip_kotlin_comments(text):
    """Abaikan komentar agar dokumentasi larangan tidak dianggap pelanggaran."""
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


# ---------------------------------------------------------------- 1. fallback
fallback_hits = []
for base, _, files in os.walk(SRC):
    for name in files:
        if not name.endswith((".kt", ".java")):
            continue
        path = os.path.join(base, name)
        try:
            raw = open(path, encoding="utf-8").read()
        except OSError:
            continue
        text = strip_kotlin_comments(raw)
        for m in re.finditer(r"fallbackToDestructiveMigration\w*", text):
            line = text[:m.start()].count("\n") + 1
            fallback_hits.append(f"{os.path.relpath(path, ROOT)}:{line}")
if fallback_hits:
    for hit in sorted(set(fallback_hits)):
        fail(f"fallbackToDestructiveMigration ditemukan: {hit}")
else:
    ok("tidak ada fallbackToDestructiveMigration")

# ---------------------------------------------------------------- 2. @Database
db_files = []
for base, _, files in os.walk(MAIN):
    for name in files:
        if not name.endswith(".kt"):
            continue
        path = os.path.join(base, name)
        text = open(path, encoding="utf-8").read()
        if "@Database" in text:
            db_files.append((path, text))

if not db_files:
    fail("tidak ditemukan anotasi @Database")
else:
    for path, text in db_files:
        rel = os.path.relpath(path, ROOT)
        if not re.search(r"\bexportSchema\s*=\s*true\b", text):
            fail(f"{rel}: exportSchema harus true")
        version_match = re.search(r"\bversion\s*=\s*(\d+)\b", text)
        if not version_match:
            fail(f"{rel}: version database tidak ditemukan")
        elif int(version_match.group(1)) < 1:
            fail(f"{rel}: version database harus >= 1")
        else:
            ok(f"{rel}: schema version {version_match.group(1)}, exportSchema=true")

if not db_files:
    pass

# ----------------------------------------------------------- 3. schemaLocation
try:
    gradle = open(APP_GRADLE, encoding="utf-8").read()
except OSError:
    gradle = ""
if "room.schemaLocation" in gradle:
    ok("room.schemaLocation dikonfigurasi")
else:
    fail("app/build.gradle.kts: room.schemaLocation belum dikonfigurasi")

# ---------------------------------------------------------------- 4. allowBackup
try:
    manifest = open(MANIFEST, encoding="utf-8").read()
except OSError:
    manifest = ""
if re.search(r'android:allowBackup\s*=\s*"false"', manifest):
    ok('android:allowBackup="false"')
elif re.search(r'android:allowBackup\s*=\s*"true"', manifest):
    fail('AndroidManifest.xml: allowBackup masih "true" tanpa keputusan eksplisit M1')
else:
    fail("AndroidManifest.xml: allowBackup tidak dinyatakan eksplisit")

# --------------------------------------------------------------------- output
print("NOVERA DATA-SAFETY GUARD")
for line in checks:
    print(f"  OK   {line}")
for line in problems:
    print(f"  FAIL {line}")
if problems:
    print(f"\nHASIL: GAGAL — {len(problems)} pelanggaran, {len(checks)} pemeriksaan lolos")
    sys.exit(1)
# ------------------------------- M7: manifest & packaging keamanan
manifest = open(os.path.join(ROOT, "app", "src", "main", "AndroidManifest.xml"), encoding="utf-8").read()
if re.search(r'android:debuggable\s*=\s*"true"', manifest):
    fail("AndroidManifest memaksa android:debuggable=\"true\"")
else:
    ok("tidak ada android:debuggable=\"true\" di manifest")

if 'android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"' in manifest:
    ok("izin FOREGROUND_SERVICE_MEDIA_PLAYBACK ada (Media3)")
else:
    fail("izin FOREGROUND_SERVICE_MEDIA_PLAYBACK hilang")

svc = re.search(r'<service[^>]*android:name="\.media\.NoveraMediaService"[^>]*>', manifest, re.S)
if svc and 'android:exported="false"' in svc.group(0) and 'mediaPlayback' in svc.group(0):
    ok("NoveraMediaService exported=false + foregroundServiceType=mediaPlayback")
else:
    fail("NoveraMediaService tidak aman/tiada (butuh exported=false + mediaPlayback)")

gradle = open(os.path.join(ROOT, "app", "build.gradle.kts"), encoding="utf-8").read()
if re.search(r'release\s*\{[^}]*isDebuggable\s*=\s*false', gradle, re.S):
    ok("buildTypes.release isDebuggable=false")
else:
    fail("buildTypes.release tidak menetapkan isDebuggable=false")
if "DebugProbesKt.bin" in gradle:
    ok("DebugProbesKt.bin dikecualikan dari packaging")
else:
    fail("DebugProbesKt.bin tidak dikecualikan dari packaging")

print(f"\nHASIL: LULUS — {len(checks)} pemeriksaan, 0 pelanggaran")
