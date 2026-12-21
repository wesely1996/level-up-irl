# Art pipeline

Turns AI-generated or hand-made reference images into clean game assets (exact pixel grid,
transparent backgrounds, recolorable character). Run with Python 3 + Pillow + NumPy.

| Script | Does |
|---|---|
| `pixelize.py` | Downsamples a "pixel art" image to its true grid (block median), removes a magenta background, reduces the palette |
| `label.py` | Labels each character pixel by material (skin, hair, jacket, shirt, trousers, boots, outline, other) for recoloring |
| `recolor.py` | Preview of shading-preserving recolors (same math as `Recolor` in `AvatarArt.kt`) |
| `cutout.py` | Cuts an item off a flat background (flood fill), pixelizes it |
| `cosmetics.py` | Builds every cosmetic PNG (avatar overlays, pets, room decorations) |

Assets live in `core/designsystem/src/main/assets/`: `avatar/` (sprites + `_mat` material maps),
`cosmetics/`, `room/attic.png`, `icons/`, `scenes/coach.png`. `ArtAssetsTest` checks sizes and
material coverage.

Character grid: 43 × 79 (drawn with 10 px headroom for hats). Room grid: 192 × 144; the character
stands at x 86 with feet on y 133.
