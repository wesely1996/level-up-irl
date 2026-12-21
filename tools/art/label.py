from PIL import Image
import numpy as np, colorsys
from collections import deque

# material ids
NONE, OUTLINE, SKIN, HAIR, JACKET, SHIRT, PANTS, BOOTS, OTHER = range(9)
NAMES = ['none','outline','skin','hair','jacket','shirt','pants','boots','other']

def hls(c):
    return colorsys.rgb_to_hls(*[v/255 for v in c])

def classify(c):
    h,l,s = hls(c)
    if l < 0.2: return OUTLINE
    if 0.52 <= h <= 0.78 and s > 0.15: return PANTS
    if l >= 0.62 and s >= 0.45 and (h < 0.12): return SKIN
    if s < 0.25 and l >= 0.5: return SHIRT
    return 'brown'

def label(path, bald=False, long_hair=False):
    a = np.array(Image.open(path))
    H, W = a.shape[:2]
    lab = np.zeros((H, W), int)
    brown = np.zeros((H, W), bool)
    for y in range(H):
        for x in range(W):
            if a[y, x, 3] == 0: continue
            c = classify(a[y, x, :3])
            if c == 'brown': brown[y, x] = True
            else: lab[y, x] = c
    import heapq
    # Small dark-brown blobs inside the face (eyes, brows, mouth) keep their colors.
    seen = np.zeros((H, W), bool)
    comps = []
    for y in range(H):
        for x in range(W):
            if not brown[y, x] or seen[y, x]: continue
            comp = []; q = deque([(y, x)]); seen[y, x] = True
            while q:
                cy, cx = q.popleft(); comp.append((cy, cx))
                for dy, dx in ((1,0),(-1,0),(0,1),(0,-1)):
                    ny, nx = cy+dy, cx+dx
                    if 0 <= ny < H and 0 <= nx < W and brown[ny, nx] and not seen[ny, nx]:
                        seen[ny, nx] = True; q.append((ny, nx))
            comps.append(comp)
    for comp in comps:
        ys = [p[0] for p in comp]
        if min(ys) >= 14 and max(ys) <= 34 and len(comp) <= 40:
            for p in comp: lab[p] = OTHER; brown[p] = False
    # Competitive region growing over brown pixels: hair from the top, jacket from the torso, boots from the feet.
    cost = np.full((H, W), np.inf); owner = np.zeros((H, W), int)
    pq = []
    for y in range(H):
        for x in range(W):
            if not brown[y, x]: continue
            seed = None
            if y < 16: seed = HAIR
            elif 40 <= y <= 54 and 13 <= x <= 29: seed = JACKET
            elif y >= 70: seed = BOOTS
            if seed: cost[y, x] = 0; owner[y, x] = seed; heapq.heappush(pq, (0.0, y, x))
    col = a[..., :3].astype(float)
    while pq:
        c, y, x = heapq.heappop(pq)
        if c > cost[y, x]: continue
        for dy, dx in ((1,0),(-1,0),(0,1),(0,-1)):
            ny, nx = y+dy, x+dx
            if 0 <= ny < H and 0 <= nx < W and brown[ny, nx]:
                step = 1.0 + np.abs(col[ny, nx]-col[y, x]).sum()/12.0
                if c + step < cost[ny, nx]:
                    cost[ny, nx] = c + step; owner[ny, nx] = owner[y, x]; heapq.heappush(pq, (c+step, ny, nx))
    for y in range(H):
        for x in range(W):
            if brown[y, x]: lab[y, x] = owner[y, x] if owner[y, x] else JACKET
    # Brown shading above the collar that isn't hair (ears, neck) is skin.
    yy, xx = np.mgrid[0:H, 0:W]
    lab[(lab == JACKET) & (yy < 34)] = SKIN
    if long_hair:
        # Long hair hangs beside the shoulders, outside the arms.
        lab[(lab == JACKET) & (yy <= 42) & ((xx <= 10) | (xx >= 32))] = HAIR
    lab[(lab == OTHER) & ((xx <= 9) | (xx >= 34))] = SKIN  # ears
    # Light, warm shading that the growing step gave to hair/jacket/boots is skin (neck, hands).
    r = a[..., 0].astype(int)
    browns = (lab == HAIR) | (lab == JACKET) | (lab == BOOTS)
    lab[browns & (r >= 185)] = SKIN
    lab[(lab == JACKET) & (r >= 150) & ((yy >= 52) | ((yy <= 37) & (xx >= 15) & (xx <= 27)))] = SKIN
    if bald: lab[lab == HAIR] = SKIN
    return a, lab

PREVIEW = {NONE:(0,0,0,0), OUTLINE:(20,20,20,255), SKIN:(255,200,160,255), HAIR:(40,90,230,255), JACKET:(40,180,60,255),
           SHIRT:(230,230,230,255), PANTS:(160,40,160,255), BOOTS:(230,140,20,255), OTHER:(255,0,0,255)}

if __name__ == '__main__':
    outs = []
    for n in ['short','long','spiky','bald']:
        a, lab = label('px_'+n+'.png', bald=(n=='bald'), long_hair=(n=='long'))
        prev = np.zeros(a.shape, np.uint8)
        for k, v in PREVIEW.items(): prev[lab == k] = v
        prev[a[...,3]==0] = (0,0,0,0)
        im = Image.fromarray(prev, 'RGBA').resize((a.shape[1]*6, a.shape[0]*6), Image.NEAREST)
        outs.append(im)
    W = sum(o.width for o in outs)+40; c = Image.new('RGBA', (W, outs[0].height), (60,40,30,255)); x = 0
    for o in outs: c.paste(o, (x,0), o); x += o.width+10
    c.save('labels.png')
