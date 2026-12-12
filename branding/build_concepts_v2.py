"""Generates the three Goat nuuge logo concepts (black, 256x256)."""
import math

def f(v): return f"{v:.2f}".rstrip("0").rstrip(".")

# ---------------- A: Horn — a goat horn whose rings are the tries.
def horn(co=(128, 150), ro=104, ci_off=(0, -30), ri=86, start=90, end=-8, cuts=3, gap=9, rot=0):
    cx, cy = co
    ci = (cx + ci_off[0], cy + ci_off[1])
    # tip = intersection of the two circles on the right side
    dx, dy = ci[0]-cx, ci[1]-cy
    d = math.hypot(dx, dy)
    a = (ro*ro - ri*ri + d*d) / (2*d)
    h = math.sqrt(ro*ro - a*a)
    mx, my = cx + a*dx/d, cy + a*dy/d
    tips = [(mx + h*dy/d, my - h*dx/d), (mx - h*dy/d, my + h*dx/d)]
    tip = max(tips, key=lambda p: p[0])
    tip_ang = math.degrees(math.atan2(tip[1]-cy, tip[0]-cx))
    def out_pt(th): return (cx + ro*math.cos(math.radians(th)), cy + ro*math.sin(math.radians(th)))
    def in_pt_on_line(th, off):
        # line through co at angle th, shifted perpendicular by off; intersect inner circle (far root)
        ux, uy = math.cos(math.radians(th)), math.sin(math.radians(th))
        px, py = cx - uy*off, cy + ux*off
        fx, fy = px - ci[0], py - ci[1]
        b = fx*ux + fy*uy
        c = fx*fx + fy*fy - ri*ri
        t = -b + math.sqrt(b*b - c)
        return (px + ux*t, py + uy*t)
    def out_on_line(th, off):
        ux, uy = math.cos(math.radians(th)), math.sin(math.radians(th))
        px, py = cx - uy*off, cy + ux*off
        fx, fy = px - cx, py - cy
        b = fx*ux + fy*uy
        c = fx*fx + fy*fy - ro*ro
        t = -b + math.sqrt(b*b - c)
        return (px + ux*t, py + uy*t)
    # span from start (base, bottom) counter-clockwise (decreasing angle) to tip
    total = start - tip_ang
    # segments grow toward the base: weights
    weights = [1.0, 1.15, 1.3, 1.5][:cuts+1][::-1]
    bounds = [start]
    acc = start
    for w in weights[:-1]:
        acc -= total * w / sum(weights)
        bounds.append(acc)
    paths = []
    for k in range(cuts+1):
        th0 = bounds[k]
        is_last = k == cuts
        if k == 0:
            p0o, p0i = out_on_line(th0, 0), in_pt_on_line(th0, 0)
        else:
            p0o, p0i = out_on_line(th0, -gap/2), in_pt_on_line(th0, -gap/2)
        if is_last:
            p1o = p1i = tip
        else:
            th1 = bounds[k+1]
            p1o, p1i = out_on_line(th1, gap/2), in_pt_on_line(th1, gap/2)
        d_ = (f"M{f(p0o[0])} {f(p0o[1])}A{ro} {ro} 0 0 0 {f(p1o[0])} {f(p1o[1])}")
        if not is_last:
            d_ += f"L{f(p1i[0])} {f(p1i[1])}"
        d_ += f"A{ri} {ri} 0 0 1 {f(p0i[0])} {f(p0i[1])}Z"
        paths.append(d_)
    return paths

def svg(body, w=256, h=256):
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">{body}</svg>\n'

def a_symbol(fill="#000"):
    ps = horn()
    return svg(f'<g fill="{fill}" transform="rotate(-18 128 128) translate(-6 -12)">' + "".join(f'<path d="{p}"/>' for p in ps) + "</g>")

# ---------------- B: Hash — the USSD '#' that lands: a slanted hash, centre cell filled.
def b_symbol(fill="#000"):
    s = 34  # bar thickness
    r = 6
    skew = "skewX(-14)"
    # grid: bars at x 78..112 and 144..178 (vertical), y 78..112 and 144..178 (horizontal), length 40..216
    body = (f'<g fill="{fill}" transform="translate(30 0) {skew}">'
            f'<rect x="70" y="36" width="{s}" height="184" rx="{r}"/>'
            f'<rect x="152" y="36" width="{s}" height="184" rx="{r}"/>'
            f'<rect x="24" y="70" width="208" height="{s}" rx="{r}"/>'
            f'<rect x="24" y="152" width="208" height="{s}" rx="{r}"/>'
            f'<rect x="104" y="104" width="48" height="48"/>'
            '</g>')
    return svg(body)

