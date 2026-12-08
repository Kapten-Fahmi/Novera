#!/usr/bin/env python3
"""
Novera static preflight audit (tanpa Gradle/Kotlin compiler).

Memeriksa secara heuristik:
  1. XML well-formed (layout, drawable, values, manifest)
  2. Referensi R.<type>.<name> di Kotlin vs resource yang ada
  3. Referensi @type/name dan ?attr/name di XML vs resource yang ada
  4. Import Kotlin yang hilang (kelas proyek, kelas framework yang dikenal, fungsi top-level)
  5. R.id di tiap file Kotlin vs id pada layout yang di-inflate file tsb
  6. Kelas custom view / fragment di layout, kelas di Manifest
  7. Keseimbangan kurung Kotlin
  8. Warna hex hard-coded di layout/Kotlin

PENTING: ini BUKAN pengganti build Gradle. Skrip ini tidak dapat memeriksa tipe,
overload, nullability, atau atribut XML. Build resmi tetap lewat ./gradlew.

Pemakaian:  python3 tools/static_audit.py [root_proyek]   (default: direktori kerja)
Exit code:  1 bila ada temuan BLOCKER, 0 bila tidak ada.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

ROOT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else ".")
MAIN = os.path.join(ROOT, "app", "src", "main")
RES = os.path.join(MAIN, "res")
SRC = os.path.join(MAIN, "java")
MANIFEST = os.path.join(MAIN, "AndroidManifest.xml")

blockers, warnings = [], []


def blk(msg):
    blockers.append(msg)


def warn(msg):
    warnings.append(msg)


def rel(p):
    return os.path.relpath(p, ROOT)


# ------------------------------------------------------------------ 1. XML
xml_files = []
for base, _, files in os.walk(MAIN):
    for f in files:
        if f.endswith(".xml"):
            xml_files.append(os.path.join(base, f))
for p in sorted(xml_files):
    try:
        ET.parse(p)
    except ET.ParseError as e:
        blk(f"XML tidak well-formed: {rel(p)}: {e}")

# --------------------------------------------------------- 2. resource index
res = defaultdict(set)  # type -> {normalized names}
VALUE_TAGS = {
    "string": "string", "color": "color", "dimen": "dimen", "integer": "integer",
    "bool": "bool", "style": "style", "string-array": "array", "integer-array": "array",
    "array": "array", "plurals": "plurals", "attr": "attr", "drawable": "drawable",
}
custom_attrs = set()


def norm(n):
    return n.replace(".", "_")


for d in sorted(os.listdir(RES)):
    full = os.path.join(RES, d)
    if not os.path.isdir(full):
        continue
    rtype = d.split("-")[0]
    if rtype == "values":
        for f in os.listdir(full):
            if not f.endswith(".xml"):
                continue
            try:
                root = ET.parse(os.path.join(full, f)).getroot()
            except ET.ParseError:
                continue
            for el in root:
                name = el.get("name")
                if not name:
                    continue
                if el.tag == "item" and el.get("type"):
                    res[el.get("type")].add(norm(name))
                elif el.tag == "declare-styleable":
                    for a in el:
                        if a.get("name"):
                            custom_attrs.add(norm(a.get("name")))
                            res["attr"].add(norm(a.get("name")))
                elif el.tag in VALUE_TAGS:
                    res[VALUE_TAGS[el.tag]].add(norm(name))
                    if el.tag == "attr":
                        custom_attrs.add(norm(name))
    else:
        for f in os.listdir(full):
            stem = os.path.splitext(f)[0]
            res[rtype].add(norm(stem))
            # file di color/ juga adalah resource bertipe color; drawable-* sudah tergabung
# ids
id_decl = set()
layout_ids = {}      # layout name -> set(ids)
layout_includes = {}  # layout name -> set(layout names)
layout_files = {}
for p in xml_files:
    txt = open(p, encoding="utf-8").read()
    for m in re.finditer(r"@\+id/([\w]+)", txt):
        id_decl.add(m.group(1))
    parts = rel(p).split(os.sep)
    if "layout" in parts[-2] and parts[-2].startswith("layout"):
        name = os.path.splitext(parts[-1])[0]
        layout_files[name] = p
        layout_ids[name] = set(re.findall(r"@\+id/(\w+)", txt))
        inc = set(re.findall(r'<include[^>]*layout="@layout/(\w+)"', txt))
        inc |= set(re.findall(r'android:layout="@layout/(\w+)"', txt))
        layout_includes[name] = inc
res["id"] = set(id_decl)
menu_ids = set()
_menu_dir = os.path.join(RES, "menu")
if os.path.isdir(_menu_dir):
    for _f in os.listdir(_menu_dir):
        menu_ids |= set(re.findall(r"@\+id/(\w+)", open(os.path.join(_menu_dir, _f), encoding="utf-8").read()))


def layout_closure(name, seen=None):
    seen = seen if seen is not None else set()
    if name in seen or name not in layout_ids:
        return set()
    seen.add(name)
    ids = set(layout_ids[name])
    for inc in layout_includes.get(name, ()):
        ids |= layout_closure(inc, seen)
    return ids


# ------------------------------------------------- 3. XML @refs / ?attr refs
KNOWN_ATTR_PREFIXES = ()  # atribut tema Material/AppCompat diperiksa manual
attr_refs = defaultdict(set)
ref_re = re.compile(r"@(\+?)([a-z]+)/([\w.]+)")
for p in sorted(xml_files):
    txt = open(p, encoding="utf-8").read()
    # hapus komentar XML agar referensi di komentar tidak dihitung
    txt_nc = re.sub(r"<!--.*?-->", lambda m: re.sub(r"[^\n]", " ", m.group(0)), txt, flags=re.S)
    for m in ref_re.finditer(txt_nc):
        plus, rtype, name = m.groups()
        if txt_nc[max(0, m.start() - 8):m.start()].endswith("android:") or "@android:" in txt_nc[max(0, m.start() - 1):m.end()]:
            continue
        if plus:
            continue
        if rtype in ("null", "empty", "undefined"):
            continue
        if rtype == "android":
            continue
        n = norm(name)
        if rtype not in res:
            warn(f"Tipe resource tak dikenal @{rtype}/{name} di {rel(p)}")
            continue
        if n not in res[rtype]:
            line = txt_nc[:m.start()].count("\n") + 1
            blk(f"Resource hilang @{rtype}/{name} dirujuk di {rel(p)}:{line}")
    for m in re.finditer(r"\?(?!android:)attr/([\w.]+)", txt_nc):
        attr_refs[m.group(1)].add(rel(p))

# --------------------------------------------------- Kotlin source stripping


def strip_kotlin(s):
    n = len(s)

    def code(i, in_tpl):
        out = []
        depth = 0
        while i < n:
            c = s[i]
            two = s[i:i + 2]
            if two == "//":
                j = s.find("\n", i)
                j = n if j < 0 else j
                out.append(" " * (j - i))
                i = j
                continue
            if two == "/*":
                d, j = 1, i + 2
                while j < n and d > 0:
                    if s[j:j + 2] == "/*":
                        d += 1
                        j += 2
                    elif s[j:j + 2] == "*/":
                        d -= 1
                        j += 2
                    else:
                        j += 1
                out.append(re.sub(r"[^\n]", " ", s[i:j]))
                i = j
                continue
            if s[i:i + 3] == '"""':
                j = i + 3
                out.append('  "')
                while j < n and s[j:j + 3] != '"""':
                    if s[j] == "$" and s[j + 1:j + 2] == "{":
                        inner, j = code(j + 2, True)
                        out.append(" " + inner + " ")
                    else:
                        out.append("\n" if s[j] == "\n" else " ")
                        j += 1
                out.append('"  ')
                i = j + 3
                continue
            if c == '"':
                j = i + 1
                out.append('"')
                while j < n and s[j] != '"':
                    if s[j] == "\\":
                        out.append("  ")
                        j += 2
                        continue
                    if s[j] == "$" and s[j + 1:j + 2] == "{":
                        inner, j = code(j + 2, True)
                        out.append(" " + inner + " ")
                        continue
                    if s[j] == "$" and re.match(r"[A-Za-z_]", s[j + 1:j + 2] or ""):
                        m = re.match(r"\$([A-Za-z_]\w*)", s[j:])
                        out.append(" " + m.group(1) + " ")
                        j += len(m.group(0))
                        continue
                    out.append("\n" if s[j] == "\n" else " ")
                    j += 1
                out.append('"')
                i = j + 1
                continue
            if c == "'":
                m = re.match(r"'(\\u[0-9a-fA-F]{4}|\\.|[^'\\])'", s[i:])
                if m:
                    out.append(" " * len(m.group(0)))
                    i += len(m.group(0))
                    continue
            if in_tpl:
                if c == "{":
                    depth += 1
                elif c == "}":
                    if depth == 0:
                        return "".join(out), i + 1
                    depth -= 1
            out.append(c)
            i += 1
        return "".join(out), i

    return code(0, False)[0]


