#!/usr/bin/env python3
"""Pemindai 'Unresolved reference' heuristik untuk Kotlin (tanpa compiler).
(A) parameter konstruktor TANPA val/var yang dipakai di dalam badan fungsi kelas (tidak terlihat di sana)
(B) identifier huruf-kecil (bukan pemanggilan) yang tidak dideklarasikan di mana pun dalam file
Keluaran = KANDIDAT untuk ditinjau manual."""
import re, sys, os
root = sys.argv[1] if len(sys.argv) > 1 else "."
sys.argv = ["x", root]
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "static_audit.py"), encoding="utf-8").read()
src = src.split("# ------------------------------------------------------------------ laporan")[0]
ns = {}; exec(compile(src, "lib", "exec"), ns)
code_of, kt_files, rel, match_paren, split_args = ns["code_of"], ns["kt_files"], ns["rel"], ns["match_paren"], ns["split_args"]

KW = set("""as break class continue do else false for fun if in interface is null object package return super this throw
true try typealias val var when while by catch constructor field finally get import init set value where abstract
annotation companion const crossinline data enum final infix inline inner internal lateinit noinline open operator
out override private protected public reified sealed suspend tailrec vararg it int long float double boolean string
byte short char unit any nothing""".split())
INHERITED = set("""resources theme window intent title application applicationContext baseContext packageName contentResolver
assets layoutInflater supportFragmentManager childFragmentManager parentFragmentManager lifecycle lifecycleScope
onBackPressedDispatcher supportActionBar isFinishing arguments activity context view viewLifecycleOwner id tag parent
layoutParams visibility alpha background foreground width height left top right bottom elevation isEnabled
isSelected isClickable contentDescription text hint textSize typeface gravity maxLines minLines inputType error
itemView adapterPosition bindingAdapterPosition layoutPosition itemId itemCount viewType orientation padding
paddingLeft paddingTop paddingRight paddingBottom minHeight minWidth minimumHeight selectedItemId displayedChild
isChecked isIndeterminate progress max min adapter layoutManager selectedTabPosition tabCount scaleType
topMargin bottomMargin leftMargin rightMargin marginStart marginEnd weight density scaledDensity widthPixels
heightPixels displayMetrics isFocusable cardElevation radius strokeWidth thumbTintList trackTintList
ellipsize lineHeight letterSpacing includeFontPadding isAllCaps compoundDrawablePadding tint imageTintList
colorFilter hintTextColor linkTextColor highlightColor textColors currentTextColor
maxWidth cornerRadius
isDestroyed isDaemon connectTimeout readTimeout instanceFollowRedirects marqueeRepeatLimit translationY
to run lazy mutableListOf mutableMapOf mutableSetOf listOf mapOf setOf emptyList emptyMap arrayOf intArrayOf buildString
and or xor shl shr ushr inv until downTo step with apply let also takeIf takeUnless repeat maxOf minOf println require
check error com android androidx java kotlin org javax findViewById setOnClickListener isAdded
// Anggota resmi Android yang dipakai di dalam apply { } (receiver Android, bukan deklarasi file).
// Paint: style/strokeCap.  ValueAnimator: duration/repeatCount/interpolator.
style strokeCap duration repeatCount interpolator""".split())

decl_re = [
    re.compile(r"\b(?:val|var|fun|class|object|interface|typealias)\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?(\w+)"),
    re.compile(r"\b(?:val|var|for)\s*\(([^)]*)\)"),                 # destructuring
    re.compile(r"\bcatch\s*\(\s*(\w+)\s*:"),
    re.compile(r"\bfor\s*\(\s*(\w+)\s+in\b"),
]
def declared_names(c):
    names = set()
    for r in decl_re:
        for m in r.finditer(c):
            for n in re.findall(r"\w+", m.group(1)):
                names.add(n)
    # parameter / property with type:  name: Type
    names |= set(re.findall(r"\b(\w+)\s*:\s*[A-Za-z(@]", c))
    # lambda parameters:  { a, b ->   { (a, b) ->   { a: T ->
    for m in re.finditer(r"\{\s*([\w\s,():<>?.]+?)\s*->", c):
        names |= set(re.findall(r"\b[a-z_]\w*\b", m.group(1)))
    return names

GLOBAL_PROPS = set()
for _p in kt_files:
    GLOBAL_PROPS |= set(re.findall(r"\b(?:val|var)\s+(\w+)\s*[:=]", code_of[_p]))
