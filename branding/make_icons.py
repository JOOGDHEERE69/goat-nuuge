"""Hash mark (concept B) → Android vector drawables. Skew baked into the coordinates (vectors can't skew)."""
import math
T = math.tan(math.radians(15))
S, TX = 32, 0
RECTS = [(72, 30, S, 196), (152, 30, S, 196), (30, 72, 196, S), (30, 152, 196, S), (113, 113, 30, 30)]

def para(x, y, w, h):
    pts = [(x, y), (x + w, y), (x + w, y + h), (x, y + h)]
    return [(px - T * py + TX, py) for px, py in pts]

polys = [para(*r) for r in RECTS]
xs = [p[0] for poly in polys for p in poly]; ys = [p[1] for poly in polys for p in poly]
bx0, bx1, by0, by1 = min(xs), max(xs), min(ys), max(ys)

def path_data(size, box, cy_bias=0.0):
    s = box / max(bx1 - bx0, by1 - by0)
    ox = size / 2 - s * (bx0 + bx1) / 2
    oy = size / 2 - s * (by0 + by1) / 2 + cy_bias
    out = []
    for poly in polys:
        pts = [(ox + s * x, oy + s * y) for x, y in poly]
        out.append("M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in pts) + " Z")
    return " ".join(out)

def vector(size_dp, viewport, data, color):
    return (f'<?xml version="1.0" encoding="utf-8"?>\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{size_dp}dp" android:height="{size_dp}dp"\n'
            f'    android:viewportWidth="{viewport}" android:viewportHeight="{viewport}">\n'
            f'    <path android:fillColor="{color}" android:pathData="{data}" />\n</vector>\n')

res = "app/src/main/res/drawable/"
# Launcher: 108 viewport, mark inside the 66 dp safe zone (optically a hair high).
open(res + "ic_launcher_foreground.xml", "w").write(vector(108, 108, path_data(108, 48, -0.5), "#FFFFFFFF"))
# Notification: 24 viewport, white (tinted by the system).
open(res + "ic_stat_goat.xml", "w").write(vector(24, 24, path_data(24, 20), "#FFFFFFFF"))
# In-app mark: tinted in Compose.
open(res + "ic_mark.xml", "w").write(vector(24, 24, path_data(24, 22), "#FF000000"))
print("icons written")