kt_files = []
for base, _, files in os.walk(SRC):
    for f in files:
        if f.endswith(".kt"):
            kt_files.append(os.path.join(base, f))
kt_files.sort()

raw, code_of, pkg_of, imports_of = {}, {}, {}, {}
for p in kt_files:
    t = open(p, encoding="utf-8").read()
    raw[p] = t
    code_of[p] = strip_kotlin(t)
    m = re.search(r"^package\s+([\w.]+)", t, re.M)
    pkg_of[p] = m.group(1) if m else ""
    imps = {}
    wild = set()
    for im in re.finditer(r"^import\s+([\w.]+(?:\.\*)?)(?:\s+as\s+(\w+))?\s*$", t, re.M):
        fq, alias = im.group(1), im.group(2)
        if fq.endswith(".*"):
            wild.add(fq[:-2])
        else:
            imps[alias or fq.split(".")[-1]] = fq
    imports_of[p] = (imps, wild)

# ----------------------------------------------- 2b. R.* in Kotlin vs resources
r_re = re.compile(r"(?<![\w.])R\.([a-z]+)\.(\w+)")
for p in kt_files:
    c = code_of[p]
    for m in r_re.finditer(c):
        rtype, name = m.groups()
        line = c[:m.start()].count("\n") + 1
        if rtype not in res:
            if rtype not in ("styleable",):
                warn(f"R.{rtype}.{name} tipe tak dikenal di {rel(p)}:{line}")
            continue
        if name not in res[rtype]:
            blk(f"R.{rtype}.{name} tidak ada resource-nya ({rel(p)}:{line})")
    # R dipakai tapi tidak diimpor
    if re.search(r"(?<![\w.])R\.[a-z]+\.", c):
        if "R" not in imports_of[p][0] and pkg_of[p] != "com.novera.app":
            blk(f"'R' dipakai tanpa import com.novera.app.R: {rel(p)}")

