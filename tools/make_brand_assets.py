#!/usr/bin/env python3
"""
Novera — pembuat aset merek dari MASTER ARTWORK resmi.

Sumber tunggal: assets_source/novera_official_logo.png
  (gambar PNG resolusi tinggi yang tertanam sebagai base64 di
   assets_source/splash_preview.html — diekstrak sekali, tidak digambar ulang)

Keluaran:
  app/src/main/res/mipmap-<dpi>/ic_launcher_foreground.png  (adaptive, 108dp, padding 22%)
  app/src/main/res/mipmap-<dpi>/ic_launcher.png             (legacy persegi, 48dp)
  app/src/main/res/mipmap-<dpi>/ic_launcher_round.png       (legacy bulat, 48dp)
  app/src/main/res/drawable-nodpi/splash_logo.png           (ikon splash sistem, 512px)

Padding 22% per sisi (konten = 56% kanvas) menaruh huruf N, buku, pena bulu,
bintang, dan orbit di dalam adaptive-icon safe-zone sehingga tidak terpotong
oleh mask bulat/squircle peluncur.

Pemakaian: python3 tools/make_brand_assets.py
Butuh: Pillow (pip install pillow)
"""
import os
import re
import sys
import base64

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res")
HTML = os.path.join(ROOT, "assets_source", "splash_preview.html")
MASTER = os.path.join(ROOT, "assets_source", "novera_official_logo.png")

NAVY = (4, 11, 36)          # #040B24 latar kosmik resmi
PADDING = 0.22              # 22% per sisi -> konten 56%
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}


def extract_master() -> Image.Image:
    if not os.path.exists(MASTER):
        html = open(HTML, encoding="utf-8").read()
        m = re.search(r"data:image/png;base64,([A-Za-z0-9+/=]+)", html)
        if not m:
            sys.exit("Gambar base64 tidak ditemukan di %s" % HTML)
        with open(MASTER, "wb") as f:
            f.write(base64.b64decode(m.group(1)))
        print("master diekstrak ->", os.path.relpath(MASTER, ROOT))
    return Image.open(MASTER).convert("RGBA")


def art(size: int, master: Image.Image, pad: float) -> Image.Image:
    """Artwork transparan `size` px dengan padding `pad` per sisi (Lanczos)."""
    inner = max(1, int(round(size * (1 - 2 * pad))))
    scaled = master.resize((inner, inner), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    off = (size - inner) // 2
    canvas.alpha_composite(scaled, (off, off))
    return canvas


def legacy(size: int, master: Image.Image, round_icon: bool) -> Image.Image:
    """Ikon legacy: latar navy penuh + artwork, mask lingkaran/persegi membulat."""
    base = Image.new("RGBA", (size, size), NAVY + (255,))
    # gradasi vertikal halus agar tidak terlihat datar
    grad = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(size):
        k = y / max(1, size - 1)
        col = (int(10 + 6 * k), int(36 + 18 * k), int(99 + 40 * k), 255)
        gd.line([(0, y), (size, y)], fill=col)
    base.alpha_composite(grad)

    inner = int(round(size * 0.70)) if round_icon else int(round(size * 0.88))
    scaled = master.resize((inner, inner), Image.LANCZOS)
    off = (size - inner) // 2
    base.alpha_composite(scaled, (off, off))

    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    if round_icon:
        md.ellipse([0, 0, size - 1, size - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * 0.22), fill=255)
    base.putalpha(mask)
    return base


def main() -> None:
    master = extract_master()
    print("master:", master.size, master.mode)

    for dpi, scale in DENSITIES.items():
        folder = os.path.join(RES, "mipmap-" + dpi)
        os.makedirs(folder, exist_ok=True)

        fg = art(int(round(108 * scale)), master, PADDING)
        fg.save(os.path.join(folder, "ic_launcher_foreground.png"), optimize=True)

        sq = legacy(int(round(48 * scale)), master, False)
        sq.save(os.path.join(folder, "ic_launcher.png"), optimize=True)

        rd = legacy(int(round(48 * scale)), master, True)
        rd.save(os.path.join(folder, "ic_launcher_round.png"), optimize=True)
        print("mipmap-%s: foreground %dpx, legacy %dpx" % (dpi, fg.size[0], sq.size[0]))

    nodpi = os.path.join(RES, "drawable-nodpi")
    os.makedirs(nodpi, exist_ok=True)
    art(512, master, PADDING).save(os.path.join(nodpi, "splash_logo.png"), optimize=True)
    print("drawable-nodpi/splash_logo.png: 512px")


if __name__ == "__main__":
    main()
