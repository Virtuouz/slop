"""Pack #1183 wide/world.json. Game axes are right, up, forward."""
import json
from pathlib import Path
import struct
import sys

root = Path(sys.argv[1])
keys = 'hips chest head arm.r elbow.r wrist.r leg.r knee.r ankle.r arm.l elbow.l wrist.l leg.l knee.l ankle.l tip'.split()
with Path('testbed/src/main/resources/guards.bin').open('wb') as out:
    for name in 'Dart Dagger Sword Knight Staff Hammer Scythe Short'.split():
        frames = json.loads((root/name/'world.json').read_text())
        if name != 'Short':
            frames = frames[:1]
        assert len(frames) == (185 if name == 'Short' else 1)
        for frame in frames:
            t = frame['tracks']
            for key in keys:
                x,y,z = t[key][:3]
                out.write(struct.pack('>fff',x,z,-y))
            for key in ('head','chest','hips','ankle.r','ankle.l'):
                w,x,y,z = t[key][3:]
                out.write(struct.pack('>ffff',x,z,-y,w))