# ------------------------------- 4. Kotlin: import yang hilang (heuristik)
KOTLIN_DEFAULT = set("""
String Int Long Double Float Boolean Char Byte Short Any Unit Nothing List MutableList Map MutableMap
Set MutableSet Collection MutableCollection Iterable MutableIterable Iterator Pair Triple Array IntArray
LongArray BooleanArray CharArray FloatArray DoubleArray Exception RuntimeException Throwable Error
StringBuilder Math Runnable Regex Comparator Sequence Number Result Lazy Thread System Integer Character
Class Enum Comparable CharSequence IllegalArgumentException IllegalStateException NullPointerException
NumberFormatException UnsupportedOperationException IndexOutOfBoundsException ClassCastException
Override Suppress JvmStatic JvmField JvmOverloads JvmName Deprecated Throws Volatile Synchronized
Process Object Void Nullable Float Double Boolean Byte Short Long CharSequence Appendable Iterable
ArrayList HashMap HashSet LinkedHashMap LinkedHashSet Collections StringBuffer AssertionError
Companion Triple Function Lambda OptIn RequiresApi Unit
""".split())

KNOWN_FRAMEWORK = {
    "View": "android.view.View", "ViewGroup": "android.view.ViewGroup",
    "LayoutInflater": "android.view.LayoutInflater", "Gravity": "android.view.Gravity",
    "MotionEvent": "android.view.MotionEvent", "KeyEvent": "android.view.KeyEvent",
    "Window": "android.view.Window", "WindowManager": "android.view.WindowManager",
    "Menu": "android.view.Menu", "MenuItem": "android.view.MenuItem",
    "TextView": "android.widget.TextView", "EditText": "android.widget.EditText",
    "ImageView": "android.widget.ImageView", "ImageButton": "android.widget.ImageButton",
    "Button": "android.widget.Button", "LinearLayout": "android.widget.LinearLayout",
    "FrameLayout": "android.widget.FrameLayout", "RelativeLayout": "android.widget.RelativeLayout",
    "ScrollView": "android.widget.ScrollView", "HorizontalScrollView": "android.widget.HorizontalScrollView",
    "ProgressBar": "android.widget.ProgressBar", "CheckBox": "android.widget.CheckBox",
    "Switch": "android.widget.Switch", "RadioButton": "android.widget.RadioButton",
    "RadioGroup": "android.widget.RadioGroup", "Spinner": "android.widget.Spinner",
    "ViewFlipper": "android.widget.ViewFlipper", "Toast": "android.widget.Toast",
    "ArrayAdapter": "android.widget.ArrayAdapter", "AdapterView": "android.widget.AdapterView",
    "Space": "android.widget.Space", "SeekBar": "android.widget.SeekBar",
    "Intent": "android.content.Intent", "Context": "android.content.Context",
    "Bundle": "android.os.Bundle", "Handler": "android.os.Handler", "Looper": "android.os.Looper",
    "Build": "android.os.Build", "Uri": "android.net.Uri", "Color": "android.graphics.Color",
    "Typeface": "android.graphics.Typeface", "Canvas": "android.graphics.Canvas",
    "Paint": "android.graphics.Paint", "Path": "android.graphics.Path", "Rect": "android.graphics.Rect",
    "RectF": "android.graphics.RectF", "Drawable": "android.graphics.drawable.Drawable",
    "GradientDrawable": "android.graphics.drawable.GradientDrawable",
    "ColorDrawable": "android.graphics.drawable.ColorDrawable",
    "LinearGradient": "android.graphics.LinearGradient", "Shader": "android.graphics.Shader",
    "Spannable": "android.text.Spannable", "SpannableString": "android.text.SpannableString",
    "SpannableStringBuilder": "android.text.SpannableStringBuilder", "Editable": "android.text.Editable",
    "TextWatcher": "android.text.TextWatcher", "InputType": "android.text.InputType",
    "StyleSpan": "android.text.style.StyleSpan", "UnderlineSpan": "android.text.style.UnderlineSpan",
    "BackgroundColorSpan": "android.text.style.BackgroundColorSpan",
    "ForegroundColorSpan": "android.text.style.ForegroundColorSpan",
    "TypedValue": "android.util.TypedValue", "AttributeSet": "android.util.AttributeSet",
    "Log": "android.util.Log", "SharedPreferences": "android.content.SharedPreferences",
    "AppCompatActivity": "androidx.appcompat.app.AppCompatActivity",
    "AppCompatDelegate": "androidx.appcompat.app.AppCompatDelegate",
    "AlertDialog": "androidx.appcompat.app.AlertDialog", "Fragment": "androidx.fragment.app.Fragment",
    "ContextCompat": "androidx.core.content.ContextCompat", "ViewCompat": "androidx.core.view.ViewCompat",
    "WindowCompat": "androidx.core.view.WindowCompat",
    "RecyclerView": "androidx.recyclerview.widget.RecyclerView",
    "LinearLayoutManager": "androidx.recyclerview.widget.LinearLayoutManager",
    "GridLayoutManager": "androidx.recyclerview.widget.GridLayoutManager",
    "TabLayout": "com.google.android.material.tabs.TabLayout",
    "BottomNavigationView": "com.google.android.material.bottomnavigation.BottomNavigationView",
    "BottomSheetDialog": "com.google.android.material.bottomsheet.BottomSheetDialog",
    "MaterialButton": "com.google.android.material.button.MaterialButton",
    "Snackbar": "com.google.android.material.snackbar.Snackbar",
    "ConstraintLayout": "androidx.constraintlayout.widget.ConstraintLayout",
    "Dialog": "android.app.Dialog", "Activity": "android.app.Activity",
    "InputMethodManager": "android.view.inputmethod.InputMethodManager",
    "Locale": "java.util.Locale", "Date": "java.util.Date", "Calendar": "java.util.Calendar",
    "UUID": "java.util.UUID", "SimpleDateFormat": "java.text.SimpleDateFormat",
    "DecimalFormat": "java.text.DecimalFormat", "DecimalFormatSymbols": "java.text.DecimalFormatSymbols",
}

