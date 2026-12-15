#!/usr/bin/env python3
"""
Novera UI-contract guard (M1).

Melindungi keputusan owner:
  1. FAB + BottomSheet inline di MainActivity.kt adalah referensi R6; tidak boleh
     diganti diam-diam menjadi file/branch lain.
  2. 20 layar Music tetap ada; foundation M1 tidak boleh menghapus/menambah layar
     tanpa keputusan milestone.
  3. M1 belum boleh me-wire layar Music/UI ke repository Room/DataStore; wiring
     adalah M3. Import repository di `ui/` akan menggagalkan guard ini.

Pemakaian: python3 tools/check_ui_contract.py [root_proyek]
Exit code: 1 bila ada pelanggaran, 0 bila LULUS.
"""
import glob
import os
import re
import sys

ROOT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else ".")
MAIN_ACTIVITY = os.path.join(ROOT, "app", "src", "main", "java", "com", "novera", "app", "ui", "main", "MainActivity.kt")
MAIN_LAYOUT = os.path.join(ROOT, "app", "src", "main", "res", "layout", "activity_main.xml")
MUSIC_DIR = os.path.join(ROOT, "app", "src", "main", "java", "com", "novera", "app", "ui", "music")

problems = []
checks = []


def fail(msg):
    problems.append(msg)


def ok(msg):
    checks.append(msg)


def read(path):
    try:
        return open(path, encoding="utf-8").read()
    except OSError:
        return ""


# ---------------------------------------------------------- 1. FAB referensi R6
activity = read(MAIN_ACTIVITY)
if not activity:
    fail("MainActivity.kt tidak ditemukan")
else:
    fab_checks = [
        (r"findViewById<ImageButton>\(R\.id\.fab\)\.setOnClickListener\s*\{\s*fabMenu\(\)\s*\}",
         "FAB memanggil fabMenu() inline"),
        (r"private\s+fun\s+fabMenu\(\)", "fungsi fabMenu() ada"),
        (r"BottomSheetDialog\(this\)", "BottomSheetDialog inline dipakai"),
        (r'item\("Buat Series"', "menu Buat Series ada"),
        (r'item\("Buat Catatan"', "menu Buat Catatan ada"),
        (r'item\("Buat Volume"', "menu Buat Volume ada"),
    ]
    for pattern, label in fab_checks:
        if re.search(pattern, activity):
            ok(f"MainActivity: {label}")
        else:
            fail(f"MainActivity: {label} hilang — FAB R6 berubah")

layout = read(MAIN_LAYOUT)
if re.search(r'android:id="@\+id/fab"', layout):
    ok("activity_main.xml: id fab ada")
else:
    fail("activity_main.xml: id fab hilang")

# ------------------------------------------------------- 2. jumlah layar Music
music_files = sorted(glob.glob(os.path.join(MUSIC_DIR, "*Activity.kt")))
music_activities = []
for path in music_files:
    text = read(path)
    if re.search(r"^class\s+\w+Activity\b", text, flags=re.M):
        music_activities.append(os.path.basename(path))
if len(music_activities) == 20:
    ok("20 layar Music tetap ada")
else:
    fail(
        "jumlah layar Music berubah: "
        f"{len(music_activities)} (diharapkan 20). "
        "Perbarui guard ini hanya dengan keputusan milestone yang eksplisit."
    )

# ------------------------------------- 3. batas M1: belum ada wiring UI ke repo
ui_dir = os.path.join(ROOT, "app", "src", "main", "java", "com", "novera", "app", "ui")
repo_imports = []
for path in glob.glob(os.path.join(ui_dir, "**", "*.kt"), recursive=True):
    text = read(path)
    if re.search(
        r"^import\s+com\.novera\.app\.data\.(repository|prefs|db)\.",
        text,
        flags=re.M,
    ):
        repo_imports.append(os.path.relpath(path, ROOT))
if repo_imports:
    for path in repo_imports:
        fail(f"wiring repository di UI belum diizinkan pada M1: {path}")
else:
    ok("tidak ada wiring Room/DataStore di UI (M1 boundary)")

# --------------------------------------------------------------------- output
print("NOVERA UI-CONTRACT GUARD")
for line in checks:
    print(f"  OK   {line}")
for line in problems:
    print(f"  FAIL {line}")
if problems:
    print(f"\nHASIL: GAGAL — {len(problems)} pelanggaran, {len(checks)} pemeriksaan lolos")
    sys.exit(1)
print(f"\nHASIL: LULUS — {len(checks)} pemeriksaan, 0 pelanggaran")
