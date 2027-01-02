"""Compare trial traces (whole thirds) with wide/world.json (quarter ticks)."""
import csv
import json
import math
import statistics
import sys
from pathlib import Path


def knee(h, k, a):
    x,y,z=math.dist(h,k),math.dist(k,a),math.dist(h,a)
    return math.degrees(math.acos(max(-1,min(1,(x*x+y*y-z*z)/(2*x*y)))))


def frames(folder):
    for line in (folder/'trace.jsonl').read_text().splitlines():
        r=json.loads(line)
        for _ in range(r.get('pictures',0)):
            yield r


def game(r):
    b=r['body']
    def joint(i):
        return b['joint'+str(i)]
    return dict(hip=joint(0)[1]-b['root'][1],gap=math.dist(joint(9),joint(16)),
                knees=[knee(joint(i),joint(i+1),joint(i+2)) for i in (7,14)],
                feet=[joint(9),joint(16)],support=b['support'],cycles=b['cycles'],
                chest=b['chest'],root=b['root'],angle=r['look'])


def source(folder):
    for r in json.loads((folder/'world.json').read_text()):
        t=r['tracks']
        def point(k):
            x,y,z=t[k][:3]
            return [x,z,-y]
        yield dict(hip=point('hips')[1],gap=math.dist(point('ankle.r'),point('ankle.l')),
                   knees=[knee(*[point(k+'.'+side)for k in ('leg','knee','ankle')])for side in 'rl'])


def travel(name, samples):
    # Use steady portions only. The short comparison takes include acceleration.
    regions = {
        "shoulderWide": (("walk", 25, 42), ("side", 65, 73),
                         ("pivot", 88, 116), ("steps", 128, 194)),
        "speeds": (("sprint", 18, 37), ("sneak", 70, 105)),
    }
    for label, start, end in regions.get(name, ()):
        rows = samples[start*3:end*3+1]
        if len(rows)<2:
            continue
        a,b = rows[0],rows[-1]
        seconds = (len(rows)-1)/60
        distance = math.dist(a["root"][::2], b["root"][::2])
        steps = (b["cycles"]-a["cycles"])*2
        slips, knees = [], []
        for foot in range(2):
            lock = None
            for row in rows:
                if row["support"] & (1 << foot):
                    p = row["feet"][foot]
                    lock = lock or p
                    slips.append(math.dist(p,lock))
                    knees.append(row["knees"][foot])
                else:
                    lock = None
        print(label, "blocks/s %.3f steps/s %.3f length %.3f" %
              (distance/seconds, steps/seconds, distance/steps if steps else 0),
              "support samples",len(slips),
              "max slip %.5f" % max(slips,default=0),
              "knee %.1f..%.1f" % (min(knees,default=0),max(knees,default=0)))


def contacts(rows, reference):
    source = json.loads((reference / 'Short' / 'world.json').read_text())
    for r in rows:
        b = r.get('body', {})
        if not b.get('blow') or b['partial'] != 0:
            continue
        tick = (13, 18, 25, 29, 37)[b['blow'] - 1]
        if b['time'] != tick:
            continue
        x, y, z = source[4*tick]['tracks']['tip'][:3]
        tip = [v-u for v,u in zip(b['tip'], b['root'])]
        print("server",tick,"picture", b['sample'],
              "tip error %.5f" % math.dist(tip,[x,z,-y]))


def steps(samples):
    # West-facing stairs rise a half block per half block. The next two
    # rises are the slab and its exit, at x = -6 and -9 respectively.
    errors = []
    for row in samples[3*128:3*194]:
        for k,(x,y,z) in enumerate(row['feet']):
            if row['support'] & (1 << k):
                half = min(6,max(0,math.ceil((-x-1)*2)))
                top = -60 + .5*(half + (x < -6) + (x < -9))
                errors.append(abs(y-.0732421875-top))
    print("stair and slab support",len(errors),"maximum sole error",round(max(errors),5))


def report(out,reference,*runs):
    out.mkdir(exist_ok=True,parents=True)
    summary=[]
    for d in runs:
        for folder in sorted(d.iterdir()):
            if not (folder/'trace.jsonl').exists():continue
            rows=list(frames(folder))
            name=folder.name
            if name.startswith('cost'):
                for count in sorted(set(r['bodies']for r in rows)):
                    us=sorted(r['drawTotal']/1000 for r in rows if r['bodies']==count)
                    print(name,count,len(us),statistics.median(us),us[int(.95*len(us))])
                continue
            a=[game(r) for r in rows if 'joint9' in r.get('body',{})]
            print(name,len(a),'of',len(rows))
            if not a:continue
            (out/(name+'.json')).write_text(json.dumps(a))
            for k in ('Dart','Sword'):
                if name=='wide'+k:
                    ref=list(source(reference/k))
                    for i,label in enumerate(['forward','side','back']):
                        for origin,j,hz in [('game',a,3),('Blender',ref,4)]:
                            v=j[40*i*hz:40*(i+1)*hz]
                            stand=v[4*hz]
                            mid=v[16*hz:24*hz]
                            summary.append([k,label,origin,stand['gap'],stand['hip'],*stand['knees'],
                                min(x['hip'] for x in mid),max(x['hip']for x in mid),
                                max(x['hip']for x in v[10*hz:20*hz])-stand['hip'],
                                max(x['hip']for x in v[22*hz:35*hz])-v[-1]['hip'],
                                min(max(x['knees']) for x in mid),v[-1]['gap']])
            if name == 'rows':
                for i,weapon in enumerate(['Long','Dagger','Knight','Staff','Hammer','Scythe']):
                    r=a[(9+17*i)*3]
                    print(weapon, 'gap %.4f hip %.4f knee %.1f chest %.1f' %
                          (r['gap'],r['hip'],r['knees'][0],r['chest']))
                continue
            travel(name,a)
            if name == 'shoulderWide':
                steps(a)
            if name == 'attackWide':
                contacts(rows,reference)
                # Footwork's two planted idle targets give way to the authored steps.
                continue
            locked=[None,None]
            slips=[]
            for r in a:
                for k in range(2):
                    if r['support'] & (1<<k):
                        if locked[k] is None:locked[k]=r['feet'][k]
                        slips.append(math.dist(locked[k],r['feet'][k]))
                    else:locked[k]=None
            print('guard',round(a[0]['gap'],3),round(a[0]['hip'],3),round(a[0]['knees'][0],1),
                  'max steps/s',round(max((b['cycles']-x['cycles']for x,b in zip(a,a[3:])),default=0)*40,3),
                  'slide',round(max(slips,default=0),4),'travel',a[-1]['root'])
    if not summary:
        return
    with (out/'comparison.csv').open('w') as stream:
        w=csv.writer(stream)
        w.writerow('weapon direction source gap hip kneeR kneeL movingMin movingMax rise drop straighterKnee endGap'.split())
        for row in summary:w.writerow(row[:3]+[round(v,4)for v in row[3:]])


if __name__=='__main__':
    report(*map(Path,sys.argv[1:]))