# deklarasi proyek: nama -> set(package)
decl = defaultdict(set)
top_funs = defaultdict(set)   # nama fun top-level -> {(pkg, is_ext)}
for p in kt_files:
    c = code_of[p]
    for m in re.finditer(r"\b(?:class|object|interface|typealias)\s+([A-Z]\w*)", c):
        decl[m.group(1)].add(pkg_of[p])
    for m in re.finditer(r"^(?:internal\s+|public\s+|inline\s+)*fun\s+(?:<[^>]+>\s*)?(?:([\w.<>?]+)\.)?(\w+)\s*\(", c, re.M):
        top_funs[m.group(2)].add((pkg_of[p], bool(m.group(1))))

all_imported = {}
for p in kt_files:
    for k, v in imports_of[p][0].items():
        all_imported.setdefault(k, set()).add(v)

ident_re = re.compile(r"(?<![\w.@])([A-Z][a-z]\w*)\b")
for p in kt_files:
    c = code_of[p]
    imps, wild = imports_of[p]
    pkg = pkg_of[p]
    # tanggalkan baris import/package dari analisis
    body = "\n".join("" if re.match(r"\s*(import|package)\s", ln) else ln for ln in c.split("\n"))
    declared_here = set(re.findall(r"\b(?:class|object|interface|typealias)\s+([A-Z]\w*)", body))
    # parameter tipe generik (mis. <T : Foo>) tidak relevan karena 1 huruf
    seen = {}
    for m in ident_re.finditer(body):
        name = m.group(1)
        if name in seen:
            continue
        seen[name] = body[:m.start()].count("\n") + 1
    for name, line in seen.items():
        if name in imps or name in declared_here or name in KOTLIN_DEFAULT:
            continue
        # sepaket
        if pkg in decl.get(name, ()):
            continue
        # impor wildcard yang menjangkau kelas ini
        fq_guess = KNOWN_FRAMEWORK.get(name)
        if fq_guess and fq_guess.rsplit(".", 1)[0] in wild:
            continue
        if name in decl:
            blk(f"Import hilang: '{name}' (proyek: {sorted(decl[name])[0]}.{name}) dipakai di {rel(p)}:{line}")
        elif name in KNOWN_FRAMEWORK:
            blk(f"Import hilang: '{name}' (tambah: import {KNOWN_FRAMEWORK[name]}) di {rel(p)}:{line}")
        elif name in all_imported:
            blk(f"Import hilang: '{name}' (diimpor file lain sbg {sorted(all_imported[name])[0]}) di {rel(p)}:{line}")
        else:
            warn(f"Identifier tipe tak terselesaikan (periksa manual): '{name}' di {rel(p)}:{line}")

