"""Goat nuuge logo kit (concept B, Hash): masters with outlined type, lockups, colour versions."""
import math, os
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

GREEN, INK, WHITE = "#15803D", "#0F172A", "#FFFFFF"
T = math.tan(math.radians(15))
os.makedirs("kit", exist_ok=True)

def hash_polys(bar=32, center=30, tx=None):
    """The mark on a 256 canvas: two slanted verticals, two horizontals, a solid centre cell. Slant 15°."""
    lo, hi = 30, 226
    a = 74 + (28 - bar) / 2; b = 154 + (28 - bar) / 2
    c0 = 128 - center / 2
    rects = [(a, lo, bar, hi - lo), (b, lo, bar, hi - lo), (lo, a, hi - lo, bar), (lo, b, hi - lo, bar), (c0, c0, center, center)]
    out = []
    for x, y, w, h in rects:
        pts = [(x, y), (x + w, y), (x + w, y + h), (x, y + h)]
        out.append([(px - T * py, py) for px, py in pts])
    # Centre the slanted bounding box on the canvas (the slant would otherwise pull it left).
    xs = [x for poly in out for x, _ in poly]
    dx = 128 - (min(xs) + max(xs)) / 2 if tx is None else tx
    return [[(x + dx, y) for x, y in poly] for poly in out]

def polys_d(polys, s=1.0, ox=0.0, oy=0.0):
    return "".join("M" + "L".join(f"{ox+s*x:.2f} {oy+s*y:.2f}" for x, y in p) + "Z" for p in polys)

def svg(w, h, body, title="Goat nuuge"):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}" role="img" aria-label="{title}">'
            f'<title>{title}</title>{body}</svg>\n')

MAIN = hash_polys()
SMALL = hash_polys(bar=38, center=38)  # ≤ 24 px: heavier bars, bigger centre so it doesn't close up

def symbol(fill, polys=MAIN):
    return svg(256, 256, f'<path fill="{fill}" d="{polys_d(polys)}"/>')

def tile(bg, fg, polys=MAIN, radius=56):
    s = 0.70; off = 128 * (1 - s)
    return svg(256, 256, f'<rect width="256" height="256" rx="{radius}" fill="{bg}"/>'
                         f'<path fill="{fg}" d="{polys_d(polys, s, off, off - 1)}"/>')

# ---- wordmark: Inter Bold, outlined, tracking -1.5 %
font = TTFont("../app/src/main/res/font/inter.ttf")
font = instantiateVariableFont(font, {"wght": 700, "opsz": 32})
gs = font.getGlyphSet(); cmap = font.getBestCmap(); upm = font["head"].unitsPerEm
hmtx = font["hmtx"]
def word_d(text, size, x0, baseline, tracking=-0.015):
    s = size / upm; x = x0; parts = []
    for ch in text:
        g = cmap[ord(ch)]
        pen = SVGPathPen(gs)
        gs[g].draw(TransformPen(pen, (s, 0, 0, -s, x, baseline)))
        parts.append(pen.getCommands())
        x += hmtx[g][0] * s + tracking * size
    return "".join(parts), x - tracking * size - x0
cap = font["OS/2"].sCapHeight

def horizontal(mark_fill, word_fill):
    # Mark 256 high; wordmark cap height = 0.42 of the mark, optically centred on it.
    size = 0.42 * 256 / (cap / upm)
    baseline = 128 + 0.42 * 256 / 2
    d, w = word_d("Goat nuuge", size, 300, baseline)
    W = int(300 + w + 12)
    return svg(W, 256, f'<path fill="{mark_fill}" d="{polys_d(MAIN)}"/><path fill="{word_fill}" d="{d}"/>'), W

def stacked(mark_fill, word_fill):
    size = 0.30 * 256 / (cap / upm)
    d, w = word_d("Goat nuuge", size, 0, 0)
    W = int(max(256, w) + 32)
    mark_x = (W - 256) / 2
    d, w = word_d("Goat nuuge", size, (W - w) / 2, 256 + 40 + 0.30 * 256)
    H = int(256 + 40 + 0.30 * 256 + 24)
    return svg(W, H, f'<path fill="{mark_fill}" d="{polys_d(MAIN, 1, mark_x, 0)}"/><path fill="{word_fill}" d="{d}"/>')

files = {
    "goat-nuuge-symbol-black.svg": symbol("#000000"),
    "goat-nuuge-symbol-green.svg": symbol(GREEN),
    "goat-nuuge-symbol-white.svg": symbol(WHITE),
    "goat-nuuge-symbol-small.svg": symbol("#000000", SMALL),
    "goat-nuuge-app-icon.svg": tile(GREEN, WHITE),
    "goat-nuuge-app-icon-small.svg": tile(GREEN, WHITE, SMALL),
    "goat-nuuge-horizontal.svg": horizontal(GREEN, INK)[0],
    "goat-nuuge-horizontal-black.svg": horizontal("#000000", "#000000")[0],
    "goat-nuuge-horizontal-white.svg": horizontal(WHITE, WHITE)[0],
    "goat-nuuge-stacked.svg": stacked(GREEN, INK),
}
for name, data in files.items():
    open(os.path.join("kit", name), "w").write(data)
print("\n".join(files))
