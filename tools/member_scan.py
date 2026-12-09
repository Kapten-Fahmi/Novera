#!/usr/bin/env python3
"""Pemindai anggota model (heuristik): memeriksa 'x.anggota' pada tipe model data Novera
(Series, Volume, Season, Arc, Chapter, Character, ...) di lambda koleksi World, variabel lokal bertipe,
parameter bertipe eksplisit, dan alias world. Mendeteksi 'Unresolved reference' pada anggota yang tidak ada."""
import re, sys, os
root = sys.argv[1] if len(sys.argv) > 1 else "."
sys.argv = ["x", root]
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "static_audit.py"), encoding="utf-8").read()
src = src.split("# ------------------------------------------------------------------ laporan")[0]
ns = {}; exec(compile(src, "lib", "exec"), ns)
code_of, kt_files, rel, match_paren, split_args, body_of = (ns[k] for k in
    ("code_of", "kt_files", "rel", "match_paren", "split_args", "body_of"))

models = [p for p in kt_files if p.endswith("data/Models.kt")][0]
mock = [p for p in kt_files if p.endswith("data/MockData.kt")][0]
mc = code_of[models]
MEMBERS = {}
for m in re.finditer(r"\bdata class\s+(\w+)\s*\(", mc):
    e = match_paren(mc, m.end() - 1)
    MEMBERS[m.group(1)] = set(re.findall(r"\b(?:val|var)\s+(\w+)\s*:", mc[m.end():e]))
COMMON = {"copy", "equals", "hashCode", "toString"} | {f"component{i}" for i in range(1, 25)}
CLS = set(MEMBERS)
wb = body_of(code_of[mock], r"\bclass World\b") or ""
WORLD = set(re.findall(r"\b(?:val|var|fun)\s+(\w+)", wb)) | {"User"}
COLL = {}
for m in re.finditer(r"\bval\s+(\w+)\s*=\s*mutableListOf\(\s*(\w+)\(", wb):
    if m.group(2) in CLS: COLL[m.group(1)] = m.group(2)
for m in re.finditer(r"\bval\s+(\w+)\s*=\s*mutableListOf<(\w+)>", wb):
    if m.group(2) in CLS: COLL[m.group(1)] = m.group(2)
FUNC_LIST = {"visibleSeries": "Series", "volOf": "Volume", "seasonsOf": "Season", "arcsOf": "Arc",
             "chaptersOfVol": "Chapter", "chaptersOfArc": "Chapter", "looseChapters": "Chapter",
             "docsOf": "Chapter", "recentChapters": "Chapter", "orderedDocs": "Chapter", "rosterOf": "VolumeChar"}
FUNC_ONE = {"volume": "Volume", "seriesById": "Series", "season": "Season", "arc": "Arc", "chapter": "Chapter",
            "character": "Character", "prologOf": "Chapter", "epilogOf": "Chapter"}
KEEP = set("filter filterNot sortedBy sortedByDescending sorted sortedWith take drop reversed distinct distinctBy "
           "toList toMutableList takeWhile dropWhile asReversed orEmpty".split())
ONE = set("find firstOrNull first last lastOrNull maxByOrNull minByOrNull single singleOrNull".split())
LAMBDA_FN = set("filter filterNot find firstOrNull first last lastOrNull any all none count sortedBy sortedByDescending "
                "maxByOrNull minByOrNull groupBy map mapNotNull flatMap forEach sumOf indexOfFirst indexOfLast removeAll "
                "partition takeWhile dropWhile associateBy distinctBy maxOfOrNull minOfOrNull filterTo single singleOrNull".split())

def skip_brackets(c, i, o, cl):
    d = 0
    for j in range(i, len(c)):
        d += (c[j] == o) - (c[j] == cl)
        if d == 0: return j
    return len(c) - 1

def analyze_chain(c, i, base_type):
    """c[i:] mulai tepat setelah base. Kembalikan (tipe_akhir, [(T, param, body_start, body_end)])."""
    t, lam = base_type, []
    while i < len(c):
        m = re.match(r"\s*(?:!!|\?)?\s*\.\s*(\w+)", c[i:])
        if not m: break
        fn = m.group(1); j = i + m.end()
        k = re.match(r"\s*", c[j:]).end() + j
        if k < len(c) and c[k] == "(":
            j = skip_brackets(c, k, "(", ")") + 1; k = re.match(r"\s*", c[j:]).end() + j
        if k < len(c) and c[k] == "{":
            e = skip_brackets(c, k, "{", "}")
            if t and fn in LAMBDA_FN:
                pm = re.match(r"\s*(\w+)\s*->", c[k + 1:e])
                lam.append((t[1], pm.group(1) if pm else "it", k + 1, e))
            j = e + 1
        if t:
            if fn in KEEP: pass
            elif fn in ONE: t = ("one", t[1])
            else: t = None
        i = j
        if t is None and not lam: pass
    return t, lam