# fungsi top-level proyek yang dipakai lintas paket tanpa import
for p in kt_files:
    c = code_of[p]
    imps, wild = imports_of[p]
    pkg = pkg_of[p]
    for fname, defs in top_funs.items():
        for dpkg, is_ext in defs:
            if dpkg == pkg:
                continue
            pat = (r"\.%s\s*\(" if is_ext else r"(?<![\w.])%s\s*\(") % re.escape(fname)
            if re.search(pat, c):
                if fname in imps or dpkg in wild:
                    continue
                # nama yang sama mungkin metode lain; tandai sebagai peringatan keras
                warn(f"Fungsi top-level '{dpkg}.{fname}' mungkin dipakai tanpa import di {rel(p)}")

# ----------------------------- 5. R.id vs layout yang di-inflate per file
for p in kt_files:
    c = code_of[p]
    layouts = set(m.group(1) for m in re.finditer(r"R\.layout\.(\w+)", c))
    ids_used = set(m.group(1) for m in re.finditer(r"(?<![\w.])R\.id\.(\w+)", c))
    if not ids_used:
        continue
    avail = set()
    for l in layouts:
        avail |= layout_closure(l)
    # menu ids
    for mname in set(m.group(1) for m in re.finditer(r"R\.menu\.(\w+)", c)):
        mp = os.path.join(RES, "menu", mname + ".xml")
        if os.path.exists(mp):
            avail |= set(re.findall(r"@\+id/(\w+)", open(mp, encoding="utf-8").read()))
    missing = sorted(i for i in ids_used if i not in avail)
    if missing:
        if i := [x for x in missing if x not in id_decl]:
            blk(f"R.id tidak ada di layout manapun: {i} ({rel(p)})")
        others = [x for x in missing if x in id_decl and x not in menu_ids]
        if others:
            warn(f"R.id ada di layout lain tapi bukan layout yang di-inflate file ini "
                 f"({', '.join(sorted(layouts)) or 'tanpa layout'}): {rel(p)} -> {', '.join(others)}")

# -------------------------- 6. custom view/fragment di layout, kelas manifest
class_decl_fq = set()
for p in kt_files:
    for m in re.finditer(r"\b(?:class|object)\s+([A-Z]\w*)", code_of[p]):
        class_decl_fq.add(f"{pkg_of[p]}.{m.group(1)}")
for name, p in layout_files.items():
    txt = open(p, encoding="utf-8").read()
    for m in re.finditer(r"<([a-z][\w]*(?:\.[\w]+)+)[\s/>]", txt):
        tag = m.group(1)
        if tag.startswith(("com.novera.", )):
            if tag not in class_decl_fq:
                blk(f"Custom view tidak ditemukan: <{tag}> di {rel(p)}")
    for m in re.finditer(r'android:name="([\w.]+)"', txt):
        v = m.group(1)
        if v.startswith("com.novera.") and v not in class_decl_fq:
            blk(f"Class fragment tidak ditemukan: {v} di {rel(p)}")
mtxt = open(MANIFEST, encoding="utf-8").read()
for m in re.finditer(r'<(activity|application|service|receiver|provider)[^>]*android:name="(\.?[\w.]+)"', mtxt):
    n = m.group(2)
    fq = "com.novera.app" + n if n.startswith(".") else n
    if fq not in class_decl_fq:
        blk(f"Manifest merujuk class yang tidak ada: {n}")
n_activities = len(re.findall(r"<activity\b", mtxt))

# ------------------------------------------------ 7. keseimbangan kurung
for p in kt_files:
    c = code_of[p]
    for o, cl in ("{}", "()", "[]"):
        if c.count(o) != c.count(cl):
            blk(f"Kurung tidak seimbang '{o}{cl}' ({c.count(o)} vs {c.count(cl)}) di {rel(p)}")

