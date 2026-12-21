"""Builds cosmetic PNGs for the new character (43x89 canvas, 10 px headroom) and the room (192x144)."""
import sys; sys.path.insert(0, '.')
import colorsys
import numpy as np
from PIL import Image, ImageDraw
from cutout import cutout

OUT = sys.argv[1]
AW, AH, PAD = 43, 89, 10          # avatar canvas; sprite rows start at PAD
RW, RH = 192, 144                 # room canvas
OUTLINE = (40, 24, 16, 255)

def clean_edges(img):
    a = np.array(img).astype(int)
    H, W = a.shape[:2]
    for _ in range(2):
        op = a[..., 3] > 0
        for y in range(H):
            for x in range(W):
                if not op[y, x]: continue
                edge = any(not (0 <= y+dy < H and 0 <= x+dx < W) or not op[y+dy, x+dx] for dy, dx in ((1,0),(-1,0),(0,1),(0,-1)))
                h, l, s = colorsys.rgb_to_hls(*(a[y, x, :3]/255))
                if edge and l > 0.72 and s < 0.5: a[y, x, 3] = 0
    return Image.fromarray(a.astype(np.uint8), 'RGBA')

def outline(img):
    a = np.array(img)
    op = a[..., 3] > 0
    H, W = op.shape
    out = a.copy()
    for y in range(H):
        for x in range(W):
            if op[y, x]: continue
            if any(0 <= y+dy < H and 0 <= x+dx < W and op[y+dy, x+dx] for dy, dx in ((1,0),(-1,0),(0,1),(0,-1))):
                out[y, x] = OUTLINE
    return Image.fromarray(out, 'RGBA')

def shade_fill(size, shapes, base, light=None, dark=None):
    """Draws shapes in one material with simple top-left light / bottom-right shadow, then outlines."""
    base = np.array(base, float)
    light = tuple(np.clip(base*1.22+18, 0, 255).astype(int)) if light is None else light
    dark = tuple(np.clip(base*0.7, 0, 255).astype(int)) if dark is None else dark
    m = Image.new('1', size, 0); d = ImageDraw.Draw(m)
    for shape in shapes:
        kind, rest = shape[0], shape[1:]
        if kind == 'rounded_rectangle': d.rounded_rectangle(rest[0][0], radius=rest[0][1], fill=1)
        elif kind in ('pieslice', 'chord'): getattr(d, kind)(rest[0], rest[1], rest[2], fill=1)
        else: getattr(d, kind)(rest[0], fill=1)
    mask = np.array(m)
    H, W = mask.shape
    out = np.zeros((H, W, 4), np.uint8)
    for y in range(H):
        for x in range(W):
            if not mask[y, x]: continue
            c = tuple(base.astype(int))
            if (x+1 >= W or not mask[y, x+1]) or (y+1 >= H or not mask[y+1, x]): c = dark
            elif (x-1 < 0 or not mask[y, x-1]) or (y-1 < 0 or not mask[y-1, x]): c = light
            out[y, x] = (*c, 255)
    return Image.fromarray(out, 'RGBA')

def stack(*imgs):
    base = imgs[0].copy()
    for im in imgs[1:]: base.alpha_composite(im)
    return base

def save(img, name):
    img.save(f'{OUT}/{name}.png', optimize=True)

# ---------------- Avatar items (canvas 43x89; head top ~PAD+3, eyes rows PAD+24..29) ----------------
def at(y): return y + PAD

# Beanie: dome over the hair with a ribbed band and a pompom.
beanie = shade_fill((AW, AH), [('ellipse', (5, at(-2), 37, at(26))), ], (176, 58, 52))
beanie = Image.fromarray(np.where((np.arange(AH)[:, None, None] <= at(15)), np.array(beanie), 0).astype(np.uint8), 'RGBA')
band = shade_fill((AW, AH), [('rectangle', (4, at(12), 38, at(17)))], (140, 44, 40))
ba = np.array(band)
for x in range(4, 39, 2): ba[at(12):at(18), x, :3] = (ba[at(12):at(18), x, :3] * 0.85).astype(np.uint8)
pom = shade_fill((AW, AH), [('ellipse', (17, at(-8), 25, at(-1)))], (235, 225, 210))
save(outline(stack(beanie, Image.fromarray(ba, 'RGBA'), pom)), 'hat_beanie')

# Crown: gold band with three points and gems.
crown = shade_fill((AW, AH), [('rectangle', (12, at(4), 30, at(9))), ('polygon', [(12, at(4)), (14, at(-3)), (17, at(4))]),
                               ('polygon', [(18, at(4)), (21, at(-5)), (24, at(4))]), ('polygon', [(25, at(4)), (28, at(-3)), (30, at(4))])], (232, 181, 58))
c = np.array(crown)
for gx, col in ((15, (60, 120, 200)), (21, (200, 50, 60)), (27, (60, 160, 90))):
    c[at(6):at(8), gx:gx+2] = (*col, 255)
