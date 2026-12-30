"""Capes, shoulder and chest pieces, and special effects."""
import json,math,random,os,numpy as np
from PIL import Image,ImageDraw
exec(open(os.path.join(os.path.dirname(__file__),'rig_lib.py')).read())
random.seed(31)
def metal(a,b,c): return grad(64,64,[a,b,c,b,a])
PINK=((255,240,246),(232,160,196),(255,252,253));VIO=((70,56,96),(16,10,28),(120,96,160));GOLD_=((255,242,200),(184,144,86),(255,250,224))
def cloth(c0,c1,trim,emb):
    im=grad(96,256,[c0,c1,c0],1.5,235);d=ImageDraw.Draw(im)
    for x,w,col in [(2,6,trim),(10,2,emb),(83,2,emb),(88,6,trim)]: d.line([(x,0),(x,255)],fill=col,width=w)
    for y in range(20,256,34):
        for k in range(6): a=k*math.pi/3;d.ellipse([48+9*math.cos(a)-5,y+9*math.sin(a)-5,48+9*math.cos(a)+5,y+9*math.sin(a)+5],outline=emb)
    d.rectangle([0,246,95,255],fill=trim);return im
def put(m,name,attach):
    m.save();f=f"{RES}/cosmetics/{m.name}.json";d=json.load(open(f));d["attach"]=attach;json.dump(d,open(f,"w"),separators=(",",":"))
def base(name,extra):
    t={"silver":(metal(*[(250,252,255),(158,172,200),(255,255,255)]),(96,0)),"glow":(grad(64,64,[(255,255,255),(255,200,232),(240,250,255)]),(160,0))};t.update(extra);return M(name,t)
def cape(name,cl,trim_metal,gemc,phase):
    m=base(name,{"ribbon":(cl,(0,0)),"trim":(metal(*trim_metal),(96,64)),"gem":(gemtex(*gemc),(160,64))})
    m.ribbons.append({"name":"cape","anchor":[0,-.3,2.6],"length":20,"width":[8.4,10.5,13],"segments":14,"rest_x":9,"rest_z":0,"uv":[0,0,96,256],
      "anim":{"wave_x":{"amp":2.6,"cycles":3,"phase":phase,"spread":.5},"wave_z":{"amp":1.2,"cycles":2,"phase":phase,"spread":.4},"twist":{"amp":4,"cycles":1,"phase":0,"spread":.3},"walk_lift":46}})
    c=m.part("clasps")
    for s in (-1,1): m.gem(c,(s*3.6,-.4,2.9),.8,"trim");m.gem(c,(s*3.6,-.4,3.3),.45,"gem",True)
    for k in range(9): x=-3+k*.75;m.gem(c,(x,-.9-math.sin(k/8*math.pi)*.8,2.95),.22,"trim")
    put(m,name,"body")
cape("cape_sakura",cloth((255,226,240),(236,170,206),(244,246,252,255),(255,255,255,230)),((250,252,255),(158,172,200),(255,255,255)),((255,190,226),(170,60,140),(255,236,248)),0)
cape("cape_midnight",cloth((48,32,76),(12,8,24),(196,200,224,255),(176,124,255,230)),((250,252,255),(130,136,166),(235,238,250)),((188,128,255),(52,16,120),(236,214,255)),1.7)
def shoulders(name,tm,gemc,wing):
    m=base(name,{"trim":(metal(*tm),(0,0)),"gem":(gemtex(*gemc),(64,0)),"plate":(metal(tm[2],tm[0],tm[1]),(0,64))})
    for s in (-1,1):
        p=m.part(f"pauldron_{s}",(s*4.5,0,0),None,[sine("rot","z",s*2,4)])
        for k,(w,y,x) in enumerate([(4.4,.1,4.6),(3.8,.75,4.9),(2.8,1.35,5.2)]):
            m.cube(p,(s*x-w/2,y,-2.5+k*.35),(s*x+w/2,y+.65,2.5-k*.35),"plate",False,("z",-s*8,(s*x,y,0)))
            m.cube(p,(s*x-w/2-.1,y-.14,-2.65+k*.35),(s*x+w/2+.1,y+.06,2.65-k*.35),"trim",False,("z",-s*8,(s*x,y,0)))
        m.gem(p,(s*5.2,1.9,-2.0),.75,"trim");m.gem(p,(s*5.2,1.9,-2.45),.45,"gem",True)
        for k,(ang,L) in enumerate([(62,3.8),(36,4.4),(12,3.6)]):
            for i in range(5):
                t=(i+.5)/5;x=s*(6.0+math.cos(math.radians(ang))*L*t);y=.8+math.sin(math.radians(ang))*L*t;w=(.9 if wing else .6)*(1-t*.75)
                m.cube(p,(x-w/2,y-w/2,-.3+k*.3),(x+w/2,y+w/2,.1+k*.3),"trim" if (i+k)%2 else "plate")
        d=m.part(f"charm_{s}",(s*6.2,-.2,0),p,[sine("rot","z",9,5,s)])
        m.cube(d,(s*6.2-.06,-2.2,-.06),(s*6.2+.06,-.2,.06),"silver");m.gem(d,(s*6.2,-2.6,0),.45,"gem",True)
    put(m,name,"body")
