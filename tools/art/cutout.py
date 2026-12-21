from PIL import Image
import numpy as np
from collections import deque

def cutout(img, box, scale, tol=38, colors=24):
    a = np.array(img.crop(box).convert('RGB')).astype(int)
    H, W, _ = a.shape
    # Flood-fill the background from the borders (similar colors to the corners).
    bg = np.zeros((H, W), bool)
    seeds = [(0, x) for x in range(W)] + [(H-1, x) for x in range(W)] + [(y, 0) for y in range(H)] + [(y, W-1) for y in range(H)]
    ref = np.median(np.array([a[y, x] for y, x in seeds]), axis=0)
    q = deque()
    for y, x in seeds:
        if np.abs(a[y, x] - ref).sum() < tol and not bg[y, x]:
            bg[y, x] = True; q.append((y, x))
    while q:
        y, x = q.popleft()
        for dy, dx in ((1,0),(-1,0),(0,1),(0,-1)):
            ny, nx = y+dy, x+dx
            if 0 <= ny < H and 0 <= nx < W and not bg[ny, nx] and np.abs(a[ny, nx] - ref).sum() < tol:
                bg[ny, nx] = True; q.append((ny, nx))
    h2, w2 = int(round(H/scale)), int(round(W/scale))
    out = np.zeros((h2, w2, 4), np.uint8)
    for y in range(h2):
        for x in range(w2):
            y0, y1 = int(y*scale), max(int((y+1)*scale), int(y*scale)+1)
            x0, x1 = int(x*scale), max(int((x+1)*scale), int(x*scale)+1)
            m = ~bg[y0:y1, x0:x1]
            if m.mean() < 0.5: continue
            out[y, x, :3] = np.median(a[y0:y1, x0:x1][m], axis=0); out[y, x, 3] = 255
    op = out[..., 3] > 0
    strip = Image.fromarray(out[op][:, :3].reshape(1, -1, 3), 'RGB').quantize(colors=colors, method=Image.Quantize.MAXCOVERAGE, kmeans=3)
    out[op, :3] = np.array(strip.convert('RGB')).reshape(-1, 3)
    # Trim
    ys, xs = np.where(op)
    return Image.fromarray(out[ys.min():ys.max()+1, xs.min():xs.max()+1], 'RGBA')

if __name__ == '__main__':
    shop = Image.open('/tmp/claude-0/-home-user-level-up-irl/764fd302-c96d-548c-ba22-802f6bac2810/images/8.webp')
    hat = cutout(shop, (98, 778, 180, 842), 2.2); hat.save('cut_wizard_hat.png'); print('hat', hat.size)
    cat = cutout(shop, (570, 790, 655, 842), 3.0); cat.save('cut_cat.png'); print('cat', cat.size)
    prev = Image.new('RGBA', (300, 120), (60, 40, 30, 255))
    prev.paste(hat.resize((hat.width*3, hat.height*3), Image.NEAREST), (5, 5), hat.resize((hat.width*3, hat.height*3), Image.NEAREST))
    prev.paste(cat.resize((cat.width*3, cat.height*3), Image.NEAREST), (150, 40), cat.resize((cat.width*3, cat.height*3), Image.NEAREST))
    prev.resize((600, 240), Image.NEAREST).save('cut_preview.png')