# ---------------- C: Until yes — two tries, then the buy.
def c_symbol(fill="#000"):
    # three circles on a 256 canvas, r=30, stroke rings 14
    body = (f'<g fill="{fill}">'
            f'<path fill-rule="evenodd" d="M70 128m-34 0a34 34 0 1 0 68 0a34 34 0 1 0-68 0Zm14 0a20 20 0 1 0 40 0a20 20 0 1 0-40 0Z" transform="translate(-24 0)"/>'
            f'<path fill-rule="evenodd" d="M128 128m-34 0a34 34 0 1 0 68 0a34 34 0 1 0-68 0Zm14 0a20 20 0 1 0 40 0a20 20 0 1 0-40 0Z" transform="translate(-14 0)"/>'
            f'<circle cx="200" cy="128" r="44"/>'
            '</g>')
    return svg(body)

def lockup(symbol_body_svg, name="Goat nuuge"):
    inner = symbol_body_svg.split(">", 1)[1].rsplit("</svg>", 1)[0]
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 880 256" width="880" height="256">'
            f'<g>{inner}</g>'
            f'<text x="290" y="160" font-family="Inter, Segoe UI, Arial" font-weight="700" font-size="92" letter-spacing="-2">{name}</text>'
            '</svg>\n')

for key, fn in (("a", a_symbol), ("b", b_symbol), ("c", c_symbol)):
    s = fn()
    open(f"concept-{key}.svg", "w").write(s)
    open(f"concept-{key}-lockup.svg", "w").write(lockup(s))
print("ok")


def fit(paths_d, rot, pad=26):
    """Rotate about origin, then scale/translate the sampled bbox into the 256 canvas (optically a touch high)."""
    pts = []
    for d in paths_d:
        nums = list(map(float, re.findall(r"-?\d+\.?\d*", d)))
        # crude: collect coordinate pairs that follow M/L and arc endpoints
        for m in re.finditer(r"[ML](-?[\d.]+) (-?[\d.]+)", d):
            pts.append((float(m.group(1)), float(m.group(2))))
        for m in re.finditer(r"A[\d.]+ [\d.]+ 0 [01] [01] (-?[\d.]+) (-?[\d.]+)", d):
            pts.append((float(m.group(1)), float(m.group(2))))
    return pts

import re
def horn_fitted(fill="#000", rot=-28, **kw):
    ps = horn(**kw)
    # sample geometry densely for a true bbox: rasterise path outline by evaluating circles
    co = kw.get("co", (128, 150)); ro = kw.get("ro", 104)
    off = kw.get("ci_off", (0, -30)); ri = kw.get("ri", 86)
    ci = (co[0]+off[0], co[1]+off[1])
    samples = []
    for t in range(0, 3600):
        a = math.radians(t/10)
        for (c, r) in ((co, ro), (ci, ri)):
            x, y = c[0]+r*math.cos(a), c[1]+r*math.sin(a)
            inside_o = math.hypot(x-co[0], y-co[1]) <= ro + 0.01
            outside_i = math.hypot(x-ci[0], y-ci[1]) >= ri - 0.01
            ang = math.degrees(math.atan2(y-co[1], x-co[0]))
            if inside_o and outside_i and -90 < ang <= kw.get("start", 90) + 0.01:
                samples.append((x, y))
    th = math.radians(rot)
    rs = [(x*math.cos(th)-y*math.sin(th), x*math.sin(th)+y*math.cos(th)) for x, y in samples]
    minx, maxx = min(p[0] for p in rs), max(p[0] for p in rs)
    miny, maxy = min(p[1] for p in rs), max(p[1] for p in rs)
    size = 256 - 2*28
    s = size / max(maxx-minx, maxy-miny)
    tx = 128 - s*(minx+maxx)/2
    ty = 124 - s*(miny+maxy)/2
    tr = f"translate({tx:.2f} {ty:.2f}) scale({s:.4f}) rotate({rot})"
    return svg(f'<g fill="{fill}" transform="{tr}">' + "".join(f'<path d="{p}"/>' for p in ps) + "</g>")

def a_symbol(fill="#000"):
    return horn_fitted(fill, rot=-20, co=(128, 150), ro=104, ci_off=(-10, -46), ri=82, start=118, cuts=3, gap=10)

