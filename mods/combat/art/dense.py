"""Attach an approved quarter-tick Blender take without modifying gameplay tracks."""
import argparse
import base64
import gzip
import json
import math
import struct
from pathlib import Path


def positions(doc):
    animation = doc['animations'][0]
    channel = next(c for c in animation['channels'] if c['target']['path']=='translation'
                   and doc['nodes'][c['target']['node']]['name']=='hips')
    index = animation['samplers'][channel['sampler']]['output']
    acc = doc['accessors'][index]
    view = doc['bufferViews'][acc['bufferView']]
    raw = base64.b64decode(doc['buffers'][view['buffer']]['uri'].split(',')[1])
    return struct.unpack_from('<3f',raw,view.get('byteOffset',0)+acc.get('byteOffset',0))


def mix(a,b,u):
    sign = -1 if sum(x*y for x,y in zip(a[3:],b[3:]))<0 else 1
    q = [x+(sign*y-x)*u for x,y in zip(a[3:],b[3:])]
    return [x+(y-x)*u for x,y in zip(a[:3],b[:3])] + [v/math.hypot(*q) for v in q]


def export(clip, world, start=0, rate=1, exit_at=None, tail=None):
    doc = json.loads(clip.read_text())
    root = doc['extras']['slop_support']['root']
    rows = [r['tracks'] for r in json.loads(world.read_text())]
    if tail:
        rows = rows[:round(exit_at*4)+1]+[r['tracks'] for r in json.loads(tail.read_text())]
        exit_at = None
    names = ['hips','waist','chest','head']
    for side in ['r','l']:
        names += [k+'.'+side for k in ['arm','elbow','wrist','leg','knee','ankle','toe']]
    names.append('hammer' if 'hammer' in rows[0] else 'butt')
    def frame(t):
        v = (t+start)*rate*4
        if v>len(rows)-1+.001:
            raise ValueError((clip,t,v,len(rows)))
        i = min(int(v),len(rows)-1)
        return [mix(rows[i][k],rows[min(i+1,len(rows)-1)][k],v-i) for k in names]
    def xyz(p):
        return [p[0],p[2],-p[1]]
    first = frame(0)
    origin = [x-y*.9375 for x,y in zip(xyz(first[0]),positions(doc))]
    def model(pose,origin,travel):
        for k,p in enumerate(pose):
            pos = [x-y-z for x,y,z in zip(xyz(p),origin,travel)]
            w,x,y,z = p[3:]
            q = [x,-z,y,w]
            if k==len(names)-1:
                q = [(w+x)/math.sqrt(2),(y-z)/math.sqrt(2),(z+y)/math.sqrt(2),(w-x)/math.sqrt(2)]
            yield pos+q

    # A split can start mid-turn. Its optional return targets the whole take's guard.
    guard_pose = frame(-start)
    guard_origin = xyz(guard_pose[0]) if start else origin
    guard = list(model(guard_pose,[guard_origin[0],origin[1],guard_origin[2]],[0,0,0]))
    output = bytearray()
    end = root[-1][0]
    j = 0
    for i in range(round(end*4)+1):
        t = i/4
        while j+2<len(root) and root[j+1][0]<t:
            j += 1
        a,b = root[j:j+2]
        travel = mix(a[1:],b[1:],(t-a[0])/(b[0]-a[0]))[:3]
        recovery = exit_at is not None and t>exit_at
        pose = frame(exit_at if recovery else t)
        for k,v in enumerate(model(pose,origin,travel)):
            if recovery:
                u = (t-exit_at)/(end-exit_at)
                v = mix(v,guard[k],u*u*(3-2*u))
            output.extend(struct.pack('>7f',*v))
        output.extend(struct.pack('>3f',*travel))
    doc['extras']['slop_joints'] = base64.b64encode(gzip.compress(output,mtime=0)).decode()
    clip.write_text(json.dumps(doc,separators=(',',':'))+'\n')


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('clip',type=Path)
    parser.add_argument('world',type=Path)
    parser.add_argument('--start',type=float,default=0)
    parser.add_argument('--rate',type=float,default=1)
    parser.add_argument('--exit-at',type=float)
    parser.add_argument('--tail',type=Path)
    export(**vars(parser.parse_args()))
