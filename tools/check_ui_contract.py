#!/usr/bin/env python3
"""
Novera UI-contract guard (M1).

Melindungi keputusan owner:
  1. FAB + menu inline di MainActivity.kt adalah referensi R6; tidak boleh
     diganti diam-diam menjadi file/branch lain. Menu FAB memakai PopupMenu
     (bottom sheet programatik sebelumnya tampil kosong di perangkat pengguna).
  2. 20 layar Music tetap ada; foundation M1 tidak boleh menghapus/menambah layar
     tanpa keputusan milestone.
  3. Batas lapisan (M2/M3): layar boleh memakai `data.NovelStore` dan
     `util.MusicPrefs` (jembatan resmi), TETAPI tidak boleh mengimpor repository,
     DAO, entity, atau DataStore langsung. Tulis data dari UI lewat store/prefs.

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
        (r"findViewById<ImageButton>\(R\.id\.fab\)\.setOnClickListener\s*\{\s*v\s*->\s*fabMenu\(v\)\s*\}",
         "FAB memanggil fabMenu(anchor) inline"),
        (r"private\s+fun\s+fabMenu\(anchor:\s*View\)", "fungsi fabMenu(anchor) ada"),
        (r"PopupMenu\(this,\s*anchor\)", "menu FAB memakai PopupMenu"),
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

# ----------------------- 3. batas lapisan: UI hanya lewat NovelStore/MusicPrefs
ui_dir = os.path.join(ROOT, "app", "src", "main", "java", "com", "novera", "app", "ui")
repo_imports = []
for path in glob.glob(os.path.join(ui_dir, "**", "*.kt"), recursive=True):
    text = read(path)
    if re.search(
        r"^import\s+com\.novera\.app\.data\.(repository|db|prefs)\.",
        text,
        flags=re.M,
    ):
        repo_imports.append(os.path.relpath(path, ROOT))
if repo_imports:
    for path in repo_imports:
        fail(f"UI mengimpor repository/DB/DataStore langsung (pakai NovelStore): {path}")
else:
    ok("UI hanya memakai NovelStore/MusicPrefs (tidak impor repository langsung)")

# ---------------------------- 4. layar novel tidak lagi membaca MockData.world
mock_users = []
for path in glob.glob(os.path.join(ui_dir, "**", "*.kt"), recursive=True):
    text = read(path)
    if re.search(r"MockData\.world", text):
        mock_users.append(os.path.relpath(path, ROOT))
if mock_users:
    for path in mock_users:
        fail(f"layar masih memakai MockData.world (M2: pakai NovelStore): {path}")
else:
    ok("layar novel memakai NovelStore, bukan MockData.world")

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