# ------------------------------------------------ 8. warna hex hard-coded
hex_re = re.compile(r"#[0-9A-Fa-f]{6,8}\b|0x[Ff][Ff][0-9A-Fa-f]{6}|Color\.parseColor")
hard = []
for p in kt_files:
    for m in hex_re.finditer(code_of[p]):
        hard.append((rel(p), code_of[p][:m.start()].count("\n") + 1))
for name, p in layout_files.items():
    t = re.sub(r"<!--.*?-->", "", open(p, encoding="utf-8").read(), flags=re.S)
    for m in re.finditer(r'"#[0-9A-Fa-f]{3,8}"', t):
        hard.append((rel(p), t[:m.start()].count("\n") + 1))
if hard:
    warn(f"Warna hex hard-coded di layout/Kotlin: {len(hard)} lokasi, contoh: " +
         "; ".join(f"{f}:{l}" for f, l in hard[:6]))

# ?attr yang bukan atribut proyek (untuk dicek manual)
non_custom = sorted(a for a in attr_refs if norm(a) not in custom_attrs)


# ------------------------------------- 9. anggota objek proyek (Obj.member)
def body_of(code, header_re):
    m = re.search(header_re, code)
    if not m:
        return None
    i = code.find("{", m.end())
    if i < 0:
        return ""
    d, j = 0, i
    while j < len(code):
        if code[j] == "{":
            d += 1
        elif code[j] == "}":
            d -= 1
            if d == 0:
                return code[i + 1:j]
        j += 1
    return code[i + 1:]


singleton_members = {}
for p in kt_files:
    c = code_of[p]
    for m in re.finditer(r"(?<![\w.])object\s+([A-Z]\w*)\b", c):
        name = m.group(1)
        b = body_of(c[m.start():], r"object\s+" + name + r"\b")
        if b is None:
            continue
        mem = set(re.findall(r"\bfun\s+(?:<[^>]+>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(", b))
        mem |= set(re.findall(r"\b(?:val|var)\s+(?:[\w.<>?]+\.)?(\w+)\b", b))
        mem |= set(re.findall(r"\b(?:class|object|interface)\s+([A-Z]\w*)", b))
        singleton_members[name] = mem
for p in kt_files:
    c = code_of[p]
    for obj, mem in singleton_members.items():
        for m in re.finditer(r"(?<![\w.])" + obj + r"\.(\w+)", c):
            if m.group(1) not in mem and m.group(1) not in ("INSTANCE",):
                line = c[:m.start()].count("\n") + 1
                blk(f"Anggota tidak ada: {obj}.{m.group(1)} di {rel(p)}:{line}")

# ------------------------- 10. pemanggilan fungsi tanpa penerima yang tak dikenal
KW = set("if for while when catch return fun super this constructor init else try throw do in is as".split())
STD = set("""
listOf mutableListOf emptyList arrayListOf mapOf mutableMapOf emptyMap setOf mutableSetOf emptySet
arrayOf intArrayOf booleanArrayOf floatArrayOf charArrayOf run let apply also with repeat maxOf minOf
println print require check requireNotNull checkNotNull error lazy buildString to listOfNotNull lazyOf
mapOfNotNull sequenceOf generateSequence setOf pairOf assert TODO synchronized runCatching use
getString getColor getDrawable getSystemService getSharedPreferences startActivity startActivityForResult
finish findViewById setContentView runOnUiThread onBackPressed getIntent getResources getTheme
getApplicationContext getAssets getPackageName getText obtainStyledAttributes setResult overridePendingTransition
requireActivity requireContext requireView getActivity getContext setTheme isFinishing recreate
getLayoutInflater getWindow getSupportFragmentManager getOnBackPressedDispatcher
""".split())
declared_funs = set()
for p in kt_files:
    declared_funs |= set(re.findall(r"\bfun\s+(?:<[^>]+>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(", code_of[p]))
call_re = re.compile(r"(?<![\w.@])([a-z]\w*)\s*(?:\(|\s*\{)")
unknown_calls = defaultdict(list)
for p in kt_files:
    c = code_of[p]
    local = set(re.findall(r"\b(?:val|var)\s+([a-z]\w*)\b", c))   # lambdas/fungsi lokal bertipe fungsi
    local |= set(re.findall(r"[(,]\s*([a-z]\w*)\s*:\s*\(", c))      # parameter bertipe fungsi
    for m in re.finditer(r"(?<![\w.@])([a-z]\w*)\s*\(", c):
        n = m.group(1)
        if n in KW or n in STD or n in declared_funs or n in local:
            continue
        line = c[:m.start()].count("\n") + 1
        unknown_calls[n].append(f"{os.path.basename(p)}:{line}")
if unknown_calls:
    warn("Pemanggilan fungsi tak terdefinisi di proyek (kemungkinan anggota Android/Kotlin; cek manual): " +
         "; ".join(f"{k}@{v[0]}" for k, v in sorted(unknown_calls.items())))


