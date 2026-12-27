"""Builds icons, scene headers, room items and worn cosmetics from the reference images.

Usage: python3 build_art.py <folder with the reference images> <assets folder>

Items cut from the references keep their painted shading. Things the references don't show are
modelled from simple solids (sphere, cylinder, box) lit from the attic lantern, with a warm
hue-shifted ramp and a soft outline, so they sit in the painted room.
"""
import colorsys
import math
import sys
from collections import deque

import numpy as np
from PIL import Image, ImageDraw

REF, OUT = sys.argv[1], sys.argv[2]
RW, RH = 192, 144
AW, AH, PAD = 43, 89, 10


def ref(name):
    return Image.open(f'{REF}/{name}.webp').convert('RGB')


def save(img, path):
    img.save(f'{OUT}/{path}.png', optimize=True)


# ---------------------------------------------------------------- cutting

def grid_sample(rgb, mask, w, h):
    """Median color of the covered pixels in each target cell."""
    H, W = mask.shape
    out = np.zeros((h, w, 4), np.uint8)
    for y in range(h):
        for x in range(w):
            y0, x0 = int(y * H / h), int(x * W / w)
            y1, x1 = max(y0 + 1, int((y + 1) * H / h)), max(x0 + 1, int((x + 1) * W / w))
            m = mask[y0:y1, x0:x1]
            if m.mean() >= 0.5:
                out[y, x, :3] = np.median(rgb[y0:y1, x0:x1][m], axis=0)
                out[y, x, 3] = 255
    return out


def quantize(a, colors):
    op = a[..., 3] > 0
    strip = Image.fromarray(a[op][:, :3].reshape(1, -1, 3), 'RGB')
    a[op, :3] = np.array(strip.quantize(colors=colors, method=Image.Quantize.MAXCOVERAGE, kmeans=3).convert('RGB')).reshape(-1, 3)
    return a