save(outline(Image.fromarray(c, 'RGBA')), 'hat_crown')

# Wizard hat from the reference shop art, scaled to the head.
hat = outline(clean_edges(cutout(Image.open(sys.argv[2]), (98, 778, 180, 842), 2.2)))
hat = hat.resize((int(hat.width*1.25), int(hat.height*1.25)), Image.NEAREST)
canvas = Image.new('RGBA', (AW, AH)); canvas.alpha_composite(hat, (max(0, (AW-hat.width)//2 - 1), max(0, at(14) - hat.height)))
save(canvas, 'hat_wizard')

# Round glasses around the eyes (left eye x12-17, right x25-30, rows 24-29).
g = Image.new('RGBA', (AW, AH)); d = ImageDraw.Draw(g)
frame = (58, 40, 30, 255)
d.ellipse((10, at(22), 19, at(31)), outline=frame); d.ellipse((23, at(22), 32, at(31)), outline=frame)
d.line((19, at(25), 23, at(25)), fill=frame); d.line((5, at(24), 10, at(25)), fill=frame); d.line((32, at(25), 37, at(24)), fill=frame)
gl = np.array(g)
for (x0, x1) in ((11, 19), (24, 32)):
    gl[at(23), x0+1:x0+4] = (255, 255, 255, 170)
save(Image.fromarray(gl, 'RGBA'), 'face_glasses')

# Monocle on the right eye with a gold chain.
m = Image.new('RGBA', (AW, AH)); d = ImageDraw.Draw(m)
gold = (200, 150, 50, 255)
d.ellipse((23, at(22), 32, at(31)), outline=gold); d.line((31, at(31), 33, at(40)), fill=gold); d.line((33, at(40), 31, at(46)), fill=gold)
mm = np.array(m); mm[at(23), 25:28] = (255, 255, 255, 170)
save(Image.fromarray(mm, 'RGBA'), 'face_monocle')

# Scarf wrapped around the collar with a hanging tail.
scarf = shade_fill((AW, AH), [('rounded_rectangle', ((9, at(33), 33, at(40)), 3)), ('rectangle', (25, at(38), 30, at(52)))], (82, 140, 70))
sa = np.array(scarf)
for y in range(at(34), at(52), 3): sa[y, 9:34][sa[y, 9:34, 3] > 0] = (60, 110, 52, 255)
save(outline(Image.fromarray(sa, 'RGBA')), 'neck_scarf')

# Amulet: gold chain V with an amber gem.
am = Image.new('RGBA', (AW, AH)); d = ImageDraw.Draw(am)
d.line((14, at(36), 21, at(44)), fill=(220, 175, 60, 255)); d.line((29, at(36), 22, at(44)), fill=(220, 175, 60, 255))
gem = shade_fill((AW, AH), [('ellipse', (18, at(43), 25, at(50)))], (235, 140, 40))
save(outline(stack(am, gem)), 'neck_amulet')

# ---------------- Pets (own small canvases) ----------------
cat = outline(clean_edges(cutout(Image.open(sys.argv[2]), (570, 790, 655, 842), 3.0)))
save(cat, 'pet_cat')
slime = shade_fill((22, 18), [('chord', (1, 2, 20, 30), 180, 360), ], (108, 196, 106))
sl = np.array(slime); sl[8:10, 6:8] = (30, 30, 30, 255); sl[8:10, 13:15] = (30, 30, 30, 255); sl[5:7, 4:6] = (220, 255, 220, 255)
save(outline(Image.fromarray(sl, 'RGBA')), 'pet_slime')
owl = stack(shade_fill((20, 22), [('ellipse', (2, 2, 17, 21))], (150, 112, 76)),
            shade_fill((20, 22), [('ellipse', (4, 5, 9, 10)), ('ellipse', (10, 5, 15, 10))], (240, 230, 205)))
ow = np.array(owl); ow[7:9, 6:8] = (30, 20, 10, 255); ow[7:9, 12:14] = (30, 20, 10, 255); ow[10:12, 9:11] = (232, 168, 58, 255)
ow[1:3, 3:5] = (120, 88, 60, 255); ow[1:3, 15:17] = (120, 88, 60, 255)
save(outline(Image.fromarray(ow, 'RGBA')), 'pet_owl')

# ---------------- Room decorations (192x144, placed in the attic's free spots) ----------------
def room(*shapes_and_colors):
    return stack(*[shade_fill((RW, RH), s, c) for s, c in shapes_and_colors])

# Trophy on top of the bookshelf.
save(outline(room(([('rectangle', (158, 21, 165, 23)), ('rectangle', (160, 18, 163, 21)), ('pieslice', (155, 7, 168, 21), 0, 180), ('rectangle', (154, 10, 156, 14)), ('rectangle', (167, 10, 169, 14))], (232, 181, 58)),
                  ([('rectangle', (156, 23, 167, 26))], (110, 70, 45)))), 'shelf_trophies')
# Globe on top of the bookshelf.
gl = room(([('ellipse', (155, 9, 168, 22))], (70, 130, 190)), ([('rectangle', (160, 22, 163, 24)), ('rectangle', (156, 24, 167, 26))], (150, 110, 60)))
ga = np.array(gl); ga[12:15, 158:162] = (100, 160, 90, 255); ga[16:19, 162:165] = (100, 160, 90, 255)
save(outline(Image.fromarray(ga, 'RGBA')), 'shelf_globe')
# Painting on the middle wall panel.
pa = room(([('rectangle', (4, 54, 22, 68))], (150, 100, 50)), ([('rectangle', (6, 56, 20, 66))], (120, 170, 210)))
pp = np.array(pa); pp[62:66, 7:20] = (90, 140, 80, 255); pp[58:60, 14:17] = (250, 220, 120, 255)
save(outline(Image.fromarray(pp, 'RGBA')), 'wall_painting')
# Map on the middle wall panel.
mp = room(([('rectangle', (3, 54, 23, 68))], (225, 205, 160)))
mq = np.array(mp)
for (x, y) in ((6, 57), (7, 58), (8, 58), (9, 59), (13, 61), (14, 62), (18, 58), (19, 59)): mq[y:y+2, x:x+2] = (120, 150, 90, 255)
mq[65, 6:21:2] = (170, 60, 50, 255)
save(outline(Image.fromarray(mq, 'RGBA')), 'wall_map')
# Candle trio on the window sill.
cand = room(([('rectangle', (64, 74, 66, 81)), ('rectangle', (68, 72, 70, 81)), ('rectangle', (72, 75, 74, 81))], (240, 228, 205)))
cn = np.array(cand)
for x, y in ((65, 72), (69, 70), (73, 73)): cn[y:y+2, x] = (255, 190, 60, 255)
save(outline(Image.fromarray(cn, 'RGBA')), 'light_candles')
# Fairy lights along the left ceiling beam.
fl = Image.new('RGBA', (RW, RH)); d = ImageDraw.Draw(fl)
pts = [(0, 52), (20, 46), (40, 36), (60, 26), (80, 18), (100, 14)]
d.line(pts, fill=(60, 50, 40, 255))
cols = [(255, 210, 90, 255), (255, 140, 120, 255), (150, 220, 255, 255)]
for i in range(0, 100, 6):
    x = i; y = int(np.interp(x, [p[0] for p in pts], [p[1] for p in pts])) + 2
    d.rectangle((x, y, x+1, y+1), fill=cols[(i//6) % 3])
save(fl, 'light_fairy')
# Cactus on the right end of the sill.
save(outline(room(([('rectangle', (76, 76, 81, 81))], (176, 100, 58)), ([('rectangle', (77, 68, 80, 76)), ('rectangle', (75, 71, 76, 74))], (78, 138, 74)))), 'plant_cactus')
# Big floor plant beside the bookshelf.
leaves = [('ellipse', (2, 104, 12, 114)), ('ellipse', (10, 100, 20, 112)), ('ellipse', (0, 112, 10, 120)), ('ellipse', (13, 110, 23, 120)), ('ellipse', (7, 96, 15, 106))]
pl = room((leaves, (80, 140, 70)), ([('polygon', [(4, 120), (20, 120), (18, 136), (6, 136)])], (176, 100, 58)))
pa2 = np.array(pl)
for y, x0, x1 in ((106, 5, 11), (108, 13, 19), (115, 3, 9), (114, 15, 21), (101, 9, 13)): pa2[y, x0:x1][pa2[y, x0:x1, 3] > 0] = (52, 100, 50, 255)
save(outline(Image.fromarray(pa2, 'RGBA')), 'plant_monstera')
# Bean bag on the floor left of the rug.
bb = room(([('ellipse', (60, 112, 86, 132))], (70, 110, 170)), ([('ellipse', (65, 114, 81, 123))], (55, 90, 145)))
bq = np.array(bb); bq[116:118, 67:71] = (130, 165, 215, 255)
save(outline(Image.fromarray(bq, 'RGBA')), 'seat_beanbag')
# Floor cushion on the floor right of the rug.
cu = room(([('rounded_rectangle', ((150, 124, 172, 135), 4))], (170, 70, 70)))
cq = np.array(cu); cq[126, 153:169] = (205, 110, 100, 255); cq[129:131, 160:162] = (120, 40, 45, 255)
save(outline(Image.fromarray(cq, 'RGBA')), 'seat_cushion')
# Royal rug over the round rug.
save(room(([('ellipse', (66, 114, 150, 142))], (120, 30, 36)), ([('ellipse', (74, 118, 142, 138))], (170, 50, 50)), ([('ellipse', (92, 123, 124, 133))], (220, 175, 70))), 'rug_royal')
# Green rug over the round rug.
save(room(([('ellipse', (66, 114, 150, 142))], (60, 90, 60)), ([('ellipse', (74, 118, 142, 138))], (90, 130, 80)), ([('ellipse', (92, 123, 124, 133))], (200, 190, 140))), 'rug_green')
print('ok')
