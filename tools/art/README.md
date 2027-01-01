# Art pipeline

Turns AI-generated or hand-made reference images into clean game assets (exact pixel grid,
transparent backgrounds, recolorable character). Run with Python 3 + Pillow + NumPy.

| Script | Does |
|---|---|
| `pixelize.py` | Downsamples a "pixel art" image to its true grid (block median), removes a magenta background, reduces the palette |
| `label.py` | Labels each character pixel by material (skin, hair, jacket, shirt, trousers, boots, outline, other) for recoloring |
| `recolor.py` | Preview of shading-preserving recolors (same math as `Recolor` in `AvatarArt.kt`) |
| `cutout.py` | Cuts an item off a flat background (flood fill), pixelizes it |
| `refine_labels.py` | Cleans up the material maps of `label.py`, so recolors don't leak between skin, hair and clothes |
| `cosmetics.py` | Builds the cosmetics of v1.1.0. Still the source of the wizard hat, glasses, eyepatch and cat |
| `build_art.py` | Builds the v1.2.0 art and the equipment icons of v1.3.0: icons, scene headers, room items, beanie, crown, scarf, owl and slime. Run after `cosmetics.py`, whose versions it replaces |
| `body_map.py` | Turns the two body map pictures of a figure (one color per muscle) into a grey figure and a map that says which muscle each pixel belongs to. Run once for `male` and once for `female` |
| `fix_font.py` | Redraws the letters and digits of Pixelify Sans that were easy to mix up (needs fontTools) |

Assets live in `core/designsystem/src/main/assets/`: `avatar/` (sprites + `_mat` material maps),
`cosmetics/`, `room/attic.png`, `icons/` (one per activity id, `stat_*` and equipment), `scenes/`, `body/` (front and back per sex + `_muscles` map). `ArtAssetsTest` checks sizes and
material coverage.

Character grid: 43 × 79 (drawn with 10 px headroom for hats). Room grid: 192 × 144; the character
stands at x 86 with feet on y 133.
