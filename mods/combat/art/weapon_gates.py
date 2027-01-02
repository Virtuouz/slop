"""Resample measured joint positions at 80 Hz. Derive axial turns from the two sockets."""
from pathlib import Path
import math, json, subprocess, sys

root = Path(__file__).resolve().parent
gate = Path(sys.argv[1])


def midpoint(a, b):
    return [(x+y)/2 for x,y in zip(a,b)]


def pose(row):
    b = {k: [v[0], -v[2], v[1]] for k,v in row['body'].items() if isinstance(row['body'][k],list) and len(row['body'][k])==3}
    def across(k):
        a, c = b['right_'+k], b['left_'+k]
        angle = math.atan2(c[1]-a[1],c[0]-a[0])/2
        return [math.cos(angle),0,0,math.sin(angle)]
    # For joints without a rotation, Identity leaves only positional checks on those tracks.
    out = dict(chest=b['neck']+row['body'].get('neck_rotation',across('shoulder')), hips=midpoint(b['right_hip'],b['left_hip'])+across('hip'))
    for n,k in [('head','crown'),('blade','right_grip'),('tip','right_tip')]:
        out[n] = b[k]+row['body'].get(('right_grip' if n=='tip' else k)+'_rotation',[1,0,0,0])
    for s in ('right','left'):
        for n,k in [('arm','shoulder'),('elbow','elbow'),('wrist','fist'),('leg','hip'),('knee','knee')]:
            out[n+'.'+s[0]] = b[s+'_'+k]+row['body'].get(s+'_'+k+'_rotation',[1,0,0,0])
        out['toe.'+s[0]] = midpoint(b[s+'_sole0'],b[s+'_sole1'])+row['body'][s+'_knee_rotation']
    return out


def interpolate(a,b,u):
    out = {}
    for k,v in a.items():
        w=b[k]
        if sum(x*y for x,y in zip(v[3:],w[3:]))<0: w=w[:3]+[-x for x in w[3:]]
        p=[x+(y-x)*u for x,y in zip(v,w)]
        out[k]=p[:3]+[x/math.hypot(*p[3:]) for x in p[3:]]
    return out


import argparse,bisect,csv,collections
sys.path.insert(0,str(gate))
import shake,tremble
parser=argparse.ArgumentParser()
parser.add_argument("gate")
parser.add_argument("--picture",action="store_true")
parser.add_argument("--faults",action="store_true")
parser.add_argument("folders",nargs="*")
args=parser.parse_intermixed_args()

def limits(j):
    return (25,8) if j.split('.')[0] in shake.BODY else (60,15)
def dist(a,b):
    dot=sum(v*w for v,w in zip(a[3:],b[3:]))
    return math.dist(a[:3],b[:3])*1000,math.degrees(2*math.acos(min(1,abs(dot))))
def report(log,t,j,why,mm,deg):
    m,d=limits(j)
    if mm>m or deg>d:log.append((round(t,5),j,why,round(mm,2),round(deg,2)))

def inspect(rows):
    # Real timestamps, presentation times and transforms, before any resampling.
    errors=[];kept=[];holds=0
    for i,(t,p,joints) in enumerate(rows):
        if not kept or p>kept[-1][1]+.0001:
            kept.append((t,p,joints))
        else:
            holds+=1
            for j,x in joints.items():
                report(errors,t,j,'hold',*dist(kept[-1][2][j],x))
    # At the edges compare displacement with the moving side's velocity,
    # integrated over the amount of time actually played. No speed continuity
    # is required across contact. Also check sub-frame holds and the catch-up.
    for i in range(1,len(rows)-2):
        a,b,c,d=rows[i-1:i+3]
        def rate(x,y):return (y[1]-x[1])/max(.00001,y[0]-x[0])
        v,u,w=rate(a,b),rate(b,c),rate(c,d)
        if u<=.001:continue
        entering=u<.995 and v>=.995 and w<.995
        leaving=v<=.001 or (v<.995 and u>v and i>=2 and rate(rows[i-2],a)>v)
        if not (entering or leaving):continue
        x,y=(a,b) if entering else (c,d)
        if y[1]-x[1]<.0001:continue
        scale=(c[1]-b[1])/(y[1]-x[1])
        # Extrapolate from the moving side only. Account for acceleration
        # on a curved stroke using three samples at their actual spacings.
        prev=rows[i-2] if entering and i>=2 else rows[i+3] if not entering and i+3<len(rows) else None
        for j in b[2]:
            # Compare velocity vectors and angular distances with the neighbouring
            # moving interval. Rotation reversals are also checked by shake.
            predicted=[scale*(y[2][j][k]-x[2][j][k]) for k in range(3)]
            if prev and abs(prev[1]-x[1])>.0001 and abs(prev[1]-y[1])>.0001:
                h=c[1]-b[1]
                delta=(c[1]+b[1]-x[1]-y[1])
                for k in range(3):
                    v1=(y[2][j][k]-x[2][j][k])/(y[1]-x[1])
                    v2=(prev[2][j][k]-x[2][j][k])/(prev[1]-x[1])
                    predicted[k]+=h*delta*(v2-v1)/(prev[1]-y[1])
            mm=1000*math.hypot(*[c[2][j][k]-b[2][j][k]-predicted[k] for k in range(3)])
            deg=abs(dist(b[2][j],c[2][j])[1]-scale*dist(x[2][j],y[2][j])[1])
            report(errors,c[0],j,'entry' if entering else 'release',mm,deg)
    return kept,holds,errors

