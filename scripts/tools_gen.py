import json,math,random,os,shutil,numpy as np
from PIL import Image,ImageDraw
random.seed(3);rng=np.random.default_rng(3)
M="common/src/main/resources/assets/lunelle"
CATS=["swords","pickaxes","axes","shovels","hoes","spears"]
THEMES={ # body, edge, accent, gem, energy, grip
 "celestia":[(214,224,240),(250,253,255),(150,170,208),(70,160,255),(150,224,255),(82,104,160)],
 "nocturne":[(34,28,48),(196,200,220),(96,66,150),(160,76,255),(206,140,255),(22,16,34)],
 "aurelia":[(248,242,232),(236,202,134),(198,158,88),(255,226,160),(255,238,180),(150,112,70)],
 "frost":[(150,210,250),(236,252,255),(190,204,226),(120,226,255),(206,248,255),(66,110,170)],
 "astral":[(178,188,204),(230,236,246),(62,72,96),(30,230,238),(90,255,248),(40,46,66)]}
def tile(c,kind,theme):
    S=128;y,x=np.mgrid[0:S,0:S]
    a=np.array(c,float)*(1.0+.20*np.sin((x+y)/S*math.pi*2.2)+.10*(.5-y/S))[...,None]+rng.normal(0,1.6,(S,S,1))
    im=Image.fromarray(a.clip(0,255).astype(np.uint8),"RGB").convert("RGBA")
    ov=Image.new("RGBA",(S,S),(0,0,0,0));d=ImageDraw.Draw(ov)
    hi=tuple(min(255,int(v*1.35+40)) for v in c);lo=tuple(int(v*.45) for v in c)
    if kind=="body":
        if theme=="frost":
            for i in range(14):
                p=[(random.randint(0,S),random.randint(0,S)) for _ in range(3)];d.polygon(p,fill=(255,255,255,random.randint(20,70)),outline=(236,252,255,150))
        elif theme=="astral":
            for k in range(8,S,30): d.line([(0,k),(40,k),(56,k+14),(S,k+14)],fill=(*lo,200),width=3);d.ellipse([52,k+10,60,k+18],fill=(70,240,245,255))
        else:
            for k in range(16,S,40):
                for j in range(16,S,48):
                    if theme=="aurelia": d.arc([j-14,k-14,j+14,k+14],30,330,fill=(188,146,76,230),width=3);d.ellipse([j-3,k-3,j+3,k+3],fill=(188,146,76,230))
                    elif theme=="nocturne": d.arc([j-18,k-12,j+6,k+12],270,90,fill=(150,150,184,210),width=3);d.line([(j+6,k),(j+18,k-12)],fill=(150,150,184,210),width=2);d.point((j+12,k+9),fill=(200,150,255,255))
                    else: d.polygon([(j,k-15),(j+3,k-3),(j+12,k),(j+3,k+3),(j,k+15),(j-3,k+3),(j-12,k),(j-3,k-3)],outline=(96,140,210,230))
    elif kind=="gem":
        P=[(0,0),(127,0),(127,127),(0,127)];Q=[(34,34),(93,34),(93,93),(34,93)]
        for i,col in enumerate([(255,255,255,120),(0,0,30,70),(0,0,30,120),(255,255,255,55)]):
            j=(i+1)%4;d.polygon([P[i],P[j],Q[j],Q[i]],fill=col);d.line([P[i],Q[i]],fill=(*hi,240),width=4)
        d.polygon(Q,outline=(*hi,255));d.polygon([(40,40),(70,40),(40,70)],fill=(255,255,255,220))
    elif kind=="grip":
        for k in range(-128,256,24): d.line([(0,k),(127,k+48)],fill=(*hi,150),width=5);d.line([(0,k+7),(127,k+55)],fill=(*lo,220),width=3)
    elif kind=="glow":
        d.rectangle([0,0,127,127],fill=(*c,255));d.ellipse([24,24,103,103],fill=(255,255,255,110))
    else:
        for i in range(4): d.line([(i,127-i),(i,i),(127-i,i)],fill=(255,255,255,170-i*30))
        d.line([(0,127),(127,0)],fill=(255,255,255,60),width=10)
    im.alpha_composite(ov);return im.resize((64,64),Image.LANCZOS)
