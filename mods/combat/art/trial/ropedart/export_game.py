"""Pack #1183 stance2 (1cef5472a), including the shared endpoints, in milliblocks.

From the checkout root pass the path to the exported stance2 directory. Keep
the complete links alongside this tool. Playable clips use contact and
follow-up times, with the server choosing live pin and release intervals.
"""
import json
import math
import struct
import sys
from pathlib import Path

def retreat(points, i, x, y):
    """Remove travel only during each boot's swing, then refit the bent leg."""
    for j in (10, 17):
        u = min(1, max(0, (i-(108 if j == 10 else 90))/18))
        t = u*u*(3-2*u)
        a,b,c = points[j]
        target = (a+x-.32*(1-t), b+y+4.75-.75*t, c)
        hip = points[j-3]
        lengths = [math.dist(points[k], points[k+1]) for k in range(j-3,j)]

        def fit(k, parent, length):
            p,q = points[parent],points[k]
            scale = length/math.dist(p,q)
            points[k] = tuple(v+(w-v)*scale for v,w in zip(p,q))

        for _ in range(24):
            points[j] = target
            for k in range(j-1,j-4,-1):
                fit(k,k+1,lengths[k-j+3])
            points[j-3] = hip
            for k in range(j-2,j+1):
                fit(k,k-1,lengths[k-j+2])
            if math.dist(points[j],target)<.0001:
                break


root = Path(sys.argv[1])
links = json.loads((root/'links.json').read_text())
if links != json.loads(Path(__file__).with_name('stance-links.json').read_text()):
    raise ValueError("Unexpected move links. Review contact and transition changes before packing.")
names = 'hips chest waist head arm.r elbow.r wrist.r leg.r knee.r ankle.r toe.r arm.l elbow.l wrist.l leg.l knee.l ankle.l toe.l tip'.split()
with Path('testbed/src/main/resources/dart.bin').open('wb') as out:
    for name in 'Short Long SwitchOut SwitchIn Stab Behind Vault Pull Ledge Manual'.split():
        frames = json.loads((root/name/'frames.json').read_text())
        assert len(frames) == links[name]['end']*3 + 1
        out.write(struct.pack('>H', len(frames)))
        link = links[name]
        contacts = link['contacts']
        out.write(bytes([link['follow_up'], len(contacts), *contacts]))
        for i, frame in enumerate(frames):
            tracks = frame['tracks']
            points = [tracks[k][:3] for k in names] + frame['rope']
            x,y,z = tracks['hips'][:3]
            if name in ('Short','Long','SwitchIn','Pull'):
                x = y = 0
            if name == 'Manual' and i >= 90:
                # Keep the landing fixed. The two retreating steps are in place
                # because a switch cannot move the player's collision box.
                u = min(1, (i-90)/36)
                x,y = .32*(1-u*u*(3-2*u)), -4.75+.75*u*u*(3-2*u)
            floor = 0
            if name in ('Stab','Behind','Vault','Ledge','Manual'):
                floor = max(0,z-.66)
            if name == 'Manual' and i >= 90:
                retreat(points,i,x,y)
            for a,b,c in points:
                out.write(struct.pack('>hhh', *(round(v*1000) for v in (a-x,c-floor,y-b))))
            # Preserve the unsuppressed root for the comparison camera.
            out.write(struct.pack('>hhh', *(round(v*1000) for v in
                       (tracks['hips'][0], tracks['hips'][2], -tracks['hips'][1]))))
            for k in ('head','chest','hips','toe.r','toe.l'):
                w,a,b,c = tracks[k][3:]
                out.write(struct.pack('>hhhh', *(round(v*30000) for v in (a,c,-b,w))))
