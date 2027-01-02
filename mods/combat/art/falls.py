"""Pack #1228 quarter ticks into signed fixed point. Run with the falls1 directory."""
import gzip
import json
import math
import struct
import sys
from pathlib import Path

output = Path(__file__).parents[1] / 'src/client/resources/assets/slop_combat/falls.gz'
output.parent.mkdir(parents=True, exist_ok=True)
data = bytearray()
for name in 'back front sweep thrown hammer paired zombie skeleton through roll-back roll-left roll-right roll-run'.split():
    frames = json.loads((Path(sys.argv[1]) / name / 'world.json').read_text())
    data.extend(struct.pack('>H', len(frames)))
    previous = {}
    for i, frame in enumerate(frames):
        assert frame['tick'] == i / 4
        tracks = frame['tracks']
        x, y = tracks['hips'][:2]
        # Model pixels use left, down, back. The entity already carries hip travel.
        values = []
        for joint in 'chest head arm.l elbow.l wrist.l leg.l knee.l ankle.l arm.r elbow.r wrist.r leg.r knee.r ankle.r'.split():
            a,b,c,w,u,v,r = tracks[joint]
            values.extend((a-x,-c,b-y))
            if joint in ('head','chest'):
                q = (u, -r, v, w)
                # Consecutive frames must use the same quaternion hemisphere.
                if sum(a*b for a, b in zip(previous.get(joint, q), q)) < 0:
                    q = tuple(-a for a in q)
                previous[joint] = q
                values.extend(q)
        # Preserve arm roll near full extension. A straight limb has no unique IK plane.
        for side in ('l','r'):
            key='arm.'+side
            w,u,v,r=tracks[key][3:]
            q=(u,-r,v,w)
            if sum(a*b for a,b in zip(previous.get(key,q),q))<0:
                q=tuple(-a for a in q)
            previous[key]=q
            values.extend(q)
            a,b,c,d=tracks['elbow.'+side][3:]
            dot=w*a+u*b+v*c+r*d
            hinge=w*b-u*a-v*d+r*c
            values.append(2*math.atan2(hinge if dot>=0 else -hinge,abs(dot)))
        data.extend(struct.pack('>60h', *(round(n*8192) for n in values)))
output.write_bytes(gzip.compress(data,mtime=0))