MATS=["body","edge","accent","gem","glow","grip"]
def atlas(theme):
    at=Image.new("RGBA",(256,256),(0,0,0,0))
    for i,(n,c) in enumerate(zip(MATS,THEMES[theme])): at.paste(tile(c,n,theme),((i%4)*64,(i//4)*64))
    return at
# ---------- geometry ----------
class Tool:
    def __init__(s): s.boxes=[]
    def box(s,x0,y0,x1,y1,d,mat,glow=False,z=0.0,rot45=False):
        s.boxes.append((x0,y0,x1,y1,z-d/2,z+d/2,mat,glow,rot45))
    def poly(s,pts,depth=.9,mat="body",edge="edge",C=.5,glow=False,z=0.0):
        """extrude an outline: thick core, thinner bevelled rim; merged into rectangles"""
        P=np.array(pts,float);lo=P.min(0);hi=P.max(0)
        nx,ny=int(math.ceil((hi[0]-lo[0])/C)),int(math.ceil((hi[1]-lo[1])/C))
        im=Image.new("1",(nx*8,ny*8),0);ImageDraw.Draw(im).polygon([((x-lo[0])/C*8,(y-lo[1])/C*8) for x,y in P],fill=1)
        g=np.array(im).reshape(ny,8,nx,8).mean((1,3))>.42
        pad=np.pad(g,1);inner=g&pad[:-2,1:-1]&pad[2:,1:-1]&pad[1:-1,:-2]&pad[1:-1,2:]
        for mask,dp,mt in ((inner,depth,mat),(g&~inner,depth*.6 if edge else depth,edge or mat)):
            m=mask.copy()
            for j in range(ny):
                i=0
                while i<nx:
                    if not m[j,i]: i+=1;continue
                    k=i
                    while k<nx and m[j,k]: k+=1
                    h=j+1
                    while h<ny and m[h,i:k].all() and (i==0 or not m[h,i-1]) and (k==nx or not m[h,k]): h+=1
                    m[j:h,i:k]=False
                    s.box(lo[0]+i*C,lo[1]+j*C,lo[0]+k*C,lo[1]+h*C,dp,mt,glow,z);i=k
    def line(s,pts,w,depth,mat,glow=False,z=0.0,step=.45):
        for (x0,y0),(x1,y1) in zip(pts,pts[1:]):
            n=max(1,int(math.hypot(x1-x0,y1-y0)/step))
            for k in range(n+1):
                x=x0+(x1-x0)*k/n;y=y0+(y1-y0)*k/n;s.box(x-w/2,y-w/2,x+w/2,y+w/2,depth,mat,glow,z)
    def gem(s,x,y,r,mat="gem",rim="edge",d=1.7,glow=True):
        s.box(x-r*1.35,y-r*1.35,x+r*1.35,y+r*1.35,d*.7,rim,False,0,True)
        s.box(x-r,y-r,x+r,y+r,d,mat,glow,0,True)
def mir(half): return half+[(-x,y) for x,y in reversed(half)]
def handle(t,y0,y1,w=.62,rings=True):
    t.box(-w,y0,w,y1,w*2-.06,"grip")
    if rings:
        for y in (y0,y0+2.2,y0+6.4,y1-.5): t.box(-w-.17,y,w+.17,y+.5,w*2+.28,"accent")
def pommel(t,style,y=-.6):
    if style==0: t.gem(0,y,.55,d=1.5)
    elif style==1: t.poly(mir([(0,y-2),(1.1,y-.2),(.6,y+.6)]),1.1,"accent")
    elif style==2: t.poly([(math.cos(a)*1.1,y+math.sin(a)*1.1) for a in np.linspace(0,6.28,14)],1.2,"edge","accent");t.gem(0,y,.35,d=1.5)
    elif style==3: t.poly(mir([(0,y-1.7),(.45,y-.5),(1.6,y),(.45,y+.4)]),.9,"gem","edge")
    else: t.box(-1,y-.8,1,y+.6,1.5,"accent");t.box(-.45,y-.55,.45,y+.35,1.7,"glow",True)
def bez(a,b,c,n=10): return [tuple((1-u)**2*np.array(a)+2*u*(1-u)*np.array(b)+u*u*np.array(c)) for u in np.linspace(0,1,n)]
def crescent(cx,cy,R,a0,a1,wmax,n=16):
    out=[];inn=[]
    for k in range(n+1):
        u=k/n;a=math.radians(a0+(a1-a0)*u);w=wmax*math.sin(math.pi*(.06+.88*u))
        out.append((cx+R*math.cos(a),cy+R*math.sin(a)));inn.append((cx+(R-w)*math.cos(a),cy+(R-w)*math.sin(a)))
    return out+inn[::-1]
# ================= SWORDS =================
def s_celestia(t,f):
    handle(t,0,7);pommel(t,3)
    t.poly(mir([(0,7),(1.6,8),(1.15,11),(1.15,18),(1.9,20.5),(0,26)]),.9)
    t.line([(0,10),(0,22)],.3,1.15,"accent")
    for y in (12.5,15,17.5): t.box(-.55,y,.55,y+.35,1.15,"accent")
    for s in (-1,1):
        t.poly([(0,7),(s*2,7.6),(s*4.6,10.6),(s*3.6,8),(s*5,8.4),(s*3,6.3),(0,6.2)],1.2,"accent")
    p=1+.18*math.sin(2*math.pi*f);t.gem(0,7.4,.85*p,d=1.9)
def s_nocturne(t,f):
    handle(t,0,7,.55);pommel(t,1)
    t.poly([(-1.1,7),(1.1,7),(1.5,13),(2.6,15),(1.4,15.6),(1.7,20),(.4,26),(-1.6,21),(-1.2,17),(-1.9,13)],.85)
    t.line([(-.1,9),(.2,15),(-.2,21)],.3,1.05,"edge")
    for s in (-1,1):
        t.poly([(0,6.2),(s*2.2,6),(s*4.8,4.4),(s*3.9,7),(s*4.4,9.6),(s*2,7.8),(0,8)],1.1,"accent")
    t.gem(0,7.1,.8,d=1.8)
    for k in range(4):
        a=2*math.pi*(f+k/4);t.box(math.cos(a)*3.4-.28,15+k*2-.5+math.sin(a)*.4,math.cos(a)*3.4+.28,15+k*2+.5+math.sin(a)*.4,.5,"gem",True,math.sin(a)*2.4)
def s_aurelia(t,f):
    handle(t,0,7);pommel(t,2)
    t.poly(mir([(0,7),(2.1,8),(1.7,9.5),(1.7,21),(0,25.5)]),.9,"body","accent")
    t.line([(0,9.5),(0,20)],.34,1.15,"accent")
    for y in (11,14,17): t.line(bez((0,y),(1,y+.3),(.9,y+1.6),6),.26,1.1,"accent");t.line(bez((0,y),(-1,y+.3),(-.9,y+1.6),6),.26,1.1,"accent")
    for s in (-1,1):
        for k,(x,y) in enumerate([(5.6,10.2),(6,8.2),(5.2,6.4)]):
            t.poly([(0,7.6-k*.5),(s*x*.55,y-.2),(s*x,y+.4),(s*x*.62,y-1.1),(0,6.2-k*.4)],1.25-k*.2,"accent")
    t.gem(0,7.2,.95,"body","accent",2.0,False)
def s_frost(t,f):
    handle(t,0,7,.55);pommel(t,0)
    t.poly([(-1,7),(1,7),(2.3,10),(1.2,11),(2.6,15),(1.3,15.5),(2,20),(0,26.5),(-2,20),(-1.3,15.5),(-2.6,15),(-1.2,11),(-2.3,10)],.8,"body","edge")
    t.line([(0,8),(0,23)],.35,1.0,"edge")
    for y in (11,16): 
        for s in (-1,1): t.line([(0,y),(s*1.5,y+2.2)],.26,.95,"edge")
    for s in (-1,1): t.poly([(0,6.4),(s*3,5.6),(s*3.8,8.8),(s*2.6,7.4),(s*2,9),(s*1.4,7.2),(0,7.6)],1.1,"edge","accent")
    t.gem(0,7,.75)
    for k in range(5):
        x=(-3.6,3.8,-3,3.2,0)[k];y=(12,16,21,23,28)[k]+.6*math.sin(2*math.pi*(f+k/5))
        t.box(x-.32,y-.32,x+.32,y+.32,.4,"glow",True,0,True)
def s_astral(t,f):
    handle(t,0,7,.6,False);[t.box(-.8,y,.8,y+.35,1.6,"accent") for y in (1,2.6,4.2,5.8)];pommel(t,4)
    t.poly([(-2.2,6),(2.8,6),(3.6,8),(1.6,9.6),(-1.6,9.6),(-2.2,8)],1.6,"body","accent")
    t.poly([(-1.1,9.6),(1.1,9.6),(1.1,22),(-1.1,25.5)],.6,"glow",None,glow=True)
    t.poly([(-2.1,9.6),(-1.1,9.6),(-1.1,21),(-2.1,19)],1.2,"body","accent");t.poly([(1.1,9.6),(2,9.6),(2,14),(1.1,16)],1.2,"accent")
    for y in (11,13.5,16): t.box(-2.3,y,-1.4,y+.6,1.45,"accent")
    for k in range(3):
        y=10.5+((f+k/3)%1)*12.5;t.box(-.45,y,.45,y+1.1,.95,"edge",True)
    t.gem(.4,7.8,.6,"glow","accent")
# ================= PICKAXES =================
def haft(t,top,style):
    handle(t,0,top,.6);pommel(t,style)
def p_crystal(t,f):
    haft(t,19,0)
    for s in (-1,1): t.poly([(0,20.8),(s*3,20.8),(s*6.5,19.4),(s*10,15.2),(s*7,17.4),(s*3.4,18.4),(0,18.2)],1.1,"body","edge")
    for s in (-1,1): t.line(bez((s*1.5,18),(s*3,16),(s*1,15),7),.4,.9,"accent")
    p=1+.16*math.sin(2*math.pi*f)
    t.poly(mir([(0,17),(1.7*p,19.5),(.9,21.5),(0,23.5*p**.3)]),1.8,"gem","edge",glow=True)
def p_divine(t,f):
    haft(t,18,2)
    for s in (-1,1):
        t.poly([(0,20.6),(s*3,21.8),(s*6,21),(s*8.6,18),(s*9.4,14.6),(s*7,17.6),(s*5,18.4),(s*3.4,17),(s*2,18.4),(0,18)],1.1,"body","accent")
        for k,x in enumerate((2.6,4.4,6)): t.poly([(s*x,21),(s*(x+.5),23.4-k*.5),(s*(x+1),20.8)],.8,"accent")
    t.line(bez((-6,19.6),(0,22.4),(6,19.6),16),.3,1.3,"accent");t.gem(0,19.4,1.0,d=2.0)
    t.poly(mir([(0,21),(.9,22),(0,25)]),1.0,"accent")
def p_void(t,f):
    haft(t,19,1)
    t.poly([(-1,20.8),(-4,22),(-8,21),(-11,15),(-8.4,18),(-7.6,16),(-6,18.6),(-3,18.4),(0,17.6)],1.1,"body","accent")
    t.poly([(-1,20.8),(2,22.6),(3.4,21.2),(6,22),(7.4,18.6),(8,16.8),(5.6,19),(4,17.6),(1,18),(0,17.6)],1.1,"body","accent")
    for x,y,h in ((-5,21,2.6),(3,21.6,2),(0,20.4,3.6)):
        t.poly([(x-.7,y),(x+.7,y),(x+.1,y+h)],1.0,"gem","glow",glow=True)
    t.gem(0,19,.8)
    for k,(x,y) in enumerate(((-9,23),(8,23),(-3,25),(5,25.5))):
        yy=y+.7*math.sin(2*math.pi*(f+k/4));t.box(x-.3,yy-.6,x+.3,yy+.6,.5,"gem",True)
def p_glacial(t,f):
    haft(t,18,3)
    for s,L in ((-1,11),(1,7.5)):
        t.poly([(0,21),(s*L*.4,21.6),(s*L*.75,19.8),(s*L,13.6 if s<0 else 15),(s*L*.62,17.8),(s*L*.55,16.4),(s*L*.4,18.4),(0,17.8)],1.0,"body","edge")
    for x,h in ((-4,2.8),(-1.8,4),(1.2,3),(3.4,1.8)): t.poly([(x-.8,20.6),(x+.8,20.6),(x-.3,20.6+h)],.7,"gem","edge",glow=True)
    t.box(-1.2,17.6,1.2,18.6,1.7,"accent");t.gem(0,19.6,.8)
def p_aether(t,f):
    haft(t,16,4)
    t.box(-2.4,16,2.4,21,2.2,"body");t.box(-2.6,17,2.6,17.6,2.45,"accent");t.box(-1.1,18.3,1.1,20.3,2.55,"glow",True)
    for i,(x,w) in enumerate(((2.4,3.6),(3.6,3.0),(4.8,2.3),(6.0,1.6),(7.2,.9))):
        t.box(-x-1.2,18.5-w/2,-x,18.5+w/2,w*.62,"edge" if i%2 else "accent")
    t.box(-9.4,18.2,-8.4,18.8,.5,"glow",True)
    t.poly([(2.4,20),(6.5,20.4),(9,17),(6.8,18.6),(2.4,17.6)],1.1,"body","accent")
    for k in range(6):
        a=2*math.pi*(f/2+k/6);cx=-5.2+0;t.box(cx-.3,18.5+math.sin(a)*2.5-.3,cx+.3,18.5+math.sin(a)*2.5+.3,.55,"glow",True,math.cos(a)*2.5)
# ================= AXES (cutting edge towards -x) =================
def a_celestial(t,f):
    haft(t,21,3)
    t.poly([(0,20),(-3,20.6),(-6.6,23.4),(-8.4,19),(-7.8,14.6),(-5,11.6),(-4,14.6),(0,15.4)],1.0,"body","edge")
    t.line(bez((-6,21.6),(-7.4,17.6),(-5,13.6),12),.34,1.25,"accent")
    t.poly([(0,16),(3,17),(4.4,19),(2.4,19.2),(3,21),(0,20)],1.0,"accent")
    t.gem(-2.2,17.7,1.0,d=1.9);t.poly(mir([(0,21),(.9,22),(0,25.5)]),.9,"gem","edge",glow=True)
def a_eclipse(t,f):
    haft(t,21,1)
    for s in (-1,1):
        t.poly(crescent(s*1.2,18,6.8,180-70 if s<0 else -70,180+70 if s<0 else 70,4.4),1.0,"body","edge")
        t.box(min(s*.5,s*3),17.4,max(s*.5,s*3),18.6,1.2,"accent")
    t.gem(0,18,1.15,"body","glow",2.0,False)
    for k in range(8):
        a=2*math.pi*(f/8+k/8);t.box(math.cos(a)*2.5-.25,18+math.sin(a)*2.5-.25,math.cos(a)*2.5+.25,18+math.sin(a)*2.5+.25,2.2,"glow",True)
    t.poly(mir([(0,21),(.6,23),(0,26)]),.8,"gem","edge",glow=True)
def a_aurelia(t,f):
    haft(t,20,2)
    t.poly([(0,20.4),(-2.6,22.8),(-4,21.4),(-6.4,23.6),(-7,20.4),(-9,19),(-7,17.4),(-8.2,14),(-5,14.6),(-3.4,12.8),(-2.4,15.4),(0,15)],1.0,"body","accent")
    for y0,y1 in ((18.4,21),(17.2,15)): t.line(bez((-1,17.8),(-3.6,y0),(-5.6,y1),10),.3,1.25,"accent")
    for k,(x,y) in enumerate(((4.6,22),(5.2,19.4),(4.2,17))): t.poly([(0,19.6-k*1.2),(x,y),(x*.5,y-1.6),(0,18-k*1.2)],1.0-k*.15,"accent")
    t.gem(-2.6,17.8,.95,"body","accent",1.9,False);t.gem(0,21.8,.65)
def a_winter(t,f):
    haft(t,20,0)
    t.poly([(0,21),(-3,21.4),(-4.4,25),(-5,21.6),(-8.6,22.6),(-6.8,19),(-10,16.8),(-6.6,15.4),(-7.4,11),(-4.6,14),(-3,13),(-2.2,16),(0,15.6)],.85,"body","edge")
    t.box(-1.4,15.4,1.2,21.2,1.5,"accent")
    for x,y in ((-6.6,20),(-7.4,17),(-5.8,14)): t.line([(-1,18),(x,y)],.3,1.05,"edge")
    t.poly([(1.2,19),(4.6,20.4),(3,18.4),(4.6,17),(1.2,17.4)],.8,"gem","edge",glow=True)
    t.gem(-1.2,18.2,.85)
def a_quantum(t,f):
    haft(t,15,4)
    t.box(-1.5,15,1.9,21.4,2.1,"accent");t.box(-1.8,15.4,-1,21,2.4,"body")
    t.poly([(-1.8,21),(-6,22.4),(-7.6,21),(-7.6,15.4),(-5.6,13.4),(-1.8,15.4)],.9,"body","accent")
    t.poly([(-7.6,21.4),(-8.8,20),(-8.8,16),(-6.6,13.6),(-7.6,15.4),(-7.6,21)],.45,"glow",None,glow=True)
    t.box(1.9,16.4,4.4,19.8,1.5,"body");t.box(4.4,17,5.4,19.2,1.0,"accent")
    p=1+.2*math.sin(4*math.pi*f);t.box(-3.9-p*.8,18.1-p*.8,-3.9+p*.8,18.1+p*.8,1.7,"glow",True,0,True)
    for k in range(6):
        a=2*math.pi*(f/6+k/6);t.box(-3.9+math.cos(a)*2.4-.3,18.1+math.sin(a)*2.4-.3,-3.9+math.cos(a)*2.4+.3,18.1+math.sin(a)*2.4+.3,1.5,"edge")
# ================= SHOVELS =================
def v_moonlit(t,f):
    haft(t,16,0)
    t.poly(mir([(0,15.6),(2,16),(3.2,18),(3,21.5),(1.6,23),(0,22)]),.9,"body","edge")
    t.poly(crescent(0,21.2,4.6,20,160,1.9),1.2,"accent","edge")
    t.gem(0,18.4,.9);t.line([(0,19.8),(0,21.6)],.3,1.15,"accent")
    for s in (-1,1): t.line(bez((0,15),(s*2.4,14.4),(s*2.2,12.6),8),.36,.9,"accent")
def v_seraphic(t,f):
    haft(t,16,2)
    t.poly(mir([(0,16),(1.8,16.4),(3,19),(2.6,23),(1.2,24.6),(0,26)]),.9,"body","accent")
    for s in (-1,1):
        for k,(x,y) in enumerate(((7,21),(6.4,18.6),(5.2,16.4))): t.poly([(s*.8,16.6-k*.5),(s*x*.6,y-1.4),(s*x,y+.6),(s*x*.55,y-2.6),(s*.8,15.2-k*.4)],.85-k*.15,"body","accent")
    t.gem(0,17.4,.95,d=1.9);t.line([(0,19),(0,23)],.34,1.15,"accent");t.poly(mir([(0,20),(1.1,21.4),(0,22.8)]),1.2,"accent")
def v_abyss(t,f):
    haft(t,16,1)
    t.poly([(-1,15.6),(1,15.6),(2.4,17),(4.2,17.6),(3,19.4),(3.6,22),(1.2,21.6),(.6,26.4),(-1,22.6),(-3.8,23.4),(-2.8,19.8),(-4.4,18),(-2.2,17.2)],1.0,"body","accent")
    t.poly(mir([(0,16.8),(1.3,19),(0,23.4)]),1.6,"gem","glow",glow=True)
    for s in (-1,1): t.line([(s*.6,16),(s*3.6,13.8),(s*3,15.8)],.4,.9,"accent")
def v_glacial(t,f):
    haft(t,16,3)
    t.poly(mir([(0,16),(2.2,16.4),(1.8,18),(3.8,19),(2.6,20.4),(3.4,23),(1.4,22.6),(0,26.6)]),.75,"body","edge")
    t.line([(0,16),(0,24.6)],.45,1.1,"edge")
    for y in (18.4,21): 
        for s in (-1,1): t.line([(0,y),(s*2,y+1.6)],.28,.95,"edge")
    t.box(-2.4,15.2,2.4,16.4,1.4,"accent");t.gem(0,15.8,.7)
def v_nova(t,f):
    haft(t,14,4)
    t.box(-1.6,13.8,1.6,16.6,1.8,"accent");t.box(-.7,14.5,.7,15.9,2.1,"glow",True)
    t.poly([(-1,16.6),(1,16.6),(1,19),(-1,19)],1.2,"body","accent")
    for s in (-1,1): t.poly([(s*1,17),(s*3.6,18),(s*3.6,23),(s*2,25),(s*1,23)],1.0,"body","accent")
    t.poly([(-1,19),(1,19),(1,22.4),(0,23.6),(-1,22.4)],.4,"glow",None,glow=True)
    for k in range(3):
        y=17+((f+k/3)%1)*7;t.box(-1.2,y,1.2,y+.4,.75,"edge",True)
    for s in (-1,1): t.box(min(s*3.6,s*4.4),19,max(s*3.6,s*4.4),21.5,.8,"glow",True)
# ================= HOES (blade towards -x) =================
def h_lunar(t,f):
    haft(t,20,0)
    t.poly(crescent(-2.6,15.6,6.6,62,188,2.6),.9,"body","edge")
    t.poly(crescent(1.4,20.2,2.3,-80,150,1.0,10),1.0,"accent","edge");t.gem(0,20,.85);t.gem(-5.2,21,.35)
def h_eden(t,f):
    haft(t,20,2)
    t.poly([(0,21),(-4,22),(-7.6,20.6),(-8.6,16.8),(-6.6,18.8),(-4,19.4),(0,19)],.9,"body","accent")
    for (ax,ay),(bx,by),(cx,cy) in (((0,13),(2.8,15),(.6,18)),((0,19),(-2,17),(-4.6,18.2)),((0,20),(3,21),(3.4,23.6))):
        t.line(bez((ax,ay),(bx,by),(cx,cy),12),.3,.85,"accent")
    for x,y,a in ((2.4,15.4,30),(-3,17,200),(3.6,23.6,75),(1.4,23,110),(-6,22.4,140)):
        r=math.radians(a);u=(math.cos(r),math.sin(r));v=(-u[1]*.7,u[0]*.7)
        t.poly([(x,y),(x+u[0]+v[0],y+u[1]+v[1]),(x+u[0]*2.4,y+u[1]*2.4),(x+u[0]-v[0],y+u[1]-v[1])],.6,"accent","edge",.4)
    t.gem(0,20,.9,"body","accent",1.8,False)
def h_void(t,f):
    haft(t,20,1)
    t.poly([(0,21),(-3,23),(-7,21.6),(-9,15.4),(-6.6,18.4),(-5,17),(-3.6,19.4),(0,18.6)],.9,"body","accent")
    for k in range(5):
        a=math.radians(90+k*72);u=(math.cos(a),math.sin(a));v=(-u[1],u[0])
        t.poly([(.6*u[0],21+.6*u[1]),(2*u[0]+1*v[0],21+2*u[1]+1*v[1]),(3.6*u[0],21+3.6*u[1]),(2*u[0]-1*v[0],21+2*u[1]-1*v[1])],.7,"accent","gem",.4)
    t.gem(0,21,.85)
    for k in range(5):
        a=2*math.pi*(f/5+k/5);t.box(math.cos(a)*4.8-.3,21+math.sin(a)*4.8-.3,math.cos(a)*4.8+.3,21+math.sin(a)*4.8+.3,.5,"glow",True,0,True)
def h_frost(t,f):
    haft(t,20,3)
    t.poly([(0,21.2),(-3,22),(-8.6,21),(-7,19.6),(-8,17),(-5.6,18.2),(-5,15.4),(-3.4,18.8),(0,19)],.8,"body","edge")
    for a,L in ((90,4.6),(48,3.8),(132,3.8),(6,2.8),(-36,2.4)):
        r=math.radians(a);u=(math.cos(r),math.sin(r));v=(-u[1],u[0])
        t.poly([(0,20.4),(u[0]*L*.6+v[0]*.95,20.4+u[1]*L*.6+v[1]*.95),(u[0]*L,20.4+u[1]*L),(u[0]*L*.6-v[0]*.95,20.4+u[1]*L*.6-v[1]*.95)],.65,"gem","edge",.4)
    t.gem(0,20.4,.75,"edge","accent")
def h_aether(t,f):
    haft(t,18,4)
    t.box(-1.6,18,1.6,21.4,2.0,"accent");t.box(-.7,19,.7,20.4,2.3,"glow",True)
    t.box(-7,20,-1.6,21,1.0,"body");t.box(-7,18.6,-6,20,1.0,"body")
    for k,x in enumerate((-9,-7.2,-5.4)): t.poly([(x,18.6),(x+1.2,18.6),(x+.2,14.6+k*.8)],.5,"glow","edge",.4,True)
    t.box(-9.2,18.6,-4,19.4,1.3,"accent");t.box(1.6,19,3.4,20.6,1.4,"body")
    for k in range(6):
        a=2*math.pi*(f/2+k/6);t.box(math.cos(a)*1.9-.3,16.6-.3,math.cos(a)*1.9+.3,16.6+.3,.6,"glow",True,math.sin(a)*1.9)
# ================= SPEARS =================
def shaft(t,top,w=.5):
    t.box(-w,0,w,top,w*2-.06,"grip")
    for y in (0,9,17,top-1): t.box(-w-.16,y,w+.16,y+.55,w*2+.26,"accent")
def r_celestial(t,f):
    shaft(t,28);pommel(t,3)
    t.poly(mir([(0,28.5),(1.2,29.6),(2.2,32.5),(1,35),(0,39)]),1.0,"gem","edge",glow=True);t.line([(0,29),(0,36)],.3,1.25,"edge")
    for s in (-1,1): t.line(bez((s*.6,27),(s*4,28.4),(s*3,33),12),.45,.8,"accent");t.gem(s*3,33.4,.35)
    t.gem(0,27.6,.75)
def r_nocturne(t,f):
    shaft(t,28,.46);pommel(t,1)
    t.poly([(-.8,28),(.8,28),(1.3,31),(3.6,30),(2.2,33),(1.1,32.6),(.9,35),(0,40),(-1.2,34),(-1,31.6),(-3,28.4),(-3.2,25),(-1.6,28.2)],.9,"body","edge")
    t.gem(0,28.4,.7);t.line([(0,29.6),(0,36)],.28,1.1,"accent")
    t.line(bez((0,23),(2,25),(.4,27),8),.3,.9,"edge");t.line(bez((0,20),(-2,22),(-.4,24),8),.3,.9,"edge")
def r_seraphic(t,f):
    shaft(t,28);pommel(t,2)
    t.poly(mir([(0,29),(1.1,29.4),(1.6,33),(0,39.5)]),1.0,"body","accent")
    for s in (-1,1):
        for k,(x,y) in enumerate(((5.8,34),(5.6,31.4),(4.4,29))): t.poly([(s*.6,29-k*.7),(s*x*.55,y-1.8),(s*x,y+.6),(s*x*.55,y-2.8),(s*.6,27.6-k*.6)],.85-k*.14,"body","accent")
    t.gem(0,28.8,.85,d=1.9);t.line([(0,31),(0,36)],.3,1.2,"accent")
def r_glacial(t,f):
    shaft(t,27);pommel(t,0)
    t.box(-3.8,27,3.8,28.6,1.1,"accent")
    t.poly(mir([(0,28.4),(.7,29),(1.4,33),(0,39.5)]),.95,"gem","edge",glow=True)
    for s in (-1,1): t.poly([(s*2.6,28.4),(s*4,28.4),(s*5,32),(s*3.4,37),(s*3.6,33),(s*2.4,31)],.8,"body","edge")
    t.gem(0,27.8,.8)
    for k,(x,y) in enumerate(((-2.2,35),(2.2,35),(-4.8,26),(4.8,26))):
        yy=y+.7*math.sin(2*math.pi*(f+k/4));t.box(x-.3,yy-.55,x+.3,yy+.55,.45,"glow",True,0,True)
def r_astral(t,f):
    shaft(t,26,.55);pommel(t,4)
    t.box(-1.6,26,1.6,29,1.7,"accent");t.box(-2.4,26.6,-1.6,28.4,1.2,"body");t.box(1.6,26.6,2.4,28.4,1.2,"body")
    t.poly([(-.7,29),(.7,29),(.7,37),(0,40)],.5,"glow",None,glow=True)
    t.poly([(-2,29),(-.7,29),(-.7,37),(-2,33.4)],1.0,"body","accent");t.poly([(.7,29),(1.7,29),(1.7,32),(.7,34.5)],1.0,"body","accent")
    for k in range(3):
        y=29.4+((f+k/3)%1)*7.5;t.box(-.35,y,.35,y+.8,.85,"edge",True)
    for k in range(6):
        a=2*math.pi*(f/2+k/6);t.box(math.cos(a)*1.9-.28,23.8,math.cos(a)*1.9+.28,24.35,.55,"glow",True,math.sin(a)*1.9)
SKINS={
 "swords":[("celestias_oath","Celestia's Oath","celestia",s_celestia,1),("nocturne","Nocturne","nocturne",s_nocturne,1),("aurelias_judgment","Aurelia's Judgment","aurelia",s_aurelia,0),("frostveil","Frostveil","frost",s_frost,1),("astral_edge","Astral Edge","astral",s_astral,1)],
 "pickaxes":[("crystal_breaker","Crystal Breaker","celestia",p_crystal,1),("divine_excavator","Divine Excavator","aurelia",p_divine,0),("void_reaper","Void Reaper","nocturne",p_void,1),("glacial_fang","Glacial Fang","frost",p_glacial,0),("aether_drill","Aether Drill","astral",p_aether,1)],
 "axes":[("celestial_cleaver","Celestial Cleaver","celestia",a_celestial,0),("eclipse_splitter","Eclipse Splitter","nocturne",a_eclipse,1),("aurelias_wrath","Aurelia's Wrath","aurelia",a_aurelia,0),("winters_edge","Winter's Edge","frost",a_winter,0),("quantum_hatchet","Quantum Hatchet","astral",a_quantum,1)],
 "shovels":[("moonlit_spade","Moonlit Spade","celestia",v_moonlit,0),("seraphic_digger","Seraphic Digger","aurelia",v_seraphic,0),("abyssal_shard","Abyssal Shard","nocturne",v_abyss,0),("glacial_spade","Glacial Spade","frost",v_glacial,0),("nova_excavator","Nova Excavator","astral",v_nova,1)],
 "hoes":[("lunar_harvest","Lunar Harvest","celestia",h_lunar,0),("edens_grace","Eden's Grace","aurelia",h_eden,0),("void_blossom","Void Blossom","nocturne",h_void,1),("frost_petal","Frost Petal","frost",h_frost,0),("aether_cultivator","Aether Cultivator","astral",h_aether,1)],
 "spears":[("celestial_piercer","Celestial Piercer","celestia",r_celestial,0),("nocturne_lance","Nocturne Lance","nocturne",r_nocturne,0),("seraphic_verdict","Seraphic Verdict","aurelia",r_seraphic,0),("glacial_trident","Glacial Trident","frost",r_glacial,1),("astral_vanguard","Astral Vanguard","astral",r_astral,1)]}
GRIP={"swords":3.5,"pickaxes":5,"axes":5,"shovels":5,"hoes":5,"spears":13}
def to_model(tool,cat,name):
    base=2 if cat=="spears" else 1;g=GRIP[cat];els=[]
    for n,(x0,y0,x1,y1,z0,z1,mat,glow,rot) in enumerate(tool.boxes):
        f=[8+x0,base+y0-g,8+z0];to=[8+x1,base+y1-g,8+z1]
        if rot: f[0]+=0; 
        ti=MATS.index(mat);tx,ty=(ti%4)*64,(ti//4)*64
        def uv(a,b,a2,b2):
            # planar mapping inside the material tile (4 texels per unit)
            wu=min(62,max(2,(a2-a)*5));hv=min(62,max(2,(b2-b)*5))
            if mat=="gem": return [(tx+1)/16,(ty+1)/16,(tx+63)/16,(ty+63)/16]
            u=tx+1+((a*5)%(62-wu+1e-6) if wu<61 else 0);v=ty+1+((b*5)%(62-hv+1e-6) if hv<61 else 0)
            return [round(c/16,4) for c in (u,v,u+wu,v+hv)]
        dx,dy,dz=x1-x0,y1-y0,z1-z0
        faces={k:{"uv":uv(*r),"texture":"#0"} for k,r in {"north":(x0,-y1,x0+dx,-y1+dy),"south":(x0,-y1,x0+dx,-y1+dy),"east":(z0,-y1,z0+dz,-y1+dy),"west":(z0,-y1,z0+dz,-y1+dy),"up":(x0,z0,x0+dx,z0+dz),"down":(x0,z0,x0+dx,z0+dz)}.items()}
        e={"from":[round(v,3) for v in f],"to":[round(v,3) for v in to],"faces":faces}
        if rot: e["rotation"]={"angle":45,"axis":"z","origin":[round((f[0]+to[0])/2,3),round((f[1]+to[1])/2,3),8]}
        if glow: e["light_emission"]=15
        assert all(-16<=v<=32 for v in e["from"]+e["to"]),(name,e["from"],e["to"])
        els.append(e)
    return els
def display(cat,els):
    xs=[v for e in els for v in (e["from"][0],e["to"][0])];ys=[v for e in els for v in (e["from"][1],e["to"][1])]
    c=np.array([(min(xs)+max(xs))/2-8,(min(ys)+max(ys))/2-8]);h=max(ys)-min(ys);w=max(xs)-min(xs)
    s=min(.95,21.5/(h+w*.35));r=math.radians(-45);R=np.array([[math.cos(r),-math.sin(r)],[math.sin(r),math.cos(r)]])
    tr=[round(float(v),2) for v in -(R@(c*s))]
    gui={"rotation":[0,0,-45],"translation":[tr[0],tr[1],0],"scale":[round(s,3)]*3}
    def pair(rot,trans,sc):
        return {"rotation":rot,"translation":trans,"scale":sc},{"rotation":[rot[0],-rot[1],-rot[2]],"translation":trans,"scale":sc}
    if cat=="spears":   # vanilla 1.21.11 spear_in_hand, turned 45 degrees because the model is upright
        tr3=pair([5,270,-85],[0,2,2],[1,1,1]);fp=pair([-20,90,-80],[3.13,2,.13],[.82,.82,.82])
    else:               # vanilla item/handheld, same correction
        tr3=pair([0,-90,10],[0,4,.5],[.85,.85,.85]);fp=pair([0,-90,-20],[1.13,3.2,1.13],[.68,.68,.68])
    return {"gui":gui,"thirdperson_righthand":tr3[0],"thirdperson_lefthand":tr3[1],"firstperson_righthand":fp[0],"firstperson_lefthand":fp[1],
            "ground":{"translation":[0,3,0],"scale":[.45,.45,.45]},"fixed":{"rotation":[0,180,-45],"translation":[-tr[0],tr[1],0],"scale":gui["scale"]},"on_shelf":{"rotation":[0,0,-45],"translation":[tr[0],tr[1],0],"scale":gui["scale"]}}
FRAMES=16
if __name__=="__main__":
    for c in CATS:
        for d in ("models/item","textures/item","items"): os.makedirs(f"{M}/{d}/{c}",exist_ok=True)
    os.makedirs(f"{M}/animations",exist_ok=True)
    registry={};stats=[]
    for cat,lst in SKINS.items():
        registry[cat]=[]
        for sid,title,theme,fn,anim in lst:
            atlas(theme).save(f"{M}/textures/item/{cat}/{sid}.png");ref=f"lunelle:item/{cat}/{sid}"
            first=Tool();fn(first,0.0);disp=display(cat,to_model(first,cat,sid))
            for i in range(FRAMES if anim else 1):
                t=Tool();fn(t,i/FRAMES);suffix=f"_f{i}" if i else ""
                els=to_model(t,cat,sid)
                json.dump({"texture_size":[256,256],"textures":{"0":ref,"particle":ref},"gui_light":"front","elements":els,"display":disp},open(f"{M}/models/item/{cat}/{sid}{suffix}.json","w"),separators=(",",":"))
                json.dump({"model":{"type":"minecraft:model","model":ref+suffix}},open(f"{M}/items/{cat}/{sid}{suffix}.json","w"))
            registry[cat].append({"id":sid,"name":title,"frames":FRAMES if anim else 1})
            stats.append(len(first.boxes))
    json.dump(registry,open(f"{M}/tools.json","w"),indent=1)
    print(len(stats),sum(len(v) for v in registry.values()),min(stats),max(stats))