# ----------- 11. tipe findViewById<T>(R.id.x) vs tag XML (ClassCastException runtime)
PARENT = {
    "Button": "TextView", "EditText": "TextView", "ImageButton": "ImageView", "MaterialButton": "Button",
    "CompoundButton": "Button", "MaterialSwitch": "CompoundButton", "CheckBox": "CompoundButton",
    "RadioButton": "CompoundButton", "Switch": "CompoundButton", "SeekBar": "ProgressBar",
    "ProgressBar": "View", "ImageView": "View", "TextView": "View", "Space": "View", "ViewGroup": "View",
    "LinearLayout": "ViewGroup", "FrameLayout": "ViewGroup", "RelativeLayout": "ViewGroup",
    "ConstraintLayout": "ViewGroup", "RecyclerView": "ViewGroup", "ScrollView": "FrameLayout",
    "HorizontalScrollView": "FrameLayout", "NestedScrollView": "FrameLayout", "CardView": "FrameLayout",
    "MaterialCardView": "CardView", "ViewFlipper": "FrameLayout", "BottomNavigationView": "FrameLayout",
    "TabLayout": "HorizontalScrollView", "Spinner": "ViewGroup", "TextInputLayout": "LinearLayout",
}
# kelas custom proyek: nama -> superclass sederhana
for _p in kt_files:
    for _m in re.finditer(r"\bclass\s+([A-Z]\w*)\s*(?:\([^)]*\))?\s*:\s*([A-Z]\w*)", code_of[_p]):
        PARENT.setdefault(_m.group(1), _m.group(2))


def is_a(child, target):
    seen = set()
    while child and child not in seen:
        if child == target:
            return True
        seen.add(child)
        child = PARENT.get(child)
    return False


id_tags = defaultdict(lambda: defaultdict(set))  # layout -> id -> {tag}
for lname, lp in layout_files.items():
    try:
        root = ET.parse(lp).getroot()
    except ET.ParseError:
        continue
    for el in root.iter():
        rid = el.get("{http://schemas.android.com/apk/res/android}id")
        if rid and rid.startswith("@+id/"):
            id_tags[lname][rid[5:]].add(el.tag.split(".")[-1])


def tags_for(layouts, idn):
    out = set()
    stack, seen = list(layouts), set()
    while stack:
        l = stack.pop()
        if l in seen:
            continue
        seen.add(l)
        out |= id_tags.get(l, {}).get(idn, set())
        stack.extend(layout_includes.get(l, ()))
    return out


fv_re = re.compile(r"findViewById<\s*([\w.]+)\s*>\(\s*R\.id\.(\w+)\s*\)")
for p in kt_files:
    c = code_of[p]
    layouts = set(m.group(1) for m in re.finditer(r"R\.layout\.(\w+)", c))
    for m in fv_re.finditer(c):
        want, idn = m.group(1).split(".")[-1], m.group(2)
        tags = tags_for(layouts, idn)
        if not tags or "include" in tags:
            continue  # tidak ada di layout file ini (dilaporkan pemeriksaan R.id) / <include> = tipe root tak diketahui
        if not any(is_a(t, want) for t in tags):
            line = c[:m.start()].count("\n") + 1
            blk(f"Tipe tidak cocok: findViewById<{want}>(R.id.{idn}) tapi XML = {sorted(tags)} ({rel(p)}:{line}) -> ClassCastException")

# ------------- 12. jumlah argumen pemanggilan fungsi proyek (objek singleton + top-level)
def match_paren(c, i):
    d = 0
    for j in range(i, len(c)):
        if c[j] == "(":
            d += 1
        elif c[j] == ")":
            d -= 1
            if d == 0:
                return j
    return -1


def split_args(sx, generics):
    parts, depth, cur, i = [], 0, [], 0
    while i < len(sx):
        ch = sx[i]
        if ch in "([{":
            depth += 1
        elif ch in ")]}":
            depth -= 1
        elif generics and ch == "<":
            depth += 1
        elif generics and ch == ">" and (i == 0 or sx[i - 1] != "-"):
            depth -= 1
        if ch == "," and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(ch)
        i += 1
    tail = "".join(cur)
    if tail.strip():
        parts.append(tail)
    return [x.strip() for x in parts]


def parse_sig(c, name_pos_end):
    # name_pos_end = indeks '(' pembuka parameter
    e = match_paren(c, name_pos_end)
    if e < 0:
        return None
    params = []
    for part in split_args(c[name_pos_end + 1:e], True):
        vararg = part.startswith("vararg ") or " vararg " in part
        t = re.sub(r"^(vararg|noinline|crossinline)\s+", "", part)
        nm = re.match(r"(\w+)\s*:", t)
        params.append((nm.group(1) if nm else "?", "=" in re.sub(r"->", "", t.split(":", 1)[-1]) and
                       re.search(r"(?<![=!<>])=(?!=)", t) is not None, vararg))
    return params