if args.faults:
    for fault in ('clean','hold','release'):
        test=[]
        for i,t in enumerate([0,.25,.5,.75,1,1.25,1.5,1.75,2]):
            p=t if t<=.5 else max(.5,t-.75)
            x=.2*p+(.04 if (fault,i) in [('hold',4),('release',6)] else 0)
            test.append((t,p,{'knee.r':[x,0,0,1,0,0,0]}))
        found=inspect(test)[2]; print(fault,found)
        assert (not found if fault=='clean' else any(r[2]==fault and r[3]>=40 for r in found))
    sys.exit()

def windows(weapon,n):
    return [(n,0,math.inf)]

def analyse(folder):
    weapon=folder.name
    label=('before-' if folder.parent!=root else '')+weapon
    output=root/('picture' if args.picture else 'realtime')/label
    output.mkdir(parents=True,exist_ok=True)
    files=[]
    errors=open(output/'events.csv','w');ev=csv.writer(errors)
    ev.writerow(['take','window','real_tick','joint','check','mm','deg'])
    for n in sorted(p.name for p in folder.iterdir() if p.is_dir() and p.name!='own'):
        f=folder/n/'trace.jsonl'
        if not f.exists():continue
        rows=[];last=None
        for r in map(json.loads,f.open()):
            if 'right_tip' not in r.get('body',{}) or 'right_sole0' not in r['body']:continue
            t=r['t'];p=t
            if args.picture:
                if 'pictureDelay' in r:p-=r['pictureDelay']
                elif last is not None and 'pictureDelay' not in last:
                    p=rows[-1][1]+t-last['t']
                    if r.get('pictureKind','RUNS')=='RUNS' and last.get('pictureKind','RUNS')=='RUNS' and r.get('pictureTick',0)>0 and r.get('pictureTick')==last.get('pictureTick') and r.get('pictureNode')==last.get('pictureNode'):p=rows[-1][1]
            body=pose(r)
            if 'waist' in r['body']:
                b=r['body'];v=b['waist']
                body['waist']=[v[0],-v[2],v[1]]+b['waist_rotation']
            rows.append((t,p,body));last=r
        if len(rows)<4:
            print(n, 'missing measured joints')
            continue
        kept,holds,bad=inspect(rows)
        for e in bad:ev.writerow([n,'edges',*e])
        pts=[r[1] for r in kept];ts=[r[0] for r in kept]
        world=[];real=[]
        for q in range(math.ceil(pts[0]*4),math.ceil(pts[-1]*4)):
            i=bisect.bisect_right(pts,q/4)-1
            u=(q/4-pts[i])/(pts[i+1]-pts[i])
            real.append(ts[i]+u*(ts[i+1]-ts[i]))
            world.append(dict(tick=q/4,tracks=interpolate(kept[i][2],kept[i+1][2],u)))
        total=0;tr=0
        # Check the complete path before splitting so boundary events are retained.
        for count,_,_,_,ticks,k in shake.check(world):
            if not ticks:continue
            v,q=shake.tracks(world,k);a,b=shake.flips(v,1000),shake.flips(q,math.degrees(2))
            for tick in ticks:
                i=int(tick*4);t=real[i]
                window=next((w for w,l,h in windows(weapon,n) if l<=t<h),'tail')
                ev.writerow([n,window,round(t,4),k,'flip',round(a[i],2),round(b[i],2)])
                total+=1
        for w,l,h in windows(weapon,n):
            cut=[r for r,t in zip(world,real) if l<=t<h]
            if len(cut)<4:continue
            path=output/n/w/'world.json';path.parent.mkdir(parents=True,exist_ok=True)
            path.write_text(json.dumps(cut,separators=(',',':')));files.append(path)
            tr+=bool(tremble.check(cut))
        print(label,n,len(rows),holds,len(bad),total,tr,flush=True)
    errors.close()
    for g in ('shake','tremble','pulse'):
        with open(output/(g+'.txt'),'w')as out:subprocess.run([sys.executable,gate/(g+'.py'),*files],stdout=out)
for folder in args.folders:analyse(Path(folder).resolve())