def blank_inner_lambdas(body):
    out = list(body)
    for m in re.finditer(r"\.\s*(?:%s)\s*\{" % "|".join(LAMBDA_FN), body):
        s = m.end() - 1; e = skip_brackets(body, s, "{", "}")
        for q in range(s + 1, e): out[q] = " " if body[q] != "\n" else "\n"
    return "".join(out)

problems = []
def report(p, c, pos, cls, member, via):
    problems.append(f"{rel(p).split('com/novera/app/')[1]}:{c[:pos].count(chr(10)) + 1}  {cls}.{member}  (via {via})")

for p in kt_files:
    c = code_of[p]
    aliases = set(re.findall(r"\b(\w+)\s*(?:=|get\(\)\s*=)\s*(?:com\.novera\.app\.data\.)?MockData\.world\b", c))
    aliases |= set(re.findall(r"\b(\w+)\s*:\s*World\b", c))
    base_alias = "|".join(sorted(aliases | {r"MockData\.world"}, key=len, reverse=True)).replace("MockData.world", r"MockData\.world")
    # alias.<anggota> harus ada di World
    for m in re.finditer(r"(?<![\w.])(?:%s)\.(\w+)" % base_alias, c):
        if m.group(1) not in WORLD and p != mock:
            report(p, c, m.start(), "World", m.group(1), "alias world")
    vartypes = {}
    def setvar(n, t):
        if n in vartypes and vartypes[n] != t: vartypes[n] = "AMBIG"
        else: vartypes[n] = t
    for m in re.finditer(r"\b(\w+)\s*:\s*(?:[a-z]\w*\.)*(%s)\b\??" % "|".join(CLS), c):
        setvar(m.group(1), ("one", m.group(2)))
    def base_type(expr_start):
        m = re.match(r"(?:%s)\.(\w+)" % base_alias, c[expr_start:])
        if not m: return None, 0
        name = m.group(1); end = expr_start + m.end()
        k = re.match(r"\s*", c[end:]).end() + end
        if name in COLL: return ("list", COLL[name]), end
        if name in FUNC_LIST or name in FUNC_ONE:
            if k < len(c) and c[k] == "(": end = skip_brackets(c, k, "(", ")") + 1
            return (("list", FUNC_LIST[name]) if name in FUNC_LIST else ("one", FUNC_ONE[name])), end
        return None, 0
    # pass 1: tipe variabel lokal dari 'val/var x = <rantai>'
    chain_typed, untyped_assign = set(), set()
    for m in re.finditer(r"\b(?:val|var)\s+(\w+)\s*(?::\s*[\w<>?]+\s*)?=\s*", c):
        t, end = base_type(m.end())
        if t:
            t, _ = analyze_chain(c, end, t)
            if t:
                setvar(m.group(1), t); chain_typed.add(m.group(1)); continue
        untyped_assign.add(m.group(1))
    # nama yang juga di-assign tanpa tipe yang dapat disimpulkan (mis. 'val c = items[pos]') = ambigu; jangan ditebak
    for n in untyped_assign:
        vartypes[n] = "AMBIG"
    for n, t in list(vartypes.items()):
        if t == "AMBIG": del vartypes[n]
    # pass 2: lambda pada rantai dari alias world / variabel lokal bertipe
    starts = []
    for m in re.finditer(r"(?<![\w.])(?:%s)\.\w+" % base_alias, c):
        t, end = base_type(m.start())
        if t: starts.append((t, end))
    for n, t in vartypes.items():
        for m in re.finditer(r"(?<![\w.])%s\b" % re.escape(n), c):
            starts.append((t, m.end()))
    for t, end in starts:
        _, lams = analyze_chain(c, end, t)
        for T, param, bs, be in lams:
            body = blank_inner_lambdas(c[bs:be])
            for mm in re.finditer(r"(?<![\w.])%s\s*(?:\?\.|\.)(\w+)" % re.escape(param), body):
                if mm.group(1) not in MEMBERS[T] | COMMON:
                    report(p, c, bs + mm.start(), T, mm.group(1), f"lambda {param}")
    # akses langsung pada variabel bertipe 'one'
    for n, t in vartypes.items():
        if t[0] != "one": continue
        for m in re.finditer(r"(?<![\w.])%s\s*(?:\?\.|!!\.|\.)(\w+)" % re.escape(n), c):
            if m.group(1) not in MEMBERS[t[1]] | COMMON:
                report(p, c, m.start(), t[1], m.group(1), f"variabel {n}")
    # anggota ChKind
    for m in re.finditer(r"\bChKind\.(\w+)", c):
        if m.group(1) not in ("PROLOG", "BAB", "EPILOG", "values", "valueOf", "entries"):
            report(p, c, m.start(), "ChKind", m.group(1), "enum")

problems = sorted(set(problems))
print(f"model: {len(MEMBERS)} kelas, World: {len(WORLD)} anggota, koleksi dikenal: {sorted(COLL)}")
print(f"ANGGOTA TIDAK ADA ({len(problems)}):")
for x in problems: print("  [X]", x)
