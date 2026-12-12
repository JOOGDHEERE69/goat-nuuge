# Goat nuuge logo: usage guide

**Idea:** the USSD `#` that lands. Every eDahab code ends with `#`; the solid centre cell is the
buy going through, the open grid around it is the tries. Slanted 15° for speed.

## Files

| Use | File |
|---|---|
| Main lockup (green mark, ink type) | `goat-nuuge-horizontal.svg` |
| Stacked lockup | `goat-nuuge-stacked.svg` |
| One colour | `goat-nuuge-horizontal-black.svg`, `-white.svg`, `-mono-15803d.svg` |
| Symbol | `goat-nuuge-symbol-green.svg`, `-black.svg`, `-white.svg` |
| Symbol below 24 px | `goat-nuuge-symbol-small.svg` (heavier bars, bigger centre) |
| App icon | `goat-nuuge-app-icon.svg` (white mark on green tile), `icon-192/512.png`, `maskable-512.png` |
| Web | `favicon.ico`, `favicon.svg`, `apple-touch-icon.png`, `site.webmanifest`, `head-snippet.html` |
| Android | `../make_icons.py` writes the launcher, notification and in-app vectors |
| Presentation | `presentation.html`, `slides/` |

All files are vector outlines: the wordmark is Inter Bold converted to paths, so no font is needed.

## Colour

| | HEX | RGB | Use |
|---|---|---|---|
| Goat green | `#15803D` | 21 128 61 | The mark, app tile, primary buttons |
| Ink | `#0F172A` | 15 23 42 | Wordmark on light backgrounds |
| White | `#FFFFFF` | 255 255 255 | Mark and wordmark on green or dark |

Green on white has 5.0:1 contrast; white on green the same. Print: approx. CMYK 84 0 52 50,
nearest Pantone 356 C (check against a physical swatch).

## Clear space and size

- Clear space on every side: the width of one bar of the `#` × 2.
- Minimum size: symbol 16 px (use the small cut below 24 px); horizontal lockup 96 px wide.
- The symbol may stand alone (app icon, favicon, avatar). The wordmark never stands without the symbol.

## Backgrounds

- Light: green mark + ink wordmark, or all green.
- Green: all white.
- Dark (`#0B0E11` and darker): all white, or green mark (`#22C55E` on dark) + white wordmark.
- Photos: only on calm areas, white version, with a dark scrim if needed.

## Don't

- Don't straighten, re-slant, mirror or rotate the `#`.
- Don't fill the open cells, remove the centre square, or replace it with a `$`.
- Don't add gradients, shadows, outlines or a circle around the mark (the app tile is the only container).
- Don't recolour beyond the palette, or set the wordmark in another font.
- Don't stretch or squash; scale proportionally.

## Notes

- Font: Inter (SIL Open Font License 1.1), outlined. Logo use is allowed.
- Trademark: no clearance search was done. Run one (and a reverse image search) before wider use.