shoulders("shoulder_seraph",GOLD_,((255,255,240),(214,178,110),(255,255,255)),True)
shoulders("shoulder_rose",PINK,((255,190,226),(170,60,140),(255,236,248)),False)
def chest(name,tm,gemc):
    m=base(name,{"trim":(metal(*tm),(0,0)),"gem":(gemtex(*gemc),(64,0))})
    b=m.part("brooch",(0,-3.4,-2.5),None,[sine("scale","all",.07,6)])
    for s in (-1,1):
        for k in range(10):
            t=k/9;x=s*(3.8-3.0*t);y=-.6-2.6*math.sin(t*math.pi/2);m.gem(b,(x,y,-2.35),.24,"trim")
        for k,(dx,dy) in enumerate([(1.6,.5),(2.1,-.3),(1.7,-1.1)]):
            for i in range(4):
                t=(i+1)/4;m.gem(b,(s*(.6+dx*t),-3.5+dy*t,-2.4-k*.02),.34*(1-t*.55),"trim")
    m.gem(b,(0,-3.5,-2.5),1.0,"trim");m.gem(b,(0,-3.5,-2.95),.62,"gem",True)
    d=m.part("drop",(0,-4.9,-2.6),None,[sine("rot","z",8,5)])
    m.cube(d,(-.07,-6.2,-2.65),(.07,-4.6,-2.55),"silver");m.gem(d,(0,-6.6,-2.6),.45,"gem",True)
    put(m,name,"body")
chest("chest_sapphire",((250,252,255),(150,166,200),(232,240,255)),((110,190,255),(14,40,150),(216,240,255)))
chest("chest_rose",PINK,((255,170,216),(160,40,120),(255,232,246)))
def stars(name,n,R,y,glowc,turns,attach="body"):
    m=base(name,{"star":(grad(64,64,glowc),(0,0))})
    for i in range(n):
        a=i*2*math.pi/n;p=(R*math.cos(a),y+3*math.sin(a*2),R*math.sin(a))
        o=m.part(f"orbit_{i}",(0,y,0),None,[spin("y",turns if i%3 else -turns)])
        s=m.part(f"star_{i}",p,o,[sine("pos","y",1.1,3,i*1.4),spin("y",4),sine("scale","all",.3,8,i)]);m.star(s,p,.7 if i%2 else 1.0,"star")
    m.particles={"interval_ticks":12,"points":[[R,y,0],[-R,y,0],[0,y+3,R]]};put(m,name,attach)
stars("stars_silver",9,11,-6,[(255,255,255),(150,204,255),(240,250,255)],1)
stars("stars_rose",7,9,-2,[(255,255,255),(255,176,220),(255,236,246)],2)
def sigil(name,glowc,tm,R,y,flat,turns):
    m=base(name,{"energy":(grad(64,64,glowc),(0,0)),"trim":(metal(*tm),(64,64))})
    for k,(r,t) in enumerate([(R,turns),(R*.68,-turns*2),(R*.4,turns*3)]):
        p=m.part(f"circle_{k}",(0,y,0),None,[spin("y",t),sine("pos","y",.25,4,k*2)])
        n=int(r*5)
        for i in range(n):
            a=i*360/n
            if k==1 and i%5==0: continue
            half=math.pi*r/n*1.05;m.cube(p,(-half,y-.09,r-.18-(i%2)*.004),(half,y+.09,r+.18),"energy",True,("y",a,(0,y,0)))
        for i in range(6 if k<2 else 3):
            a=i*2*math.pi/(6 if k<2 else 3);q=(r*math.sin(a),y+.1,r*math.cos(a));m.gem(p,q,.55-k*.1,"trim",False);m.star(p,(q[0],q[1]+.9,q[2]),.5,"energy")
        if k==0:
            for i in range(3):
                m.cube(p,(-r*.86,y-.05-i*.004,-r*.5-.08),(r*.86,y+.05,-r*.5+.08),"energy",True,("y",i*120,(0,y,0)))
    put(m,name,"body")
sigil("sigil_lunar",[(244,250,255),(150,196,255),(230,240,255)],((250,252,255),(150,166,200),(232,240,255)),11,-23.2,True,1)
sigil("sigil_abyss",[(240,220,255),(160,80,255),(214,170,255)],VIO,10,-23.2,True,1)
def orbit(name):
    m=base(name,{"ice":(gemtex((200,240,255),(60,130,230),(244,254,255)),(0,0)),"rose":(gemtex((255,214,238),(196,80,168),(255,240,250)),(64,64))})
    for k,(R,tilt,t) in enumerate([(9.5,18,1),(11,-24,-1)]):
        tl=m.part(f"tilt_{k}",(0,-7,0),None,[{"channel":"rot","axis":"z","type":"spin","cycles":0,"amp":0,"phase":tilt}])
        r=m.part(f"ring_{k}",(0,-7,0),tl,[spin("y",t)])
        for i in range(48):
            a=i*7.5
            if i%4!=3: m.cube(r,(-.45,-7.06,R-.07),(.45,-6.94,R+.07),"silver",True,("y",a,(0,-7,0)))
        for i in range(3):
            a=i*2*math.pi/3+k;p=(R*math.sin(a),-7,R*math.cos(a));m.gem(r,p,1.0,"silver");m.gem(r,p,.65,"ice" if k==0 else "rose",True,1.2)
    put(m,name,"body")
orbit("orbit_twin")