total_a = total_b = 0
for p in kt_files:
    c = code_of[p]
    hits_a, hits_b = [], []
    # ---------- (A) ctor param tanpa val/var dipakai di badan fun kelas ----------
    for cm in re.finditer(r"\bclass\s+(\w+)\s*(?:<[^>]*>\s*)?(?:(?:@\w+\s+)?(?:private\s+|internal\s+)?constructor\s*)?\(", c):
        e = match_paren(c, cm.end() - 1)
        if e < 0: continue
        params = []
        for part in split_args(c[cm.end():e], True):
            part = part.strip()
            if re.match(r"(?:private\s+|public\s+|internal\s+|protected\s+|override\s+)*(?:val|var)\b", part): continue
            m = re.match(r"(\w+)\s*:", part)
            if m: params.append(m.group(1))
        if not params: continue
        header = c[e:c.find("{", e) if c.find("{", e) > 0 else e + 120]
        if re.search(r"(View|Layout|Fragment|Group)\s*\(", header):
            params = [x for x in params if x != "context"]   # context = View/Fragment.getContext()
        if not params: continue
        bi = c.find("{", e)
        # kelas tanpa badan?  (mis. class A(x: Int) : B(x) \n lalu kelas lain)
        between = c[e + 1:bi if bi >= 0 else e + 1]
        if bi < 0 or re.search(r"\b(class|object|fun|val|var)\b", between): continue
        d, j = 0, bi
        while j < len(c):
            d += (c[j] == "{") - (c[j] == "}")
            if d == 0: break
            j += 1
        body = c[bi + 1:j]
        for fm in re.finditer(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(", body):
            pe = match_paren(body, fm.end() - 1)
            if pe < 0: continue
            sig = body[fm.end():pe]
            k = body.find("{", pe); eq = body.find("=", pe)
            if k < 0: continue
            if 0 <= eq < k and body[pe:eq].strip() == "" or (0 <= eq < k and ":" not in body[pe:eq] and "{" not in body[pe:eq]):
                fb_start, fb_end = eq + 1, body.find("\n\n", eq) if body.find("\n\n", eq) > 0 else len(body)
                fb = body[fb_start:fb_end]
            else:
                d2, q = 0, k
                while q < len(body):
                    d2 += (body[q] == "{") - (body[q] == "}")
                    if d2 == 0: break
                    q += 1
                fb = body[k + 1:q]
            local = declared_names(sig + "\n" + fb)
            for pn in params:
                if pn not in local and re.search(r"(?<![\w.])%s\b(?!\s*=[^=])" % re.escape(pn), fb):
                    line = c[:cm.start()].count("\n") + 1
                    hits_a.append(f"  [A] class {cm.group(1)}: parameter konstruktor '{pn}' dipakai di fun {fm.group(1)}() "
                                  f"(bukan property -> Unresolved reference). {rel(p)}:{line}")
    # ---------- (B) identifier tak dideklarasikan di file ----------
    decl = declared_names(c) | KW | INHERITED | GLOBAL_PROPS
    body = "\n".join("" if re.match(r"\s*(import|package)\s", l) else l for l in c.split("\n"))
    seen = {}
    for m in re.finditer(r"(?<![\w.@$:])([a-z_]\w*)\b(?!\s*[(<{])", body):
        n = m.group(1)
        if n in decl or n in seen: continue
        after = body[m.end():m.end() + 6]
        before = body[max(0, m.start() - 3):m.start()]
        if re.match(r"\s*=(?!=)", after) and body[:m.start()].rstrip()[-1:] in "(,": continue   # argumen bernama (lintas baris)
        if re.match(r"\s*->", after): continue
        seen[n] = body[:m.start()].count("\n") + 1
    for n, line in seen.items():
        hits_b.append(f"  [B] '{n}' tidak dideklarasikan di file: {rel(p)}:{line}")
    if hits_a or hits_b:
        for h in hits_a + hits_b[:12]: print(h)
        if len(hits_b) > 12: print(f"  [B] … +{len(hits_b)-12} lagi di {rel(p)}")
    total_a += len(hits_a); total_b += len(hits_b)
print(f"\nRINGKAS: (A) ctor-param di metode = {total_a} ; (B) identifier tak dideklarasikan = {total_b}")