def b_symbol(fill="#000"):
    s, r, g = 30, 5, 12
    # verticals at x=82,144 ; horizontals at y=82,144 ; centre cell 112..144 inset by gap
    body = (f'<g fill="{fill}" transform="translate(28 0) skewX(-12)">'
            f'<rect x="82" y="34" width="{s}" height="188" rx="{r}"/>'
            f'<rect x="144" y="34" width="{s}" height="188" rx="{r}"/>'
            f'<rect x="34" y="82" width="188" height="{s}" rx="{r}"/>'
            f'<rect x="34" y="144" width="188" height="{s}" rx="{r}"/>'
            f'<rect x="{112+g}" y="{112+g}" width="{32-2*g+0}" height="{32-2*g+0}" rx="2"/>'
            '</g>')
    return svg(body)

def b_symbol(fill="#000"):
    # Hash with the centre cell punched open and a solid square set inside it (the code that lands).
    s, r = 28, 4
    body = (f'<g fill="{fill}" transform="translate(34 0) skewX(-15)">'
            f'<rect x="74" y="30" width="{s}" height="196" rx="{r}"/>'
            f'<rect x="154" y="30" width="{s}" height="196" rx="{r}"/>'
            f'<rect x="30" y="74" width="196" height="{s}" rx="{r}"/>'
            f'<rect x="30" y="154" width="196" height="{s}" rx="{r}"/>'
            f'<rect x="114" y="114" width="28" height="28" rx="3"/>'
            '</g>')
    return svg(body)

def ring(cx, cy, ro, ri):
    return (f"M{cx-ro} {cy}a{ro} {ro} 0 1 0 {2*ro} 0a{ro} {ro} 0 1 0 {-2*ro} 0Z"
            f"M{cx-ri} {cy}a{ri} {ri} 0 1 0 {2*ri} 0a{ri} {ri} 0 1 0 {-2*ri} 0Z")

def c_symbol(fill="#000"):
    # Two tries (rings) then the buy (disc), on a shared baseline-centre, equal 18-unit gaps.
    body = (f'<g fill="{fill}" fill-rule="evenodd">'
            f'<path d="{ring(50, 128, 24, 12)}"/>'
            f'<path d="{ring(110, 128, 24, 12)}"/>'
            f'<circle cx="188" cy="128" r="42"/>'
            '</g>')
    return svg(body)

for key, fn in (("a", a_symbol), ("b", b_symbol), ("c", c_symbol)):
    s = fn()
    open(f"concept-{key}-v2.svg", "w").write(s)

def horn_pair(fill="#000", rot=-14, gap_mid=14, **kw):
    ps = horn(**kw)
    co = kw["co"]; ro = kw["ro"]; off = kw["ci_off"]; ri = kw["ri"]
    ci = (co[0]+off[0], co[1]+off[1])
    samples = []
    for t in range(0, 3600):
        a = math.radians(t/10)
        for (c, r) in ((co, ro), (ci, ri)):
            x, y = c[0]+r*math.cos(a), c[1]+r*math.sin(a)
            if math.hypot(x-co[0], y-co[1]) <= ro+.01 and math.hypot(x-ci[0], y-ci[1]) >= ri-.01:
                ang = math.degrees(math.atan2(y-co[1], x-co[0]))
                if -90 < ang <= kw["start"]+.01:
                    samples.append((x, y))
    th = math.radians(rot)
    rs = [(x*math.cos(th)-y*math.sin(th), x*math.sin(th)+y*math.cos(th)) for x, y in samples]
    minx, maxx = min(p[0] for p in rs), max(p[0] for p in rs)
    miny, maxy = min(p[1] for p in rs), max(p[1] for p in rs)
    # each horn gets (256-2*pad-gap_mid)/2 width, full height
    pad = 26
    w_avail = (256 - 2*pad - gap_mid) / 2
    s = min(w_avail/(maxx-minx), (256-2*pad)/(maxy-miny))
    tx = 128 + gap_mid/2 - s*minx
    ty = 126 - s*(miny+maxy)/2
    one = f'<g transform="translate({tx:.2f} {ty:.2f}) scale({s:.4f}) rotate({rot})">' + "".join(f'<path d="{p}"/>' for p in ps) + "</g>"
    return svg(f'<g fill="{fill}">{one}<g transform="translate(256 0) scale(-1 1)">{one}</g></g>')

def a_symbol(fill="#000"):
    return horn_pair(fill, rot=-8, gap_mid=10, co=(128, 150), ro=104, ci_off=(-14, -50), ri=80, start=118, cuts=2, gap=11)

open("concept-a-v3.svg", "w").write(a_symbol())
open("concept-a-v3b.svg", "w").write(horn_pair("#000", rot=-30, gap_mid=6, co=(128, 150), ro=104, ci_off=(-12, -40), ri=84, start=110, cuts=3, gap=10))
