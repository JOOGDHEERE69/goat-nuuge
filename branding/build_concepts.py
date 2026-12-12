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
