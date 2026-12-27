"""Turns the two body map references into a figure and a map of its muscles.

Usage: python3 body_map.py <front image> <back image> <assets folder>

Writes body/<side>.png (the figure in neutral greys, muscles included) and body/<side>_muscles.png, whose red
channel says which muscle a pixel belongs to: the numbers of IDS, the same as in BodyMapArt.kt. The app colors
the muscles it wants to show. Both references must show the same figure in the same place.
"""
import colorsys
import os
import sys

import numpy as np
from PIL import Image

CELL = 5            # reference pixels per pixel of the figure
MARGIN = 1
IDS = {name: i + 1 for i, name in enumerate((
    'CHEST', 'SHOULDERS', 'BICEPS', 'TRICEPS', 'FOREARMS', 'ABS', 'SIDE_ABS', 'UPPER_BACK', 'LATS', 'LOWER_BACK',
    'GLUTES', 'FRONT_THIGHS', 'BACK_THIGHS', 'INNER_THIGHS', 'CALVES'))}
OUTLINE, SHORTS = (46, 31, 22), (92, 74, 62)

# Where each color of the references sits on the color wheel, in degrees.
HUES = {'red': 0, 'brown': 20, 'orange': 27, 'yellow': 50, 'green': 128, 'cyan': 189, 'blue': 217, 'purple': 278, 'pink': 340}


def front(color, x, y):
    return {'red': 'CHEST', 'blue': 'SHOULDERS', 'green': 'BICEPS', 'yellow': 'FOREARMS', 'orange': 'ABS', 'purple': 'SIDE_ABS',
            'cyan': 'FRONT_THIGHS', 'pink': 'INNER_THIGHS', 'brown': 'CALVES'}[color]


def back(color, x, y):
    if color == 'purple':  # on the shoulder blades, next to the spine, or on the sides
        return 'UPPER_BACK' if y < .33 else 'LOWER_BACK' if .4 < x < .6 else 'SIDE_ABS'
    if color == 'cyan':    # on the shorts, or the outside of the thigh
        return 'GLUTES' if y < .56 else 'FRONT_THIGHS'
    return {'red': 'UPPER_BACK', 'blue': 'SHOULDERS', 'green': 'TRICEPS', 'yellow': 'FOREARMS', 'orange': 'LATS',
            'pink': 'BACK_THIGHS', 'brown': 'CALVES'}[color]


def color_of(rgb):
    """The name of the reference color, or None for the grey body, the shorts and the outline."""
    r, g, b = (float(v) / 255 for v in rgb)
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    if s < .3 or v < .3: return None
    deg = h * 360
    name = min(HUES, key=lambda n: min(abs(deg - HUES[n]), 360 - abs(deg - HUES[n])))
    # Brown is a dark orange; the shaded orange stays much stronger in color.
    if name in ('brown', 'orange'): name = 'brown' if s < .62 and v < .8 else 'orange'
    return name


def grid(img, box):
    x0, y0, x1, y1 = box
    a = np.array(img)[y0:y1, x0:x1]
    h, w = a.shape[0] // CELL, a.shape[1] // CELL
    return a[:h * CELL, :w * CELL].reshape(h, CELL, w, CELL, 3).swapaxes(1, 2).reshape(h, w, CELL * CELL, 3)


def build(img, box, name_muscle):
    cells = grid(img, box)
    h, w = cells.shape[:2]
    lum = cells @ np.array([.299, .587, .114])
    figure = np.zeros((h, w, 4), np.uint8); muscles = np.zeros((h, w), np.uint8); painted = np.full((h, w), '', object)
    dark = (lum < 75).mean(2); white = (cells.min(3) > 243).mean(2)
    outside = flood(white > .5)
    for y in range(h):
        for x in range(w):
            if outside[y, x]: continue
            c = cells[y, x]; names = [color_of(p) for p in c[::2]]
            best = max(set(names), key=names.count)
            edge = any(outside[j, i] for j, i in around(y, x, h, w))
            if best is None and edge or dark[y, x] > .5 and not shorts(c):
                figure[y, x] = (*OUTLINE, 255); continue
            m = np.median(c, axis=0)
            if best is None:
                figure[y, x] = (*(SHORTS if m.mean() < 90 else grey(m.mean() / 214)), 255); continue
            muscles[y, x] = IDS[name_muscle(best, x / w, y / h)]; painted[y, x] = best
            figure[y, x, 3] = 255; figure[y, x, :3] = np.clip(m, 0, 255)
    iron(figure)
    tidy(muscles)
    shade(figure, painted)
    return figure, muscles


