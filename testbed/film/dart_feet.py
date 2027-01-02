"""60 Hz stance audit. python3 testbed/film/dart_feet.py OUTPUT BASELINE FILM [FIGHT]"""
import csv
import itertools
import math
from pathlib import Path
from statistics import median
import sys

from dart_motion import load


def ground(a, b):
    return math.dist(a[::2], b[::2])


def bodies(folder, name):
    return [r['body'] for r in load(folder, name) if 'joint10' in r['body']]


def take(name, rows):
    # Same thresholds as motion.py, at exposure frequency. Use world space,
    # including any turns, braking, and the change from standing to walking.
    if not rows:
        return
    flight, speeds, slip = [], [], []
    for foot in ('joint10', 'joint17'):
        positions = [r[foot] for r in rows]
        intervals = [(i, ground(a,b)*60) for i,(a,b) in enumerate(zip(positions,positions[1:]))]
        for moving, group in itertools.groupby(intervals, lambda p:p[1] > 1.5):
            sample = list(group)
            start,end = sample[0][0],sample[-1][0]+1
            distance = ground(positions[start],positions[end])
            if moving:
                if distance > .1:
                    flight.append((start,end,distance))
                    speeds.append(max(v for _,v in sample))
            elif end-start >= 3:
                slip.append(max(ground(positions[start],p) for p in positions[start:end+1]))
    land = [b for a,b,d in flight if b < len(rows)-1]  # A cropped swing has no landing.
    count = max((sum(t<=u<t+60 for u in land) for t in land),default=0)
    cadence = 120*(rows[-1]['cycles']-rows[0]['cycles'])/max(1,len(rows)-1)
    stride = [d for a,b,d in flight if a and b<len(rows)-1]
    path = sum(ground(a['root'],b['root']) for a,b in zip(rows,rows[1:]))
    flat = max((len(list(g)) for flat,g in itertools.groupby(rows,lambda r:abs(r['chest'])<25) if flat),default=0)
    # The velocity gate also counts a braking foot or a carried rider.
    # Audit actual scheduled supports separately, including starts and stops.
    anchors, arrivals = [], []
    for k, foot in enumerate(('joint10','joint17')):
        for locked, frames in itertools.groupby(enumerate(rows),lambda item:item[1].get('support',0)&(1<<k)):
            if not locked:
                continue
            samples=list(frames)
            first,r=samples[0]
            if first:
                arrivals.append(first)
            anchors.append(max(ground(r[foot],item[foot]) for _,item in samples))
    maximum=max((sum(t<=u<t+60 for u in arrivals) for t in arrivals),default=0)
    values = [len(rows),path,cadence,count,median(stride) if stride else 0,
              max(speeds,default=0), max(slip,default=-1),rows[0]['chest'],rows[-1]['chest'],flat/3,maximum,max(anchors,default=-1)]
    yield [name,*[round(x,4) for x in values]]


def main(out,baseline,folder,*fight):
    with (out/'draw.csv').open('w') as f:
        writer=csv.writer(f)
        writer.writerow(['source','clip','frames','median_us','p95_us'])
        for tag,d in [('base',baseline),('updated',folder)]:
            for n in ('Short','Long','Stab'):
                ns=sorted(r['body']['drawNs']/1000 for r in load(d,'smooth'+n) if 'drawNs' in r['body'])
                writer.writerow([tag,n,len(ns),median(ns),ns[int(.95*len(ns))]])
    with (out/'feet.csv').open('w') as f:
        writer=csv.writer(f)
        writer.writerow(['take','frames','travel','gait_per_s','max_landings_60','median_stride',
                         'max_foot_speed','max_plant_drift','entry','exit','flat_ticks','scheduled_60','anchor_slip'])
        gait=bodies(fight[0] if fight else folder,'gait')
        for name,lo,hi in [('guard',3,20),('walk',31,61),('strafe',91,117),
                           ('out',140,161),('extended',163,170),('back',178,208),('sprint',239,276)]:
            writer.writerows(take(name,gait[3*lo:3*hi]))
        for n in ['Short','Long','Stab']:
            rows=bodies(fight[0] if fight and n=='Short' else folder,'smooth'+n)
            writer.writerows(take(n,rows))
            for i in range(1,6):
                writer.writerows(take(n+str(i),[r for r in rows if r['blow']==i]))
        for d in fight:
            for path in sorted(d.glob('*/trace.jsonl')):
                name=path.parent.name
                rows=bodies(d,name)
                if name.startswith("third_"):
                    rows=rows[:108]  # Omit the stand reset between takes.
                writer.writerows(take(name,rows))
                if name=='manual':
                    writer.writerows(take('manual cut',[r for r in rows if r['manual']]))
                if name=='fight-third':
                    for i,((clip,blow),part) in enumerate(itertools.groupby(rows,lambda b:(b['clip'],b['blow']))):
                        if blow:
                            writer.writerows(take(f'{i}-{clip}-{blow}',list(part)))


if __name__=='__main__':
    main(*map(Path,sys.argv[1:]))
