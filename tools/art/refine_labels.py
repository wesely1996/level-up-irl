"""Cleans up the material maps made by label.py, using what we know about the sprite's layout.

Usage: python3 refine_labels.py <assets/avatar dir>. Rewrites <style>_mat.png in place (idempotent).
"""
import sys
import numpy as np
from PIL import Image

NONE, OUTLINE, SKIN, HAIR, JACKET, SHIRT, PANTS, BOOTS, OTHER = range(9)


def refine(rgb, lab, style):
    H, W = lab.shape
    yy, xx = np.mgrid[0:H, 0:W]
    lum = rgb[..., 0] * .299 + rgb[..., 1] * .587 + rgb[..., 2] * .114
    solid = lab != NONE
    bald = style == 'bald'

    def put(where, material):
        lab[where & solid] = material

    def box(x0, x1, y0, y1):
        return (xx >= x0) & (xx <= x1) & (yy >= y0) & (yy <= y1)

    # Hair: highlights and inner shadows belong to the hair.
    if not bald:
        top = {'short': 15, 'long': 16, 'spiky': 14}[style]
        put((yy < top) & np.isin(lab, (SKIN, SHIRT, OTHER)), HAIR)
    if style == 'long':
        put((box(7, 10, 31, 33) | box(32, 35, 31, 33)) & np.isin(lab, (SKIN, SHIRT)), HAIR)

    # Face: shading around the eyes, the mouth and the nose follow the skin; eyebrows follow the hair.
    put(box(11, 31, 23, 31) & (lab == HAIR), SKIN)
    put(box(17, 25, 30, 34) & (lab == OTHER), SKIN)
    put(box(10, 13, 32, 35) & (lab == OTHER), SKIN)
    put(box(29, 34, 23, 35) & (lab == OTHER) & ((yy >= 31) | (xx >= 33)), SKIN)
    if style == 'spiky':
        put(box(11, 31, 20, 22) & (lab == OTHER), HAIR)
    if style == 'long':
        put(box(12, 18, 21, 23) & np.isin(lab, (SHIRT, OTHER)), SKIN)
        put(box(25, 30, 20, 23) & (lab == SHIRT), SKIN)
        put(box(17, 20, 16, 20) & (lab == SHIRT), SKIN)
    # Light pixels where hair meets the face are skin, not hair.
    if not bald:
        for _ in range(3):
            near = np.zeros((H, W), bool)
            sk = lab == SKIN
            near[1:] |= sk[:-1]; near[:-1] |= sk[1:]; near[:, 1:] |= sk[:, :-1]; near[:, :-1] |= sk[:, 1:]
            put((lab == HAIR) & near & (yy >= 15) & (yy <= 34) & (lum > 118), SKIN)

    # Neck, shirt, drawstrings and hood.
    put(box(17, 24, 37, 41) & (lab == JACKET), SKIN)
    put(box(18, 24, 42, 57) & np.isin(lab, (JACKET, SKIN)), SHIRT)
    put((box(14, 16, 43, 49) | box(26, 28, 43, 49)) & (lab == SKIN), SHIRT)
    put((box(8, 17, 35, 43) | box(25, 34, 35, 43)) & (lab == SHIRT), JACKET)
    # Hands.
    put((box(0, 9, 57, 63) | box(33, 42, 57, 63)) & (lab == JACKET), SKIN)
    # Boots.
    put(box(9, 14, 66, 69) & (lab == BOOTS), PANTS)
    put(box(8, 34, 70, 78) & np.isin(lab, (SHIRT, SKIN)), BOOTS)

    # Dark creases inside a garment (or the hair) are shadows of that material, not outline.
    for _ in range(3):
        old = lab.copy()
        for y in range(1, H - 1):
            for x in range(1, W - 1):
                if old[y, x] != OUTLINE or (34 > y >= 20): continue
                nb = old[y - 1:y + 2, x - 1:x + 2].ravel()
                if (nb == NONE).any(): continue
                pool = [m for m in nb if m in ((HAIR,) if y < 20 else (JACKET, PANTS, BOOTS, HAIR))]
                if pool: lab[y, x] = max(set(pool), key=lambda m: (pool.count(m), m == JACKET))
    return lab


if __name__ == '__main__':
    d = sys.argv[1]
    for s in ('short', 'long', 'spiky', 'bald'):
        rgb = np.array(Image.open(f'{d}/{s}.png').convert('RGBA')).astype(float)
        mat = np.array(Image.open(f'{d}/{s}_mat.png').convert('RGBA'))
        lab = refine(rgb, mat[..., 0].astype(int), s)
        mat[..., 0] = lab
        Image.fromarray(mat, 'RGBA').save(f'{d}/{s}_mat.png', optimize=True)
