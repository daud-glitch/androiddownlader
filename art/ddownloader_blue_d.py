"""Original blue D logo, matching the supplied open D and speed-line design.
Generate transparent application and splash assets; no external font or image needed."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import sys
OUT=Path(sys.argv[1] if len(sys.argv)>1 else ".")
OUT.mkdir(parents=True,exist_ok=True)
N=1024
def pt(x,y):return round(x*N/100),round(y*N/100)
def mask():return Image.new("L",(N,N))
def path(start,commands):
    points=[start]; cur=start
    for c in commands:
        if len(c)==2:points.append(c);cur=c
        else:
            x1,y1,x2,y2,x3,y3=c
            x0,y0=cur
            for j in range(1,41):
                t=j/40;u=1-t
                points.append((u**3*x0+3*u*u*t*x1+3*u*t*t*x2+t**3*x3,u**3*y0+3*u*u*t*y1+3*u*t*t*y2+t**3*y3))
            cur=(x3,y3)
    m=mask();ImageDraw.Draw(m).polygon([pt(x,y) for x,y in points],fill=255)
    return m
def color_layer(m,color): 
    im=Image.new("RGBA",(N,N),color);im.putalpha(m);return im
def gradient(m,stops):
    im=Image.new("RGBA",(N,N));d=ImageDraw.Draw(im)
    for y in range(N):
        t=y/(N-1)
        for (a,ca),(b,cb) in zip(stops,stops[1:]):
            if a<=t<=b:
                q=(t-a)/(b-a);c=tuple(round(x+(z-x)*q) for x,z in zip(ca,cb));break
        else:c=stops[-1][1]
        d.line((0,y,N,y),fill=c+(255,))
    im.putalpha(m);return im
def shift(m,x,y):
    out=mask();out.paste(m,pt(x,y));return out
def outline(m,pix):return m.filter(ImageFilter.MaxFilter(pix*2+1))
def compose(dst,src):dst.alpha_composite(src)
# Open D, tapered left edges, curved right edge.
d=path((29,15),[(55,15),(78,15,92,31,92,51),(92,74,77,88,55,88),(23,88),(18,88,16,83,21,79),(27,72),(54,72),(67,72,75,64,75,51),(75,39,67,31,54,31),(34,31),(29,31,27,28,24,24),(21,20),(19,16,22,15,29,15)])
lines=mask();dr=ImageDraw.Draw(lines)
for x1,x2,y,h in [(17,43,38,5),(7,13,49,5),(18,44,49,5),(13,29,60,5),(12,17,71,5),(22,43,71,5)]:
    dr.rounded_rectangle((*pt(x1,y),*pt(x2,y+h)),radius=round(h*N/200),fill=255)
blue=ImageChops.lighter(d,lines)
arrow=path((44,35),[(57,35),(60,35,61,37,61,40),(61,54),(68,54),(71,54,72,57,70,59),(54,77),(52,79,50,79,48,77),(32,59),(30,57,31,54,35,54),(40,54),(40,40),(40,37,41,35,44,35)])
out=Image.new("RGBA",(N,N))
compose(out,color_layer(shift(outline(blue,8),1.0,2.5),(9,31,70,255)))
compose(out,color_layer(outline(blue,6),(17,53,112,255)))
compose(out,gradient(blue,[(0,(80,177,255)),(.27,(54,142,250)),(.6,(25,99,225)),(1,(14,70,157))]))
# Contrast-preserving arrow outline and shallow extrusion.
compose(out,color_layer(shift(outline(arrow,12),.6,1.6),(9,17,29,255)))
compose(out,color_layer(outline(arrow,9),(19,28,42,255)))
compose(out,gradient(arrow,[(0,(255,255,255)),(.5,(250,252,255)),(1,(211,224,237))]))
# Single consistent artwork scaled with Lanczos; transparent edges for native icons.
out=out.resize((512,512),Image.Resampling.LANCZOS)
out.save(OUT/"dd_blue_d.png",optimize=True)
splash=Image.new("RGBA",(512,512),(0,0,0,0))
splash.alpha_composite(out.resize((330,330),Image.Resampling.LANCZOS),(91,91))
splash.save(OUT/"dd_blue_splash.png",optimize=True)
for size in [16,20,24,32,40,48,64,128,256]:
    out.resize((size,size),Image.Resampling.LANCZOS).save(OUT/f"mdm-{size}.png",optimize=True)
out.save(OUT/"mdm.ico",sizes=[(n,n) for n in [16,24,32,48,64,128,256]])