def shorts(cell): return 40 < np.median(cell) < 75 and cell.std() < 14


def around(y, x, h, w): return [(j, i) for j, i in ((y - 1, x), (y + 1, x), (y, x - 1), (y, x + 1)) if 0 <= j < h and 0 <= i < w]


def flood(empty):
    out = np.zeros_like(empty); todo = [(0, 0), (0, empty.shape[1] - 1), (empty.shape[0] - 1, 0), (empty.shape[0] - 1, empty.shape[1] - 1)]
    todo += [(y, x) for y in range(empty.shape[0]) for x in (0, empty.shape[1] - 1)] + [(empty.shape[0] - 1, x) for x in range(empty.shape[1])]
    while todo:
        y, x = todo.pop()
        if out[y, x] or not empty[y, x]: continue
        out[y, x] = True; todo += around(y, x, *empty.shape)
    return out


def grey(light):
    """Body and muscles in the same warm grey, lighter and darker."""
    return tuple(int(min(255, v * min(1.06, max(.45, light)))) for v in (224, 214, 199))


def iron(figure):
    """Dark dots in the shorts become shorts."""
    is_shorts = (figure[..., :3] == SHORTS).all(2)
    for y, x in zip(*np.where((figure[..., :3] == OUTLINE).all(2))):
        near = is_shorts[max(0, y - 2):y + 3, max(0, x - 2):x + 3]
        if near.mean() > .5: figure[y, x, :3] = SHORTS


def tidy(muscles):
    """Single pixels that were taken for another muscle join the one around them."""
    for y, x in zip(*np.where(muscles)):
        near = [int(muscles[j, i]) for j, i in around(y, x, *muscles.shape) if muscles[j, i]]
        most = max(set(near), key=near.count) if near else 0
        if most and near.count(int(muscles[y, x])) <= 1 and near.count(most) >= 2: muscles[y, x] = most


def shade(figure, painted):
    """Keeps the light and shadow of each muscle, without its color."""
    lum = figure[..., :3] @ np.array([.299, .587, .114])
    for color in HUES:
        at = painted == color
        if not at.any(): continue
        steps, count = np.unique((lum[at] / 6).round(), return_counts=True)
        base = steps[count.argmax()] * 6  # the plain color, which covers most of the muscle
        for y, x in zip(*np.where(at)):
            step = 1 + round((lum[y, x] / base - 1) * 8) / 8
            figure[y, x, :3] = grey(.84 * min(1.12, max(.6, step)))


def main():
    images = [Image.open(p).convert('RGB') for p in sys.argv[1:3]]
    inked = np.minimum(*(np.array(i).min(2) for i in images)) < 200
    ys, xs = np.where(inked)
    pad = MARGIN * CELL
    box = [xs.min() - pad, ys.min() - pad, xs.max() + 1 + pad + CELL, ys.max() + 1 + pad + CELL]
    os.makedirs(f'{sys.argv[3]}/body', exist_ok=True)
    for img, side, names in zip(images, ('front', 'back'), (front, back)):
        figure, muscles = build(img, box, names)
        Image.fromarray(figure).save(f'{sys.argv[3]}/body/{side}.png', optimize=True)
        m = np.zeros((*muscles.shape, 3), np.uint8); m[..., 0] = muscles
        Image.fromarray(m).save(f'{sys.argv[3]}/body/{side}_muscles.png', optimize=True)
        print(side, muscles.shape, {n: int((muscles == i).sum()) for n, i in IDS.items() if (muscles == i).any()})


main()
