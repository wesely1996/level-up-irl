from PIL import Image
import numpy as np

OUTLINE = np.array([40, 24, 16])

def magenta_score(rgb):
    r,g,b=rgb[...,0].astype(int),rgb[...,1].astype(int),rgb[...,2].astype(int)
    return np.minimum(r-g, b-g)  # high for magenta/pink, low for skin/brown/grey/blue

def pixelize(path, scale, crop=None, colors=40):
    a=np.array(Image.open(path).convert('RGB')).astype(int)
    if crop: a=a[crop[1]:crop[3],crop[0]:crop[2]]
    h,w,_=a.shape
    H=int(round(h/scale)); W=int(round(w/scale))
    out=np.zeros((H,W,4),dtype=np.uint8)
    for y in range(H):
        for x in range(W):
            y0=int(y*scale); y1=max(int((y+1)*scale),y0+1); x0=int(x*scale); x1=max(int((x+1)*scale),x0+1)
            blk=a[y0:y1,x0:x1].reshape(-1,3)
            ms=magenta_score(blk)
            bg=ms>60
            if bg.mean()>=0.5: continue
            px=blk[~bg]
            fringe=magenta_score(px)>25
            if fringe.mean()>0.5:
                out[y,x,:3]=OUTLINE
            else:
                out[y,x,:3]=np.median(px[~fringe],axis=0)
            out[y,x,3]=255
    # Quantize opaque pixels only (ignore background in the palette).
    op=out[...,3]>0
    pix=out[op][:,:3]
    strip=Image.fromarray(pix.reshape(1,-1,3).astype(np.uint8),'RGB')
    pal=strip.quantize(colors=colors,method=Image.Quantize.MAXCOVERAGE,kmeans=4)
    q=np.array(pal.convert('RGB')).reshape(-1,3)
    out[op,:3]=q
    return Image.fromarray(out,'RGBA')
