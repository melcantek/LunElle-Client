"""Turns every cosmetic made earlier into the LunElle rig format (parts, cubes, animation channels)."""
import json,math,zipfile,io,os,shutil,glob,sys
OUT="common/src/main/resources/assets/lunelle"
for d in ("cosmetics","animations","textures/cosmetic","familiars"): os.makedirs(f"{OUT}/{d}",exist_ok=True)
H="/home/claude";ETH=f"{H}/eth/mod/src/main/resources/assets/ethereal_cosmetics"
FACE={"north":"n","south":"s","east":"e","west":"w","up":"u","down":"d"}
def sine(ch,axis,amp,cycles,phase=0): return {"channel":ch,"axis":axis,"type":"sine","amp":amp,"cycles":cycles,"phase":round(phase,3)}
def convert(cid,model,png,attach,yaw_flap=0):
    disp=model["display"]["head"];s=disp.get("scale",[1,1,1])[0]*0.625;tr=[v*0.625 for v in disp.get("translation",[0,0,0])]
    roll=math.radians(disp.get("rotation",[0,0,0])[2]);cr,sr=math.cos(roll),math.sin(roll)
    def pt(v):
        x,y,z=[(v[i]-8)*s for i in range(3)]
        return [round(x*cr-y*sr+tr[0],3),round(x*sr+y*cr+tr[1]+4,3),round(z+tr[2],3)]
    def box(e):
        a=[(e["from"][i]-8)*s for i in range(3)];b=[(e["to"][i]-8)*s for i in range(3)]
        mid=pt([(e["from"][i]+e["to"][i])/2 for i in range(3)]);half=[(b[i]-a[i])/2 for i in range(3)]
        c={"from":[round(mid[i]-half[i],3) for i in range(3)],"to":[round(mid[i]+half[i],3) for i in range(3)]}
        fu=[[0,0,0,0]]*6;faces=""
        for i,n in enumerate(["north","south","east","west","up","down"]):
            if n in e["faces"]: faces+=FACE[n];fu[i]=[round(v*16,2) for v in e["faces"][n]["uv"]]
        c.update(faces=faces,faceUv=fu,uv=[0,0,1,1])
        if e.get("light_emission"): c["glow"]=True
        rots=[]
        if "rotation" in e:
            r=e["rotation"]
            # element rotation happens before the display roll, both around z commute; x/y keep their axis
            rots={"axis":r["axis"],"angle":r["angle"],"origin":pt(r["origin"])}
            c["rot"]=rots
        if roll:
            c["roll"]={"axis":"z","angle":round(math.degrees(roll),2),"origin":mid}
        return c
    groups=model.get("groups") or [{"name":"all","children":list(range(len(model["elements"])))}]
    parts=[];anim={};seen=set()
    def side(n): return "left" if n.endswith("_left") else "right" if n.endswith("_right") else None
    if yaw_flap:
        for sd,sg in (("left",-1),("right",1)):
            z=2.5;parts.append({"name":"flap_"+sd,"parent":None,"pivot":[sg*1.2,-1,z],"cubes":[]})
            anim["flap_"+sd]=[sine("rot","y",-sg*yaw_flap,6),sine("rot","z",sg*yaw_flap*.25,6,1.2)]
    for k,g in enumerate(groups):
        ids=[i for i in g["children"] if isinstance(i,int)];seen.update(ids)
        name=g["name"];sd=side(name);parent="flap_"+sd if yaw_flap and sd else None
        cubes=[box(model["elements"][i]) for i in ids]
        if not cubes: continue
        cen=[sum((c["from"][j]+c["to"][j])/2 for c in cubes)/len(cubes) for j in range(3)]
        parts.append({"name":name,"parent":parent,"pivot":[round(v,3) for v in cen],"cubes":cubes})
        if "float" in name or "mote" in name or "drops" in name or "hem" in name and "crystal" in cid: anim[name]=[sine("pos","y",.45,4,k*1.3)]
        elif name in ("centrepiece","centre","gems","sidegems","tips","sapphires"): anim[name]=[sine("pos","z",-.06,6,k)]
    rest=[i for i in range(len(model["elements"])) if i not in seen]
    if rest: parts.append({"name":"rest","parent":None,"pivot":[0,0,0],"cubes":[box(model["elements"][i]) for i in rest]})
    json.dump({"texture_size":256,"attach":attach,"parts":parts,"ribbons":[],"particles":None},open(f"{OUT}/cosmetics/{cid}.json","w"),separators=(",",":"))
    json.dump({"loop_ticks":240,"parts":anim,"ribbons":{}},open(f"{OUT}/animations/{cid}.json","w"))
    open(f"{OUT}/textures/cosmetic/{cid}.png","wb").write(png)
def from_zip(cid,path,attach="head",flap=0,model_name=None):
    z=zipfile.ZipFile(path);names=z.namelist()
    m=[n for n in names if "/models/item/" in n and n.endswith(".json") and not n.endswith(("_left.json","_right.json"))]
    m=[n for n in m if not model_name or model_name in n][0]
    png=[n for n in names if "/textures/" in n and n.endswith(".png")][0]
    convert(cid,json.loads(z.read(m)),z.read(png),attach,flap)
for cid,p in [("celestial_requiem",f"{H}/cr/CelestialRequiem_pack.zip"),("azure_divinity",f"{H}/az/AzureDivinity_pack.zip"),("seraphic_diadem",f"{H}/sd/SeraphicDiadem_pack.zip"),
              ("eternal_starlight",f"{H}/es/EternalStarlight_pack.zip"),("crystal_reverie",f"{H}/cv/CrystalReverie_pack.zip")]: from_zip(cid,p)
for cid,p,f in [("seraphic_wings",f"{H}/sw/SeraphicWings_pack.zip",16),("celestial_eclipse",f"{H}/ce/CelestialEclipse_pack.zip",14),("crystal_butterfly","/mnt/user-data/outputs/CrystalReverieWings_pack.zip",26)]: from_zip(cid,p,"body",f)
MK=f"{H}/mk/Anime_Mask_Collection";VL=f"{H}/vl/Veil_Series"
for cid,folder,pack in [("nocturne_masquerade","Nocturne_Masquerade",MK),("lunar_specter","Lunar_Specter",MK),("seraphic_wraith","Seraphic_Wraith",MK),("aurelias_veil","Aurelias_Veil",VL),("eclipse_veil","Eclipse_of_Divinity",VL),("nocturne_veil","Nocturne_Veil",VL)]:
    from_zip(cid,f"{pack}/{folder}/{folder}_resourcepack.zip")
SW=f"{H}/as/Astral_Sword_Collection"
for cid,f in [("blade_aurelia","Aurelias_Judgment"),("blade_reverie","Crystal_Reverie"),("blade_celestia","Celestias_Oath")]:
    convert(cid,json.load(open(f"{SW}/{f}/model.json")),open(f"{SW}/{f}/texture.png","rb").read(),"body")
# the already animated cosmetics
for cid in ["ethereal_ribbon","celestial_orbit_halo","celestial_orbit_halo_ascendant","aetherial_crown","lunar_ascendance","ethereal_seraph","nocturne","luminous_pixie","eclipse_raven"]:
    for a,b in [(f"cosmetics/{cid}.json",)*2,(f"animations/{cid}.json",)*2,(f"textures/cosmetic/{cid}.png",)*2]: shutil.copy(f"{ETH}/{a}",f"{OUT}/{b}")
for f in glob.glob(f"{ETH}/familiars/*.json"): shutil.copy(f,f"{OUT}/familiars/")
print(len(glob.glob(f"{OUT}/cosmetics/*.json")))
