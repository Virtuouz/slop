"""Pack staff clips in game axes. Run from the repository root with a clip JSON file."""
import json, struct, sys
clips = json.load(open(sys.argv[1]))['clips']
with open('mods/magic/src/client/resources/staff.bin','wb') as out:
 for name,c in clips.items():
    if name=='chain': continue
    out.write(struct.pack('>H',len(name))+name.encode()+struct.pack('>H',len(c['legs'])))
    for l,u in zip(c['legs'],c['upper']):
        pose={**l,**u}
        keys=['hips','chest','waist','head']
        for side in 'rl':
            keys.extend(k+'.'+side for k in ('arm','elbow','wrist','leg','knee','ankle','sole'))
        keys.extend(['Palm','Gem','Staff','tip'])
        for key in keys:
            x,y,z,*_=pose[key]
            out.write(struct.pack('>fff',x,z,-y))
        for key in ['head','chest','hips','ankle.r','ankle.l','Staff']:
            w,x,y,z=pose[key][3:]
            out.write(struct.pack('>ffff',x,z,-y,w))