def biggest_parts(op, keep):
    seen = np.zeros_like(op); parts = []
    H, W = op.shape
    for sy, sx in zip(*np.where(op)):
        if seen[sy, sx]: continue
        q = deque([(sy, sx)]); seen[sy, sx] = True; part = []
        while q:
            y, x = q.popleft(); part.append((y, x))
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    ny, nx = y + dy, x + dx
                    if 0 <= ny < H and 0 <= nx < W and op[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True; q.append((ny, nx))
        parts.append(part)
    parts.sort(key=len, reverse=True)
    out = np.zeros_like(op)
    for p in parts[:keep]:
        for y, x in p: out[y, x] = True
    return out


def cut(name, box, height, tol=60, colors=24, keep=1, holes=(), light=None, fringe=0):
    """Cuts an item off a plain background: flood fill from the border, keep the biggest parts, pixelize."""
    a = np.array(ref(name).crop(box)).astype(int)
    H, W, _ = a.shape
    border = [(y, x) for y in range(H) for x in (0, W - 1)] + [(y, x) for x in range(W) for y in (0, H - 1)]
    base = np.median([a[p] for p in border], axis=0)
    bg = np.zeros((H, W), bool); q = deque()
    seeds = border + [(hy - box[1], hx - box[0]) for hx, hy in holes]
    for p in seeds:
        if np.abs(a[p] - base).sum() < tol and not bg[p]: bg[p] = True; q.append(p)
    while q:
        y, x = q.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < H and 0 <= nx < W and not bg[ny, nx] and np.abs(a[ny, nx] - base).sum() < tol:
                bg[ny, nx] = True; q.append((ny, nx))
    if light:  # Anything pale that the flood can reach is background, whatever its exact shade.
        pale = a.min(axis=2) > light
        q = deque(zip(*np.where(bg)))
        for y, x in [(hy - box[1], hx - box[0]) for hx, hy in holes] + [b for b in border if pale[b]]: bg[y, x] = True; q.append((y, x))
        while q:
            y, x = q.popleft()
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                ny, nx = y + dy, x + dx
                if 0 <= ny < H and 0 <= nx < W and not bg[ny, nx] and pale[ny, nx]: bg[ny, nx] = True; q.append((ny, nx))
    mask = biggest_parts(~bg, keep)
    ys, xs = np.where(mask)
    a = a[ys.min():ys.max() + 1, xs.min():xs.max() + 1]; mask = mask[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    w = max(1, round(mask.shape[1] * height / mask.shape[0]))
    out = grid_sample(a, mask, w, height)
    for _ in range(2 if fringe else 0):  # Drop edge pixels that are mostly background.
        op = np.pad(out[..., 3] > 0, 1); edge = ~(op[:-2, 1:-1] & op[2:, 1:-1] & op[1:-1, :-2] & op[1:-1, 2:])
        out[edge & (np.abs(out[..., :3].astype(int) - base).sum(axis=2) < fringe)] = 0
    return Image.fromarray(quantize(out, colors), 'RGBA')


def scene(name, box, width, colors=96, touch_up=None):
    img = ref(name)
    if touch_up: touch_up(img)
    a = np.array(img.crop(box)).astype(int)
    h = round(a.shape[0] * width / a.shape[1])
    return Image.fromarray(quantize(grid_sample(a, np.ones(a.shape[:2], bool), width, h), colors), 'RGBA').convert('RGB')


# ---------------------------------------------------------------- modelling

LIGHT = np.array([0.25, -0.75, 0.62]); LIGHT = LIGHT / np.linalg.norm(LIGHT)


def ramp(color, steps=6):
    """Dark to light, shadows shifted to purple-brown and highlights to candle yellow."""
    c = np.array(color, float)
    out = []
    for i in range(steps):
        t = i / (steps - 1)
        if t < 0.55: out.append(c * (0.38 + t * 1.12) + np.array([26, 10, 14]) * (0.55 - t))
        else: out.append(c + (np.array([255, 232, 170]) - c) * (t - 0.55) * 0.85)
    return [tuple(int(v) for v in np.clip(o, 0, 255)) for o in out]


class Canvas:
    def __init__(self, w, h):
        self.a = np.zeros((h, w, 4), np.uint8); self.w, self.h = w, h

    def paint(self, inside, shade, color, steps=6):
        r = ramp(color, steps)
        for y in range(self.h):
            for x in range(self.w):
                if inside(x + .5, y + .5):
                    s = min(max(shade(x + .5, y + .5), 0), .999)
                    self.a[y, x] = (*r[int(s * steps)], 255)

    def ball(self, cx, cy, rx, ry, color, clip=None, texture=None, steps=6):
        def ins(x, y): return ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1 and (clip is None or clip(x, y))
        def sh(x, y):
            nx, ny = (x - cx) / rx, (y - cy) / ry
            n = np.array([nx, ny, math.sqrt(max(0, 1 - nx * nx - ny * ny))])
            return .16 + .72 * max(0, float(n @ LIGHT)) + (texture(x, y) if texture else 0)
        self.paint(ins, sh, color, steps)

    def tube(self, x0, x1, y0, y1, color, taper=0.0, texture=None, steps=6):
        """Upright cylinder; taper narrows the bottom."""
        def half(y): return (x1 - x0) / 2 - taper * (y - y0) / max(1, y1 - y0)
        cx = (x0 + x1) / 2
        def ins(x, y): return y0 <= y <= y1 and abs(x - cx) <= half(y)
        def sh(x, y):
            nx = (x - cx) / max(.5, half(y))
            return .2 + .6 * max(0, nx * .3 + math.sqrt(max(0, 1 - nx * nx)) * .85) + (texture(x, y) if texture else 0)
        self.paint(ins, sh, color, steps)

    def slab(self, poly, color, level=.5, texture=None, steps=6):
        m = Image.new('1', (self.w, self.h)); ImageDraw.Draw(m).polygon(poly, fill=1); m = np.array(m)
        self.paint(lambda x, y: m[int(y), int(x)], lambda x, y: level + (texture(x, y) if texture else 0), color, steps)

    def px(self, pts, color):
        for x, y in pts:
            if 0 <= x < self.w and 0 <= y < self.h: self.a[y, x] = (*color, 255)

    def line(self, pts, color, width=1):
        im = Image.fromarray(self.a, 'RGBA'); ImageDraw.Draw(im).line(pts, fill=(*color, 255), width=width); self.a = np.array(im)

    def outline(self, strength=.42):
        """Outline in a darker tone of the neighbouring color rather than black."""
        src = self.a.copy()
        for y in range(self.h):
            for x in range(self.w):
                if src[y, x, 3]: continue
                nb = [src[y + dy, x + dx] for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= y + dy < self.h and 0 <= x + dx < self.w and src[y + dy, x + dx, 3]]
                if nb: self.a[y, x] = (*np.clip(np.mean(nb, axis=0)[:3] * strength + np.array([8, 3, 4]), 0, 255).astype(int), 255)
        return self

    def under(self, img, x, y):
        im = Image.new('RGBA', (self.w, self.h)); im.paste(img, (x, y)); im.alpha_composite(self.image()); self.a = np.array(im)

    def over(self, img, x, y):
        im = self.image(); im.alpha_composite(img, (x, y)); self.a = np.array(im)

    def image(self): return Image.fromarray(self.a, 'RGBA')


def shadow(cx, cy, rx, ry, alpha=95):
    """Soft contact shadow on the floor, in two pixel-art steps."""
    im = Image.new('RGBA', (RW, RH)); d = ImageDraw.Draw(im)
    d.ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=(30, 14, 10, alpha // 2))
    d.ellipse((cx - rx * .78, cy - ry * .7, cx + rx * .78, cy + ry * .7), fill=(30, 14, 10, alpha))
    return im


def glow(cx, cy, r, color=(255, 190, 90), alpha=70):
    im = Image.new('RGBA', (RW, RH)); d = ImageDraw.Draw(im)
    for i in range(4):
        k = r * (1 - i / 4); layer = Image.new('RGBA', (RW, RH))
        ImageDraw.Draw(layer).ellipse((cx - k, cy - k, cx + k, cy + k), fill=(*color, alpha // 4 + i * 4)); im.alpha_composite(layer)
    return im


def room_item(name, *layers):
    im = Image.new('RGBA', (RW, RH))
    for l in layers:
        im.alpha_composite(l.image() if isinstance(l, Canvas) else l)
    save(im, f'cosmetics/{name}')


def placed(img, x, y):
    im = Image.new('RGBA', (RW, RH)); im.alpha_composite(img, (x, y)); return im


def tone(img, mul):
    a = np.array(img).astype(float); a[..., :3] = np.clip(a[..., :3] * np.array(mul), 0, 255)
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


def noise(x, y): return ((int(x) * 73 + int(y) * 151 + int(x) * int(y) * 7) % 17) / 17 - .5


# ================================================================ scenes

def blank_purse(img):
    """Removes the mockup's sample balance and level (the app shows the real ones) with clean shelf from beside it."""
    clean = img.crop((570, 272, 654, 372))
    img.paste(clean, (402, 272)); img.paste(clean.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (486, 272))


save(scene('8', (0, 0, 864, 372), 288, touch_up=blank_purse), 'scenes/shop')
save(scene('10', (56, 352, 700, 634), 206), 'scenes/gym')
save(scene('4', (56, 178, 700, 434), 206), 'scenes/library')
save(cut('11', (175, 575, 392, 800), 104, tol=62, colors=40, holes=((372, 620),), light=165, fringe=150), 'scenes/owl_guide')

# ================================================================ icons
ICON = 26
for icon, args in {
    'stat_str': ('1', (76, 550, 130, 596), ICON, 60, 20, 2),
    'stat_dex': ('1', (76, 602, 130, 648), ICON),
    'stat_int': ('1', (76, 657, 130, 698), 20),
    'stat_wis': ('1', (76, 708, 112, 756), ICON),
    'stat_cha': ('1', (76, 760, 130, 808), ICON),
    'study_science': ('1', (260, 934, 312, 988), 28, 50),
    'helping': ('1', (304, 354, 340, 388), 24),
    'study_history': ('1', (438, 1360, 492, 1410), 27, 45),
    'gear': ('coach', (152, 936, 200, 984), ICON),
    'target': ('coach', (150, 858, 200, 902), ICON),
    'retest': ('coach', (152, 702, 200, 746), ICON),
    'bell': ('settings', (118, 236, 160, 282), ICON),
    'chest': ('settings', (114, 859, 162, 899), 24, 60, 24, 2),
}.items():
    save(cut(*args), f'icons/{icon}')
save(cut('settings', (121, 604, 162, 648), ICON, 70), 'icons/lessons')
save(cut('5', (74, 524, 144, 594), 28, 60), 'icons/push_ups')

STEEL, DARK, RED, WOODC, CREAM, BLUE, GOLD, GREEN = (150, 156, 170), (70, 72, 84), (190, 62, 52), (150, 96, 56), (226, 206, 168), (76, 122, 184), (232, 180, 62), (86, 142, 74)


def icon(name, w, h, draw):
    c = Canvas(w, h); draw(c); save(c.outline(.36).image(), f'icons/{name}')


def bicycle(c):
    for cx in (8, 25):
        for y in range(c.h):
            for x in range(c.w):
                d = math.hypot(x + .5 - cx, y + .5 - 15)
                if 5.2 <= d <= 7.2: c.a[y, x] = (*DARK, 255) if d > 6.2 else (*STEEL, 255)
        c.px([(int(cx), 15), (int(cx) - 1, 15)], STEEL)
    c.line([(8, 15), (13, 7), (22, 7), (15, 15), (8, 15)], RED, 2); c.line([(13, 6), (16, 15)], RED, 2); c.line([(25, 15), (21, 4)], RED, 2)
    c.line([(20, 3), (25, 3)], DARK, 2); c.line([(10, 4), (15, 4)], WOODC, 2)


def goggles(c):
    c.line([(1, 5), (31, 5)], RED, 2)
    c.ball(10, 7, 7, 5.5, BLUE); c.ball(23, 7, 7, 5.5, BLUE); c.line([(15, 6), (18, 6)], DARK, 2)
    c.px([(7, 4), (8, 4), (7, 5), (20, 4), (21, 4), (20, 5)], (235, 246, 255))
    for r, col in ((16, (120, 184, 222)), (20, (76, 140, 200))):
        for x in range(2, 31): c.px([(x, r + int(round(1.3 * math.sin(x * .8 + r)))), (x, r + 1 + int(round(1.3 * math.sin(x * .8 + r))))], col)


def football(c):
    c.ball(13, 13, 11.5, 11.5, (226, 220, 206))
    for cx, cy in ((13, 12), (4, 8), (22, 8), (7, 21), (19, 21), (13, 2)):
        for y in range(c.h):
            for x in range(c.w):
                if c.a[y, x, 3] and math.hypot(x + .5 - cx, y + .5 - cy) < 3.1: c.a[y, x] = (62, 54, 62, 255)


def rope(c):
    for t in np.linspace(0, 1, 90):
        x = 5 + 22 * t; y = 9 + 15 * math.sin(math.pi * t)
        c.px([(int(x), int(y)), (int(x), int(y) + 1)], (214, 176, 110) if int(t * 24) % 2 else (170, 122, 66))
    c.tube(3, 8, 2, 11, RED); c.tube(24, 29, 2, 11, RED)


def kettlebell(c):
    for y in range(c.h):
        for x in range(c.w):
            d = math.hypot((x + .5 - 12) / 6.5, (y + .5 - 7) / 6)
            if .62 <= d <= 1: c.a[y, x] = (*DARK, 255) if d > .8 else (*STEEL, 255)
    c.ball(12, 17, 9.5, 8.5, (92, 96, 112))


def stopwatch(c):
    c.tube(10, 14, 1, 5, STEEL); c.line([(19, 5), (21, 7)], STEEL, 2)
    c.ball(12, 15, 10.5, 10.5, (176, 128, 58)); c.ball(12, 15, 7.8, 7.8, (240, 228, 200), steps=9)
    c.line([(12, 15), (12, 9)], (90, 40, 34), 1); c.line([(12, 15), (16, 17)], (90, 40, 34), 1)


def mat(c):
    c.slab([(9, 6), (31, 6), (24, 17), (3, 17)], (120, 88, 140), .5, lambda x, y: .1 if int(y) % 3 == 0 else 0)
    c.slab([(2, 15), (25, 15), (25, 21), (2, 21)], (120, 88, 140), .5, lambda x, y: .3 - abs(y - 17) * .13); c.ball(3.5, 18.2, 2.4, 3, (170, 140, 190)); c.px([(3, 18)], (90, 62, 110))


def globe(c):
    c.line([(6, 3), (2, 10), (4, 18), (11, 22), (18, 20)], (176, 128, 58), 2)
    c.ball(13, 11, 9, 9, (70, 126, 176))
    land = [(8, 6), (9, 6), (10, 6), (9, 7), (10, 7), (11, 7), (8, 8), (9, 8), (10, 8), (9, 9), (10, 10), (10, 11), (11, 12), (16, 8), (17, 8), (18, 8), (16, 9), (17, 9), (18, 9), (17, 10), (18, 10), (16, 12), (17, 12), (17, 13), (16, 14), (12, 16), (13, 16)]
    for x, y in land: c.a[y, x] = (*(np.clip(c.a[y, x, :3].astype(int) * 0 + np.array([104, 156, 80]) * (1.12 if y < 10 else .86), 0, 255)).astype(int), 255)
    c.tube(10, 16, 22, 24, WOODC); c.tube(7, 19, 24, 27, WOODC)


def abacus(c):
    for y in (2, 22): c.tube(1, 27, y, y + 3, WOODC)
    c.tube(1, 4, 2, 25, WOODC); c.tube(24, 27, 2, 25, WOODC)
    for y, col, xs in ((8, RED, (7, 10, 19)), (13, GOLD, (7, 16, 19)), (18, BLUE, (10, 13, 19))):
        c.line([(4, y), (23, y)], (90, 60, 40)); [c.ball(x + 1, y + .5, 1.9, 2.4, col) for x in xs]


def letters(c):
    c.slab([(1, 2), (17, 2), (17, 15), (8, 15), (5, 19), (5, 15), (1, 15)], CREAM, .72)
    c.slab([(12, 9), (30, 9), (30, 22), (27, 22), (27, 26), (22, 22), (12, 22)], (96, 142, 186), .6)
    c.line([(5, 12), (9, 5), (13, 12)], (92, 46, 34), 2); c.line([(7, 10), (11, 10)], (92, 46, 34), 1)
    w = (248, 240, 220); c.line([(16, 13), (26, 13)], w); c.line([(21, 11), (21, 13)], w); c.line([(24, 13), (17, 20)], w); c.line([(18, 15), (25, 20)], w)


def cards(c):
    c.slab([(2, 5), (13, 2), (17, 20), (6, 23)], (150, 52, 56), .55); c.slab([(4, 7), (12, 5), (15, 18), (8, 20)], (196, 92, 84), .55)
    c.slab([(14, 6), (27, 6), (27, 25), (14, 25)], CREAM, .75)
    c.ball(20.5, 15.5, 3.6, 3.6, GOLD); c.px([(16, 8), (17, 8), (16, 9), (24, 23), (25, 23), (25, 22)], RED)


def megaphone(c):
    c.slab([(6, 9), (24, 2), (24, 22), (6, 15)], (200, 66, 56), .5, lambda x, y: (12 - y) * .035)
    c.ball(25, 12, 3, 10.5, (240, 214, 150)); c.tube(2, 7, 8, 16, (226, 206, 168)); c.tube(9, 13, 16, 23, WOODC)


def quill_page(c):
    c.slab([(2, 4), (19, 4), (19, 25), (2, 25)], CREAM, .72)
    for y in (9, 12, 15, 18): c.line([(5, y), (14 - (y % 2) * 3, y)], (150, 112, 80))
    c.slab([(14, 18), (18, 8), (26, 1), (27, 4), (22, 13)], (96, 150, 176), .6, lambda x, y: .16 if (x + y) % 4 < 1 else 0); c.line([(12, 21), (24, 5)], (60, 74, 92))


def crunch(c):
    skin = (226, 170, 130)
    c.slab([(1, 21), (31, 21), (31, 24), (1, 24)], (110, 84, 132), .45)
    c.line([(8, 20), (14, 14)], (110, 150, 90), 5); c.line([(9, 20), (18, 20)], DARK, 4); c.line([(18, 19), (22, 11)], DARK, 4); c.line([(22, 11), (27, 19)], skin, 3)
    c.line([(26, 20), (30, 20)], RED, 2); c.line([(14, 13), (20, 12)], skin, 2); c.ball(15, 8, 3.8, 3.8, skin); c.ball(14, 6, 4, 2.8, (110, 66, 42))


for n, w, h, f in (('cycling', 34, 24, bicycle), ('swimming', 33, 24, goggles), ('sports', 26, 26, football), ('jumping_jacks', 32, 27, rope), ('squats', 24, 28, kettlebell),
                   ('plank', 25, 27, stopwatch), ('yoga', 33, 24, mat), ('study_geography', 25, 29, globe), ('study_math', 29, 27, abacus), ('language_learning', 32, 28, letters),
                   ('memory_training', 30, 28, cards), ('public_speaking', 30, 25, megaphone), ('writing', 29, 28, quill_page), ('sit_ups', 33, 26, crunch)):
    icon(n, w, h, f)

# ---- Equipment room, and the activities that came with it
RUBBER, PAD_RED, LEAF = (58, 58, 70), (168, 58, 52), (96, 140, 72)


def ring(c, cx, cy, r_in, r_out, color, shade=None):
    def inside(x, y): return r_in <= math.hypot(x - cx, y - cy) <= r_out
    c.paint(inside, shade or (lambda x, y: .62 - (y - cy) / r_out * .28), color)


def bar(c, x0, x1, y, color=STEEL, thick=2):
    c.slab([(x0, y), (x1, y), (x1, y + thick - 1), (x0, y + thick - 1)], color, .5, lambda x, yy: .28 if yy < y + 1 else -.1)


def post(c, x, y0, y1, color=STEEL, thick=2):
    c.slab([(x, y0), (x + thick - 1, y0), (x + thick - 1, y1), (x, y1)], color, .5, lambda xx, y: .22 if xx < x + 1 else -.12)


def eq_barbell(c):
    bar(c, 0, 37, 13, thick=2)
    for x, h, col in ((5, 10, PAD_RED), (8, 8, RUBBER), (26, 8, RUBBER), (29, 10, PAD_RED)): c.tube(x, x + 3, 14 - h, 14 + h, col)
    c.tube(12, 13, 11, 17, STEEL); c.tube(25, 26, 11, 17, STEEL)


def eq_bench(c):
    post(c, 7, 14, 23, RUBBER); post(c, 26, 14, 23, RUBBER); bar(c, 4, 11, 23, RUBBER); bar(c, 23, 30, 23, RUBBER); bar(c, 7, 27, 17, STEEL)
    c.slab([(1, 9), (33, 9), (33, 14), (1, 14)], PAD_RED, .5, lambda x, y: .3 if y < 11 else (-.12 if y > 13 else .05))


def eq_machines(c):
    for x in (3, 25): post(c, x, 2, 28, RUBBER, 3)
    bar(c, 3, 27, 2, RUBBER, 3); bar(c, 1, 29, 28, RUBBER, 3); post(c, 15, 4, 12, (190, 190, 200), 1)
    for i, y in enumerate(range(13, 28, 3)): c.slab([(8, y), (22, y), (22, y + 1), (8, y + 1)], GOLD if i == 1 else STEEL, .45 if i == 1 else .4, lambda x, yy: .2 if x < 12 else 0)
    bar(c, 9, 21, 7, STEEL)


def eq_medicine_ball(c):
    c.ball(13, 13, 11.5, 11.5, (150, 88, 52))
    for t in np.linspace(-1, 1, 60):
        for sx in (-1, 1):
            x, y = 13 + sx * (10.5 - 6.5 * (1 - t * t)), 13 + 10.5 * t * .82
            if math.hypot(x - 13, y - 13) < 10.8: c.px([(int(x), int(y))], (84, 44, 30))
    c.slab([(9, 11), (17, 11), (17, 15), (9, 15)], CREAM, .65)
    c.line([(11, 13), (15, 13)], (110, 70, 46))


def eq_pull_up_bar(c):
    for x in (3, 29): post(c, x, 3, 27, WOODC, 3)
    bar(c, 1, 33, 5, STEEL, 3); bar(c, 0, 8, 27, WOODC, 3); bar(c, 26, 34, 27, WOODC, 3)
    for x in (10, 22): c.tube(x, x + 4, 5, 8, RUBBER)


def eq_dip_bars(c):
    for x, y in ((10, 4), (31, 4), (3, 10), (24, 10)): post(c, x, y, y + 16, STEEL)
    bar(c, 8, 34, 3, RUBBER, 3); bar(c, 1, 27, 9, PAD_RED, 3); c.line([(3, 25), (10, 20)], DARK, 2); c.line([(24, 25), (31, 20)], DARK, 2)


def eq_rings(c):
    for x in (7, 23): c.slab([(x - 1, 0), (x + 1, 0), (x + 1, 14), (x - 1, 14)], (196, 150, 70), .55, lambda xx, y: .12 if int(y) % 4 < 2 else -.08)
    ring(c, 7.5, 20.5, 4.2, 7, (190, 128, 74)); ring(c, 23.5, 20.5, 4.2, 7, (190, 128, 74))


def eq_bands(c):
    for r, col, dx, dy in ((9.5, LEAF, 0, 0), (8, (206, 128, 54), 8, 4)):
        c.paint(lambda x, y: .62 <= math.hypot((x - 11 - dx) / (r + 1), (y - 11 - dy) / r) <= 1, lambda x, y: .72 - (y - 4 - dy) / 26 + (.12 if int(x + y) % 5 == 0 else 0), col)


def eq_ab_wheel(c):
    c.ball(17, 13, 10.5, 10.5, RUBBER); ring(c, 17, 13, 7, 8.4, PAD_RED); c.ball(17, 13, 3, 3, STEEL)
    c.tube(0, 9, 11, 15, (120, 84, 60)); c.tube(25, 34, 11, 15, (120, 84, 60))
    for x in (2, 4, 6, 28, 30, 32): c.line([(x, 12), (x, 14)], (70, 46, 36))


def eq_stability_ball(c):
    c.ball(14, 14, 13, 13, (92, 146, 176))
    for k in (-.55, -.1, .35):
        for t in np.linspace(-1, 1, 60):
            x = 14 + t * 12.6 * math.sqrt(1 - k * k); y = 14 + k * 13 + 2.6 * math.sqrt(max(0, 1 - t * t))
            if math.hypot(x - 14, y - 14) < 12.4: c.px([(int(x), int(y))], (64, 110, 140))
    c.px([(8, 6), (9, 5), (10, 5), (8, 7)], (226, 240, 246))


def eq_step_box(c):
    c.slab([(3, 6), (9, 1), (31, 1), (26, 6)], (206, 150, 92), .8)
    c.slab([(26, 6), (31, 1), (31, 19), (26, 25)], WOODC, .28)
    c.slab([(3, 6), (26, 6), (26, 25), (3, 25)], WOODC, .6, lambda x, y: -.14 if int(y - 6) % 6 == 0 else noise(x // 3, y) * .12)
    c.slab([(11, 13), (18, 13), (18, 16), (11, 16)], (66, 40, 28), .3)


def eq_treadmill(c):
    c.slab([(1, 23), (29, 19), (33, 21), (33, 23), (5, 27), (1, 27)], RUBBER, .42, lambda x, y: .2 if y < 24 - x * .1 else 0)
    c.line([(28, 20), (24, 6)], STEEL, 3); c.line([(24, 9), (14, 10)], RUBBER, 2)
    c.slab([(19, 1), (29, 3), (28, 8), (18, 6)], DARK, .5); c.slab([(21, 3), (26, 4), (26, 6), (21, 5)], (120, 190, 160), .7)


def eq_rower(c):
    c.slab([(5, 19), (37, 21), (37, 22), (5, 21)], STEEL, .55); post(c, 34, 21, 25, RUBBER); post(c, 7, 19, 25, RUBBER)
    c.ball(7, 13, 6.5, 7, RUBBER); ring(c, 7, 13, 3.2, 4.4, STEEL); c.line([(11, 11), (20, 12)], (196, 150, 70), 1); c.line([(20, 9), (20, 15)], WOODC, 2)
    c.slab([(23, 16), (31, 16), (31, 19), (23, 19)], PAD_RED, .55, lambda x, y: .2 if y < 17 else 0); c.line([(14, 20), (16, 15)], DARK, 3)


def rowing_oars(c):
    for flip in (False, True):
        def m(x): return 29 - x if flip else x
        c.line([(m(4), 27), (m(20), 8)], (198, 142, 84), 2); c.line([(m(5), 27), (m(20), 9)], (132, 84, 50), 1)
        c.slab([(m(18), 9), (m(23), 1), (m(28), 3), (m(26), 8), (m(21), 11)], RED if flip else BLUE, .55, lambda x, y: .2 if y < 5 else 0)


def boot(c):
    c.slab([(6, 2), (15, 2), (16, 11), (25, 14), (28, 17), (28, 21), (5, 21), (5, 12)], (150, 94, 52), .55, lambda x, y: (12 - y) * .015 + (.12 if x < 9 else 0))
    c.slab([(4, 21), (28, 21), (28, 24), (4, 24)], (70, 46, 36), .45, lambda x, y: .15 if y < 22 else 0)
    c.slab([(5, 1), (16, 1), (16, 4), (5, 4)], CREAM, .7); c.slab([(22, 15), (27, 16), (28, 20), (22, 20)], (112, 66, 40), .5)
    for x, y in ((14, 7), (15, 10), (18, 12)): c.line([(x - 3, y), (x + 1, y)], (236, 206, 130))


def eq_cables(c):
    for x in (3, 29): post(c, x, 2, 28, RUBBER, 3)
    bar(c, 3, 31, 2, RUBBER, 3); bar(c, 1, 7, 28, RUBBER, 3); bar(c, 24, 34, 28, RUBBER, 3)
    for y in range(13, 27, 3): c.slab([(25, y), (33, y), (33, y + 1), (25, y + 1)], GOLD if y == 16 else STEEL, .45, lambda x, yy: .2 if x < 28 else 0)
    c.ball(13, 7, 2.8, 2.8, (190, 190, 200)); c.line([(13, 10), (13, 17)], (60, 54, 66), 1)
    c.slab([(8, 18), (19, 18), (19, 20), (8, 20)], PAD_RED, .55, lambda x, y: .2 if y < 19 else 0); c.line([(10, 17), (13, 15), (16, 17)], STEEL, 1)


def eq_foam_roller(c):
    c.slab([(7, 4), (28, 4), (31, 6), (33, 10), (33, 14), (31, 18), (28, 20), (7, 20)], (72, 132, 140), .62, lambda x, y: -(y - 5) * .028 + (-.16 if int(x) % 5 == 2 else 0) + (-.1 if int(y) % 5 == 2 else 0))
    c.ball(7.5, 12, 6, 8, (72, 132, 140)); c.ball(7.5, 12, 3.4, 5, (44, 40, 52))
    c.paint(lambda x, y: ((x - 7.5) / 2.2) ** 2 + ((y - 12.4) / 3.6) ** 2 <= 1, lambda x, y: .15, (60, 44, 50))


def eq_elliptical(c):
    c.slab([(2, 25), (33, 25), (33, 28), (2, 28)], RUBBER, .45, lambda x, y: .2 if y < 26 else 0)
    c.ball(9, 19, 7, 7, RUBBER); ring(c, 9, 19, 3.4, 4.8, STEEL)
    c.line([(9, 21), (30, 22)], STEEL, 2); c.slab([(18, 18), (28, 19), (28, 21), (18, 20)], PAD_RED, .55)
    c.line([(29, 25), (24, 6)], STEEL, 3); c.line([(20, 21), (17, 3)], (196, 150, 70), 2); c.line([(17, 3), (13, 2)], RUBBER, 2)
    c.slab([(21, 2), (30, 4), (29, 8), (20, 6)], DARK, .5); c.slab([(23, 4), (27, 5), (27, 6), (23, 5)], (120, 190, 160), .7)


def eq_stair_climber(c):
    for i in range(4):
        x, y = 4 + i * 6, 23 - i * 5
        c.slab([(x, y), (32, y), (32, y + 5), (x, y + 5)], RUBBER, .34, lambda xx, yy: .05)
        c.slab([(x, y), (32, y), (32, y + 1), (x, y + 1)], STEEL, .6)
    c.line([(3, 17), (22, 1)], (196, 150, 70), 2); c.line([(4, 17), (4, 23)], STEEL, 2)
    c.slab([(23, 1), (32, 1), (32, 6), (23, 6)], DARK, .5); c.slab([(25, 3), (30, 3), (30, 4), (25, 4)], (120, 190, 160), .7)


def eq_punching_bag(c):
    for x in (7, 15): c.line([(11, 1), (x, 7)], STEEL, 1)
    c.slab([(9, 0), (13, 0), (13, 1), (9, 1)], RUBBER, .5)
    c.tube(3, 19, 7, 30, PAD_RED); c.ball(11, 30, 8, 2.4, PAD_RED)
    for y in (9, 24): c.tube(3, 19, y, y + 2, RUBBER)


for n, w, h, f in (('eq_barbell', 38, 28, eq_barbell), ('eq_bench', 35, 26, eq_bench), ('eq_machines', 31, 32, eq_machines), ('eq_medicine_ball', 26, 26, eq_medicine_ball),
                   ('eq_pull_up_bar', 35, 31, eq_pull_up_bar), ('eq_dip_bars', 36, 28, eq_dip_bars), ('eq_rings', 31, 29, eq_rings), ('eq_bands', 32, 26, eq_bands),
                   ('eq_ab_wheel', 35, 27, eq_ab_wheel), ('eq_stability_ball', 28, 28, eq_stability_ball), ('eq_step_box', 34, 28, eq_step_box),
                   ('eq_treadmill', 35, 29, eq_treadmill), ('eq_rower', 39, 27, eq_rower), ('rowing', 30, 29, rowing_oars), ('walking', 31, 26, boot),
                   ('eq_cables', 36, 32, eq_cables), ('eq_foam_roller', 35, 25, eq_foam_roller), ('eq_elliptical', 35, 30, eq_elliptical),
                   ('eq_stair_climber', 34, 30, eq_stair_climber), ('eq_punching_bag', 23, 34, eq_punching_bag)):
    icon(n, w, h, f)

# ---- Home equipment, and the activities that came with it
def scissors_yarn(c):
    c.ball(11, 17, 9.5, 9.5, (196, 92, 84))
    for k in (-6, -2, 2, 6):
        for t in np.linspace(-1, 1, 40):
            x, y = 11 + k + t * 5, 17 + t * 8 - k * .4
            if math.hypot(x - 11, y - 17) < 8.8: c.px([(int(x), int(y))], (146, 58, 56))
    c.line([(18, 23), (24, 25), (29, 23)], (170, 74, 68), 2)
    for flip in (False, True):
        def m(x): return 42 - x if flip else x
        c.line([(m(26), 1), (m(19), 15)], (214, 214, 222) if flip else STEEL, 2)
        ring(c, m(26) + .5, 19, 2.3, 4.6, BLUE)
    c.px([(21, 11), (20, 11)], DARK)


def cooking_pot(c):
    for x, y in ((11, 1), (16, 0), (21, 1)): c.line([(x, y + 5), (x + 1, y + 3), (x, y + 1)], (236, 226, 206))
    c.tube(5, 27, 11, 25, (176, 72, 60), taper=1); c.ball(16, 25, 10, 2.2, (150, 58, 50))
    c.slab([(4, 9), (28, 9), (28, 11), (4, 11)], (206, 104, 84), .62)
    c.slab([(7, 7), (25, 7), (27, 8), (5, 8)], (206, 104, 84), .8)
    c.slab([(0, 13), (4, 13), (4, 16), (0, 16)], RUBBER, .5); c.slab([(28, 13), (32, 13), (32, 16), (28, 16)], RUBBER, .5)
    c.line([(23, 8), (30, 0)], (198, 142, 84), 2)


def seedling(c):
    c.tube(5, 21, 16, 28, (190, 104, 66), taper=3); c.slab([(3, 13), (23, 13), (23, 16), (3, 16)], (206, 122, 78), .62, lambda x, y: .15 if y < 14 else 0)
    c.slab([(5, 12), (21, 12), (21, 13), (5, 13)], (92, 60, 44), .4)
    c.line([(13, 12), (13, 5)], (84, 124, 62), 2)
    c.slab([(13, 7), (17, 2), (24, 1), (22, 6), (17, 8)], LEAF, .6, lambda x, y: .16 if y < 4 else -.05)
    c.slab([(13, 9), (9, 4), (2, 3), (4, 8), (9, 10)], LEAF, .5, lambda x, y: .16 if y < 6 else -.05)


def hammer_wrench(c):
    c.line([(5, 4), (25, 25)], STEEL, 3); ring(c, 26, 25.5, 1.8, 4.2, STEEL)
    c.ball(4.5, 4.5, 4.4, 4.4, STEEL); c.a[0:4, 0:4] = 0; c.a[1:5, 2:5] = 0
    c.line([(6, 27), (20, 10)], WOODC, 3)
    c.slab([(14, 7), (19, 2), (29, 10), (25, 15)], RUBBER, .55, lambda x, y: .22 if y < x * .8 - 8 else 0)
    c.slab([(14, 7), (19, 2), (17, 1), (11, 4)], RUBBER, .7)


for n, w, h, f in (('crafts', 32, 28, scissors_yarn), ('cooking', 33, 28, cooking_pot), ('gardening', 26, 29, seedling), ('tools', 31, 30, hammer_wrench)):
    icon(n, w, h, f)

# ---- Icons that were cropped too tightly before
save(cut('6', (690, 684, 738, 749), 27, 50), 'icons/puzzles')
save(cut('4', (70, 1244, 134, 1304), 27, 60), 'icons/tab_hero')
save(cut('6', (686, 818, 746, 884), 26, 45), 'icons/journaling')

# ================================================================ room items
attic = Image.open(f'{OUT}/room/attic.png').convert('RGB')
A = np.array(attic).astype(float)

# Rugs: the attic's own rug, rewoven in other colors, so the light and perspective match.
CX, CY, RX, RY = 107.5, 127, 42.5, 13.2
for name, rings in {
    'rug_green': [(.36, (196, 186, 128)), (.44, (70, 104, 58)), (.66, (104, 142, 82)), (.74, (206, 194, 140)), (.86, (70, 108, 62)), (1.1, (46, 78, 50))],
    'rug_royal': [(.34, (222, 172, 74)), (.42, (120, 28, 36)), (.62, (168, 44, 46)), (.70, (222, 172, 74)), (.86, (150, 34, 42)), (1.1, (96, 20, 32))],
}.items():
    im = np.zeros((RH, RW, 4), np.uint8)
    for y in range(112, 143):
        for x in range(62, 153):
            d = math.sqrt(((x + .5 - CX) / RX) ** 2 + ((y + .5 - CY) / RY) ** 2)
            if d > 1: continue
            col = next(c for r, c in rings if d <= r)
            ang = math.atan2((y + .5 - CY) / RY, (x + .5 - CX) / RX)
            if .75 < d < .83 and math.cos(ang * 14) > .45: col = rings[3][1]
            lum = A[y, x] @ (.299, .587, .114) / 150
            weave = .96 if y % 2 == 0 else 1.02
            im[y, x] = (*np.clip(np.array(col) * (.62 + .42 * min(lum, 1.15)) * weave, 0, 255).astype(int), 255)
    save(Image.fromarray(im, 'RGBA'), f'cosmetics/{name}')

plant = cut('8', (100, 978, 176, 1050), 40, 60, 28, fringe=210)
room_item('plant_monstera', shadow(16, 137, 13, 4), placed(tone(plant, (.92, .86, .8)), 16 - plant.width // 2, 138 - plant.height))

c = Canvas(RW, RH)
c.tube(143, 151, 26, 34, (178, 98, 60), taper=1.2); c.tube(142, 152, 25, 28, (190, 108, 66))
rib = lambda x, y: .12 if int(x) % 2 else -.06
c.tube(145, 150, 13, 25, (84, 136, 78), texture=rib); c.ball(147.5, 14, 2.6, 3, (84, 136, 78), texture=rib); c.tube(150, 153, 15, 19, (84, 136, 78)); c.tube(142, 145, 17, 21, (84, 136, 78))
c.px([(147, 10), (148, 10), (147, 11)], (226, 110, 130)); room_item('plant_cactus', c.outline())

c = Canvas(RW, RH)
for x0, y0 in ((61, 73), (66, 69), (71, 74)):
    c.tube(x0, x0 + 4, y0, 81, (226, 200, 158)); c.px([(x0 + 1, y0 + 2), (x0 + 1, y0 + 3), (x0 + 3, y0 + 2)], (248, 232, 200))
c.slab([(59, 81), (77, 81), (75, 83), (61, 83)], (150, 104, 52), .5); c.outline()
for x0, y0 in ((62, 73), (67, 69), (72, 74)): c.px([(x0, y0 - 1), (x0, y0 - 2), (x0 + 1, y0 - 1), (x0 + 1, y0 - 2), (x0, y0 - 3)], (255, 190, 70)); c.px([(x0, y0 - 1), (x0 + 1, y0 - 1)], (255, 244, 190))
room_item('light_candles', glow(68, 70, 17), c)

wire = Canvas(RW, RH); lights = Image.new('RGBA', (RW, RH)); bulbs = []
for (x0, y0), (x1, y1) in (((2, 50), (36, 26)), ((36, 26), (68, 13)), ((68, 13), (106, 22))):
    for t in np.linspace(0, 1, 60):
        x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + 7 * math.sin(math.pi * t); wire.px([(int(x), int(y))], (44, 26, 20))
    for t in (.12, .31, .5, .69, .88): bulbs.append((int(x0 + (x1 - x0) * t), int(y0 + (y1 - y0) * t + 7 * math.sin(math.pi * t)) + 1))
for i, (x, y) in enumerate(bulbs):
    col = ((255, 206, 110), (255, 150, 120), (150, 206, 240))[i % 3]
    lights.alpha_composite(glow(x + .5, y + 1, 4.5, col, 96)); wire.px([(x, y), (x + 1, y), (x, y + 1), (x + 1, y + 1)], col); wire.px([(x, y)], (255, 250, 226))
room_item('light_fairy', lights, wire)

c = Canvas(RW, RH)
# Beanbag: a wide, slumped sack with a sunken seat, one fold and a stitched band.
def sack(x, y):
    lean = (x - 67) + (y - 128) * .25  # slumps to one side
    rx = 15 if y > 128 else 15 - ((128 - y) / 13) ** 1.6 * 9
    return 115 <= y <= 137 and abs(lean) <= rx * math.sqrt(max(0, 1 - max(0, (y - 130) / 7.6) ** 4))


def sack_shade(x, y):
    level = .8 - (y - 115) / 22 * .45 + (x - 67) * .008
    if (x - 66) ** 2 / 58 + (y - 121) ** 2 / 9 < 1: level -= .2 - (y - 118) * .03  # where you sit
    if abs((y - 127) - ((x - 67) / 9) ** 2 * 1.6) < .6 and abs(x - 67) < 12: level -= .14  # fold
    return level + noise(x, y) * .05


c.paint(sack, sack_shade, (62, 98, 150))
room_item('seat_beanbag', shadow(68, 136, 17, 4), c.outline())

pillow = np.array(ref('3').crop((172, 520, 292, 640))).astype(int)
m = (pillow[..., 1] > pillow[..., 0] + 2) & (pillow[..., 1] > pillow[..., 2] + 12)
m = biggest_parts(m, 1); ys, xs = np.where(m); p = pillow[ys.min():ys.max() + 1, xs.min():xs.max() + 1]; pm = m[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
cush = Canvas(RW, RH)
cush.ball(162, 130, 12.5, 6.2, (166, 62, 60), texture=lambda x, y: noise(x, y) * .07); cush.ball(162, 127.5, 10.5, 4, (176, 70, 64), texture=lambda x, y: noise(x, y) * .07 + .05)
cush.px([(161, 127), (162, 127)], (96, 26, 34)); cush.px([(150, 130), (173, 130), (151, 131), (172, 131)], (222, 172, 74)); room_item('seat_cushion', shadow(162, 135, 14, 3), cush.outline())

c = Canvas(RW, RH)
c.tube(158, 166, 26, 29, WOODC); c.tube(161, 163, 23, 26, (176, 128, 58)); c.line([(155, 11), (154, 17), (157, 23), (162, 24)], (176, 128, 58), 1)
c.ball(162.5, 16, 7, 7, (72, 122, 166))
for x, y in [(158, 12), (159, 12), (160, 12), (159, 13), (160, 13), (161, 13), (159, 14), (160, 15), (160, 16), (161, 17), (161, 18), (165, 13), (166, 13), (167, 13), (165, 14), (166, 14), (167, 14), (166, 15), (167, 15), (165, 17), (166, 17), (166, 18), (165, 19)]: c.px([(x, y)], (126, 160, 84) if y < 15 else (92, 124, 66))
room_item('shelf_globe', c.outline())

c = Canvas(RW, RH)
gold = (222, 166, 58)
c.tube(158, 167, 26, 29, (96, 58, 40)); c.tube(161, 164, 20, 26, gold); c.ball(162.5, 20.5, 2.6, 1.6, gold)
c.line([(157, 10), (155, 11), (155, 14), (158, 16)], gold, 1); c.line([(168, 10), (170, 11), (170, 14), (167, 16)], gold, 1)
c.ball(162.5, 10, 5.6, 9.5, gold, clip=lambda x, y: y >= 9); c.tube(157, 168, 8, 10, (240, 196, 92)); c.px([(160, 12), (160, 13), (160, 14)], (255, 244, 200))
room_item('shelf_trophies', c.outline())

view = np.array(ref('widgets').crop((365, 690, 756, 990))).astype(int)
paint_px = grid_sample(view, np.ones(view.shape[:2], bool), 17, 12); paint_px[..., :3] = np.clip(paint_px[..., :3] * 1.18 + 6, 0, 255)
c = Canvas(RW, RH); c.slab([(3, 52), (23, 52), (23, 67), (3, 67)], (170, 118, 58), .5, lambda x, y: .22 if y < 53 or x < 4 else (-.15 if y > 67 or x > 23 else 0))
c.over(Image.fromarray(paint_px, 'RGBA'), 5, 54); room_item('wall_painting', placed(tone(shadow(14, 69, 10, 1, 60), (1, 1, 1)), 0, 0), c.outline())

c = Canvas(RW, RH)
c.slab([(3, 52), (12, 53), (23, 52), (24, 68), (14, 67), (3, 68)], (206, 172, 116), .56, lambda x, y: noise(x, y) * .16)
sea = [(6, 56), (7, 56), (8, 56), (6, 57), (7, 57), (8, 58), (9, 57), (16, 61), (17, 61), (18, 61), (17, 62), (18, 62), (19, 62), (18, 63)]
c.px(sea, (134, 132, 86)); c.px([(9, 60), (11, 61), (12, 62), (14, 60), (15, 58), (17, 57), (19, 56)], (140, 66, 44)); c.px([(20, 55), (22, 55), (21, 56), (20, 57), (22, 57)], (176, 42, 38))
c.px([(13, 54), (13, 55), (13, 56), (12, 55), (14, 55)], (110, 74, 48)); room_item('wall_map', c.outline())

# ================================================================ worn items and pets
def worn(name, img, x, y):
    im = Image.new('RGBA', (AW, AH)); im.alpha_composite(img, (x, y + PAD)); save(im, f'cosmetics/{name}')


c = Canvas(AW, AH)
knit = lambda x, y: (.07 if int(x) % 3 == 0 else -.02) + (.04 if int(y) % 2 else 0)
c.ball(21.5, 24, 17.5, 17, (178, 58, 52), clip=lambda x, y: y < 24, texture=knit)
c.tube(3, 40, 22, 28, (150, 44, 42), texture=lambda x, y: .12 if int(x) % 3 == 0 else -.05); c.ball(21.5, 6, 4.6, 4.4, (232, 220, 200), texture=lambda x, y: noise(x, y) * .2)
save(c.outline().image(), 'cosmetics/hat_beanie')

scarf = cut('8', (340, 784, 408, 838), 23, 60, 14); worn('neck_scarf', scarf, 21 - scarf.width // 2, 35)
owl = cut('1', (76, 708, 112, 756), 24, 60, 18, fringe=230); save(owl, 'cosmetics/pet_owl')

c = Canvas(24, 19)
c.ball(12, 13, 10.5, 10.5, (98, 190, 104), clip=lambda x, y: y < 17.5); c.px([(8, 5), (9, 5), (7, 6), (8, 6), (7, 7)], (226, 255, 214))
c.px([(8, 10), (8, 11), (15, 10), (15, 11)], (34, 52, 40)); c.px([(11, 13), (12, 13)], (40, 84, 52)); c.px([(6, 13), (7, 13), (17, 13), (16, 13)], (232, 150, 150))
save(c.outline().image(), 'cosmetics/pet_slime')

c = Canvas(AW, AH); g = (226, 170, 60)
c.slab([(12, 18), (31, 18), (31, 12), (32, 7), (28, 11), (25, 11), (22, 4), (21, 4), (18, 11), (15, 11), (11, 7), (12, 12)], g, .55, lambda x, y: .22 - abs(x - 23) * .025 + (.12 if int(y) == 16 else 0))
c.tube(11, 32, 15, 19, g, texture=lambda x, y: .1); c.px([(21, 16), (22, 16), (21, 17), (22, 17)], (190, 40, 50)); c.px([(15, 16), (15, 17)], (60, 110, 190)); c.px([(28, 16), (28, 17)], (70, 150, 90))
c.px([(21, 4), (11, 7), (32, 7)], (255, 240, 190)); save(c.outline(.4).image(), 'cosmetics/hat_crown')

# ================================================================ fix-ups of icons cut in v1.1.0
coach = Image.open(f'{OUT}/icons/tab_coach.png').convert('RGBA'); a = np.array(coach)
op = biggest_parts(a[..., 3] > 0, 1); a[~op] = 0; ys, xs = np.where(op); save(Image.fromarray(a[ys.min():ys.max() + 1, xs.min():xs.max() + 1], 'RGBA'), 'icons/tab_coach')