sigs = defaultdict(list)  # (owner, name) -> [params]
for p in kt_files:
    c = code_of[p]
    for om in re.finditer(r"(?<![\w.])object\s+([A-Z]\w*)\b", c):
        owner = om.group(1)
        b0 = c.find("{", om.end())
        b = body_of(c[om.start():], r"object\s+" + owner + r"\b") or ""
        for fm in re.finditer(r"\bfun\s+(?:<[^>]+>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(", b):
            ps = parse_sig(b, fm.end() - 1)
            if ps is not None:
                sigs[(owner, fm.group(1))].append(ps)
    for fm in re.finditer(r"^fun\s+(?:<[^>]+>\s*)?(?:([\w.<>?]+)\.)?(\w+)\s*\(", c, re.M):
        ps = parse_sig(c, fm.end() - 1)
        if ps is not None:
            owner = "<ext>" if fm.group(1) else "<top>"
            if fm.group(1):
                pass
            sigs[(owner, fm.group(2))].append(ps)


def check_call(p, c, owner, name, argstart):
    e = match_paren(c, argstart)
    if e < 0:
        return
    args = split_args(c[argstart + 1:e], False)
    rest = c[e + 1:e + 40].lstrip()
    trailing = 1 if rest.startswith("{") else 0
    named = [re.match(r"(\w+)\s*=(?!=)", a).group(1) for a in args if re.match(r"(\w+)\s*=(?!=)", a)]
    positional = len(args) - len(named)
    line = c[:argstart].count("\n") + 1
    ok = False
    reasons = []
    for ps in sigs[(owner, name)]:
        total = len(ps)
        has_var = any(v for _, _, v in ps)
        names = [n for n, _, _ in ps]
        supplied_pos = positional + trailing
        if not has_var and supplied_pos > total:
            reasons.append(f"terlalu banyak argumen ({supplied_pos}>{total})")
            continue
        bad = [n for n in named if n not in names]
        if bad:
            reasons.append(f"nama argumen tak dikenal {bad}")
            continue
        # trailing lambda selalu terikat ke parameter TERAKHIR; argumen posisi mengisi dari depan
        covered = set(names[:positional]) | set(named)
        if trailing and names:
            covered.add(names[-1])
        missing = [n for n, d, v in ps if not d and not v and n not in covered]
        if missing:
            reasons.append(f"argumen wajib belum diisi {missing}")
            continue
        ok = True
        break
    if not ok and reasons:
        warn(f"Jumlah/nama argumen mencurigakan: {owner}.{name} di {rel(p)}:{line} -> {reasons[0]}")


for p in kt_files:
    c = code_of[p]
    for (owner, name), _ in list(sigs.items()):
        if owner in ("<top>", "<ext>"):
            pat = (r"(?<![\w.])%s\s*\(" if owner == "<top>" else r"\.%s\s*\(") % re.escape(name)
            for m in re.finditer(pat, c):
                if re.search(r"\bfun\s+(?:[\w.<>?]+\.)?%s\s*$" % re.escape(name), c[max(0, m.start() - 60):m.start() + len(name) + 1]):
                    continue
                check_call(p, c, owner, name, m.end() - 1)
        else:
            for m in re.finditer(r"(?<![\w.])%s\.%s\s*\(" % (owner, re.escape(name)), c):
                check_call(p, c, owner, name, m.end() - 1)

# ------------------------------------------------------------------ laporan
print("=" * 70)
print("NOVERA STATIC AUDIT")
print("=" * 70)
print(f"root          : {ROOT}")
print(f"file Kotlin   : {len(kt_files)}  ({sum(len(raw[p].splitlines()) for p in kt_files)} baris)")
print(f"layout XML    : {len(layout_files)}")
print(f"drawable XML  : {len(res['drawable'])}")
print(f"<activity>    : {n_activities} di Manifest")
print(f"resource      : " + ", ".join(f"{k}={len(v)}" for k, v in sorted(res.items())))
print()
print(f"?attr/ non-proyek (Material/AppCompat, cek manual): {', '.join(non_custom) or '-'}")
print()
print(f"BLOCKER ({len(blockers)}):")
for b in blockers:
    print("  [X]", b)
print()
print(f"PERINGATAN ({len(warnings)}):")
for w in warnings:
    print("  [!]", w if len(w) < 330 else w[:330] + " …")
print()
print("HASIL:", "GAGAL — ada blocker" if blockers else "LULUS pemeriksaan statis (bukan jaminan build berhasil)")
sys.exit(1 if blockers else 0)
