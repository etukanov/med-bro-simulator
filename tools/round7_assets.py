import os
import json, os, random
from PIL import Image, ImageDraw
random.seed(3)
R=os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources'); A=R+'/assets/hospimc'; D=R+'/data/hospimc'
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=2)
def img(): return Image.new('RGBA',(16,16),(0,0,0,255))
def noisefill(im,c,a=8):
    px=im.load()
    for y in range(16):
        for x in range(16):
            px[x,y]=tuple(max(0,min(255,v+random.randint(-a,a))) for v in c)+(255,)
def frame(im,c):
    d=ImageDraw.Draw(im); d.rectangle([0,0,15,15],outline=c)
T=A+'/textures/block/'
# MRI scanner: white with a dark round bore, blue stripe
s=img(); noisefill(s,(228,230,234),5); frame(s,(170,175,185))
d=ImageDraw.Draw(s); d.ellipse([3,3,12,12],fill=(40,44,54),outline=(120,130,150)); d.ellipse([5,5,10,10],fill=(20,22,28))
d.rectangle([1,13,14,14],fill=(60,120,200)); s.save(T+'mri_scanner_side.png')
t=img(); noisefill(t,(225,227,232),5); frame(t,(170,175,185)); ImageDraw.Draw(t).rectangle([2,6,13,9],fill=(60,120,200)); t.save(T+'mri_scanner_top.png')
# Lecture podium: dark wood with a slanted top and a gold crest
s=img(); noisefill(s,(96,64,38),7); frame(s,(60,38,20)); d=ImageDraw.Draw(s)
for y in range(3,15,3): d.line([1,y,14,y],fill=(80,52,30))
d.rectangle([6,5,9,9],fill=(220,180,70)); d.point([(7,6),(8,6),(7,8),(8,8)],fill=(200,40,40)); s.save(T+'lecture_podium_side.png')
t=img(); noisefill(t,(110,74,44),7); frame(t,(60,38,20)); ImageDraw.Draw(t).rectangle([3,3,12,12],fill=(235,230,210)); ImageDraw.Draw(t).line([4,6,11,6],fill=(60,60,60)); ImageDraw.Draw(t).line([4,9,10,9],fill=(60,60,60)); t.save(T+'lecture_podium_top.png')
# Helipad beacon: dark tarmac with yellow H on top, red/white light sides
t=img(); noisefill(t,(52,54,58),6); d=ImageDraw.Draw(t); d.ellipse([1,1,14,14],outline=(230,200,40))
d.rectangle([4,4,5,11],fill=(240,240,240)); d.rectangle([10,4,11,11],fill=(240,240,240)); d.rectangle([6,7,9,8],fill=(240,240,240)); t.save(T+'helipad_beacon_top.png')
s=img(); noisefill(s,(60,62,66),6); frame(s,(40,40,44)); d=ImageDraw.Draw(s)
for x in range(0,16,4): d.rectangle([x,0,x+1,2],fill=(230,200,40))
d.rectangle([6,6,9,9],fill=(220,40,40)); d.point([(7,7)],fill=(255,200,200)); s.save(T+'helipad_beacon_side.png')
names={'mri_scanner':'MRI Scanner (Radiology Dept.)','lecture_podium':'Lecture Podium (Lecture Hall)','helipad_beacon':'Helipad Beacon (Helipad)'}
for n in names:
    w(f'{A}/blockstates/{n}.json',{"variants":{"":{"model":f"hospimc:block/{n}"}}})
    w(f'{A}/models/block/{n}.json',{"parent":"minecraft:block/cube_column","textures":{"end":f"hospimc:block/{n}_top","side":f"hospimc:block/{n}_side"}})
    w(f'{A}/items/{n}.json',{"model":{"type":"minecraft:model","model":f"hospimc:block/{n}"}})
    w(f'{D}/loot_table/blocks/{n}.json',{"type":"minecraft:block","pools":[{"condition":{"type":"minecraft:survives_explosion"},"entries":[{"type":"minecraft:item","name":f"hospimc:{n}"}],"rolls":1}],"random_sequence":f"hospimc:blocks/{n}"})
lp=A+'/lang/en_us.json'; lang=json.load(open(lp))
for n,v in names.items(): lang[f'block.hospimc.{n}']=v
lang['block.hospimc.iv_pole']='IV Drip'
json.dump(lang,open(lp,'w'),indent=2,ensure_ascii=False)
print('ok')
