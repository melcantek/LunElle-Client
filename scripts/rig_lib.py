import json,math,random,os,numpy as np
from PIL import Image,ImageDraw
random.seed(5);rng=np.random.default_rng(5)
RES="common/src/main/resources/assets/lunelle"
for d in ("cosmetics","animations","textures/cosmetic"): os.makedirs(f"{RES}/{d}",exist_ok=True)
L=240  # loop length in ticks (12 s); every channel uses whole cycles, so the loop is seamless
def grad(w,h,stops,noise=1.2,alpha=255):
    y,x=np.mgrid[0:h,0:w];t=x/w*.5+y/h*.5
    a=np.stack([np.interp(t,np.linspace(0,1,len(stops)),[s[i] for s in stops]) for i in range(3)],-1)+rng.normal(0,noise,(h,w,1))
    return Image.fromarray(np.dstack([a.clip(0,255),np.full((h,w),alpha)]).astype(np.uint8),"RGBA")
def gemtex(c0,c1,hi):
    im=grad(64,64,[c0,c1]);ov=Image.new("RGBA",(64,64),(0,0,0,0));d=ImageDraw.Draw(ov)
    d.polygon([(0,0),(63,0),(32,32)],fill=(*hi,130));d.polygon([(0,63),(63,63),(32,32)],fill=(8,8,50,110))
    d.rectangle([17,17,46,46],outline=(*hi,255),width=2);d.polygon([(20,20),(34,20),(20,34)],fill=(255,255,255,235));im.alpha_composite(ov);return im
def strip(base,dark,light):
    im=grad(256,32,base);d=ImageDraw.Draw(im)
    d.line([(0,1),(255,1)],fill=light,width=2);d.line([(0,30),(255,30)],fill=dark,width=2)
    for y in (6,25): d.line([(0,y),(255,y)],fill=dark)
    for x in range(8,256,32):
        d.polygon([(x,9),(x+3,13),(x+9,16),(x+3,19),(x,23),(x-3,19),(x-9,16),(x-3,13)],outline=dark,fill=light)
        d.arc([x+9,9,x+25,23],20,200,fill=dark,width=2);d.ellipse([x+15,14,x+18,17],fill=dark)
    return im
def glowdisc(rgb):
    y,x=np.mgrid[0:64,0:64];r=np.hypot(x-31.5,y-31.5)/32
    a=(np.clip(1-r,0,1)**1.6*200).astype(np.uint8)
    return Image.fromarray(np.dstack([np.full((64,64),c,np.uint8) for c in rgb]+[a]),"RGBA")
SIL=[(250,252,255),(160,176,204),(255,255,255),(140,156,190),(226,236,252)]
GOLD=[(255,242,200),(190,150,90),(255,250,222),(174,132,76),(238,210,148)]
class M:
    def __init__(s,name,tiles):
        s.name=name;s.parts=[];s.ribbons=[];s.T={};s.atlas=Image.new("RGBA",(256,256),(0,0,0,0));s.anim={};s.particles={}
        for n,(im,pos) in tiles.items(): s.atlas.paste(im,pos);s.T[n]=(*pos,im.width,im.height)
    def part(s,name,pivot=(0,0,0),parent=None,anim=()):
        s.parts.append({"name":name,"parent":parent,"pivot":list(pivot),"cubes":[]});s.anim[name]=list(anim);return name
    def cube(s,part,f,t,mat,glow=False,rot=None,uv=None,faces="nsewud"):
        x,y,w,h=s.T[mat]
        c={"from":[round(v,3) for v in f],"to":[round(v,3) for v in t],"uv":uv or [x+1,y+1,x+w-1,y+h-1],"faces":faces}
        if glow: c["glow"]=True
        if rot: c["rot"]={"axis":rot[0],"angle":round(rot[1],3),"origin":[round(v,3) for v in rot[2]]}
        next(p for p in s.parts if p["name"]==part)["cubes"].append(c)
    def gem(s,part,c,r,mat,glow=False,depth=.6):
        x,y,z=c
        s.cube(part,(x-r,y-r,z-r*depth),(x+r,y+r,z+r*depth),mat,glow,("z",45,c))
        k=r*.62;s.cube(part,(x-k,y-k,z-r*depth*1.45),(x+k,y+k,z+r*depth*1.45),mat,glow,("z",45,c))
    def ring(s,part,c,R,width,depth,mat,n=40):
        x,y,z=c;tx,ty,tw,th=s.T[mat];half=math.pi*R/n*1.06
        for i in range(n):
            a=i*360/n;u=tx+(i%8)*tw/8
            s.cube(part,(x+R-width/2,y-half,z-depth/2-(i%2)*.006),(x+R+width/2,y+half,z+depth/2+(i%2)*.006),mat,False,("z",a,c),[round(u,2),ty,round(u+tw/8,2),ty+th])
    def star(s,part,c,r,mat="glow"):
        x,y,z=c
        for hw,hh in ((r,r*.13),(r*.13,r*1.35)): s.cube(part,(x-hw,y-hh,z-r*.12),(x+hw,y+hh,z+r*.12),mat,True)
    def save(s):
        s.atlas.save(f"{RES}/textures/cosmetic/{s.name}.png")
        json.dump({"texture_size":256,"parts":s.parts,"ribbons":s.ribbons,"particles":s.particles},open(f"{RES}/cosmetics/{s.name}.json","w"),separators=(",",":"))
        json.dump({"loop_ticks":L,"parts":{k:v for k,v in s.anim.items() if v},"ribbons":{r["name"]:r.pop("anim") for r in s.ribbons}},open(f"{RES}/animations/{s.name}.json","w"),indent=1)
        json.dump({"texture_size":256,"parts":s.parts,"ribbons":s.ribbons,"particles":s.particles},open(f"{RES}/cosmetics/{s.name}.json","w"),separators=(",",":"))
def sine(ch,axis,amp,cycles,phase=0): return {"channel":ch,"axis":axis,"type":"sine","amp":amp,"cycles":cycles,"phase":round(phase,3)}
def spin(axis,turns): return {"channel":"rot","axis":axis,"type":"spin","cycles":turns,"amp":360,"phase":0}
