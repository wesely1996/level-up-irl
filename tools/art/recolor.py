import sys; sys.path.insert(0,'.')
from label import *
import numpy as np
from PIL import Image

def lum(c): return 0.299*c[...,0]+0.587*c[...,1]+0.114*c[...,2]

def refs(styles):
    acc={}
    for n,(a,lab) in styles.items():
        for m in (SKIN,HAIR,JACKET,SHIRT,PANTS,BOOTS):
            px=a[lab==m][:,:3].astype(float)
            if len(px): acc.setdefault(m,[]).append(px)
    return {m:np.concatenate(v).mean(0) for m,v in acc.items()}

def recolor(a, lab, ref, targets):
    out=a.copy().astype(float)
    for m,t in targets.items():
        sel=lab==m
        if not sel.any(): continue
        ratio=np.clip(lum(out[sel][:,:3])/max(lum(ref[m]),1),0,1.6)
        out[sel,:3]=np.clip(np.array(t)[None,:]*ratio[:,None],0,255)
    return out.astype(np.uint8)

if __name__=='__main__':
    styles={n:label('px_'+n+'.png',bald=(n=='bald'),long_hair=(n=='long')) for n in ['short','long','spiky','bald']}
    ref=refs(styles); print({NAMES[k]:tuple(int(x) for x in v) for k,v in ref.items()})
    variants=[('short',{}),('long',{HAIR:(225,180,90),JACKET:(70,105,160)}),('spiky',{HAIR:(40,32,30),SKIN:(140,90,60),JACKET:(90,120,60),PANTS:(50,50,55)}),
              ('long',{HAIR:(190,70,40),JACKET:(130,50,60),PANTS:(110,110,115)}),('bald',{SKIN:(110,70,45),JACKET:(60,120,110)}),('short',{HAIR:(70,110,190),JACKET:(110,80,150)})]
    outs=[]
    for n,t in variants:
        a,lab=styles[n]; im=Image.fromarray(recolor(a,lab,ref,t),'RGBA')
        outs.append(im.resize((im.width*6,im.height*6),Image.NEAREST))
    W=sum(o.width for o in outs)+60; c=Image.new('RGBA',(W,outs[0].height),(60,40,30,255)); x=0
    for o in outs: c.paste(o,(x,0),o); x+=o.width+10
    c.save('recolor.png')
