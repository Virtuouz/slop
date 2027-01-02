"""Run from checkout root after baking polish. Distances are independent jobs."""
import json
import math
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
from time import monotonic

MAIN = Path(__file__).resolve().parents[2]
OUT = Path('build/review/reach')
SOURCE = OUT.parent/'polish'
ROUTES = 'none forward back left right mixed'.split()
KEYS = {r: json.loads((SOURCE/r/'marks.json').read_text())['keys'] for r in ROUTES}
BAL = json.loads((MAIN/'balance.json').read_text())
BLOWS = ('sweep', 'cross', 'slam')
ART = json.loads((MAIN/'main.gltf').read_text())['extras']['slop_support']
HEAD, SHAFT = ART['strike']['head'], ART['solid']['haft']
HZ = 48
WINDOWS = [(44,56), (124,134), (244,256)]  # sixths of a tick
DRAG = .91*.6
WALK = .98*.23**2/(1-DRAG)
SLIDE = (1+DRAG*sum(.91**n for n in range(10)))*(1-DRAG)+DRAG*.91**10
EPS = 1/64


def load(route):
    rows = [s['tracks'] for s in json.loads((SOURCE/route/'world.json').read_text())]
    def sample(f):
        j, u = divmod(f, HZ//4)
        a, b = rows[j], rows[min(j+1,224)]
        def interp(k):
            return [x+(y-x)*u*4/HZ for x,y in zip(a[k], b[k])]
        x,y,_ = interp('root')[:3]
        ox,oy,z,w,i,j,k = interp('hammer')
        n = 2/(w*w+i*i+j*j+k*k)
        axis = complex(n*(i*j-w*k), 1-n*(i*i+k*k)), n*(w*i+j*k)
        along = complex(n*(i*k+w*j), n*(j*k-w*i)), 1-n*(i*i+j*j)
        def shape(spec, direction):
            l,h = sorted(p[1] if spec is HEAD else p[2] for p in (spec['start'],spec['end']))
            s = spec['start'][2] if spec is HEAD else 0
            off = complex(ox-x,oy-y)+s*along[0]
            return off+l*direction[0], z+s*along[1]+l*direction[1], (h-l)*direction[0], (h-l)*direction[1], spec['radius']
        return complex(x,y), shape(HEAD,axis), shape(SHAFT,along)
    return [sample(f) for f in range(56*HZ+1)]


def gap(shape, rel, rot):
    """Segment vs upright target box, with Sweep.locate's convex slope test."""
    p,z,d,dz,r = shape
    p = rel+p*rot
    d *= rot
    x,y,dx,dy = p.real,p.imag,d.real,d.imag
    lo,hi = 0.,1.
    for _ in range(14):
        u = (lo+hi)*.5
        a,b,c = x+dx*u,y+dy*u,z+dz*u
        a = a-.3 if a>.3 else a+.3 if a<-.3 else 0
        b = b-.3 if b>.3 else b+.3 if b<-.3 else 0
        c = c-1.8 if c>1.8 else c if c<0 else 0
        if a*dx+b*dy+c*dz>0:
            hi=u
        else:
            lo=u
    v = complex(a,b)/rot
    side = 'U' if abs(c)>max(abs(v.real),abs(v.imag)) else 'B' if abs(v.real)>abs(v.imag) else 'C' if v.imag<0 else 'F'
    return math.sqrt(a*a+b*b+c*c)-r-EPS,side


def bands(track):
    def edge(start,end):
        for _ in range(15):
            mid = (start+end)*.5
            if min(gap(frame[1],mid*1j,1)[0] for frame in frames)<=0:
                start=mid
            else:
                end=mid
        return start
    result=[]
    for a,b in WINDOWS:
        frames=track[a*HZ//6:b*HZ//6]
        result.append((edge(2.3,0),edge(2.3,5)))
    return result

def face(ray):
    return 1j*ray/abs(ray)


def run(distance, route, mode, rule, record=False):
    data=TRACKS[route]
    p,e,v=0j,-1j*distance,0j
    results=[]
    frames=[]
    bearing=1+0j
    prev=data[0][0]
    for i,(start,stop) in enumerate(zip([0,13,29],[13,29,56])):
        a,b=(k*HZ//6 for k in WINDOWS[i])
        key=KEYS[route][i]
        travel=face(e-p)
        inner,outer=BANDS[i]
        limit=inner+.10 if rule!='base' else .7
        # Only shorten retreat when the unassisted attack could reach.
        catch=rule=='C' and key=='back' and inner<=abs(e-p)<=outer
        closest=(100,'')
        shaft=100
        hit=None
        first=None
        origin=p
        for f in range(start*HZ,stop*HZ):
            root,head,haft=data[f]
            if rule=='D' and route=='forward' and distance>3.90 and f<16*HZ:
                # Advance ten centimetres of the existing closing step, then
                # absorb that much advance during the follow-through.
                u=min(1,max(0,(f/HZ-2)/6))
                advance=min(.1*u*u*(3-2*u),max(0,1.031+root.imag))
                root-=advance*1j
            move=root-prev
            prev=root
            local=(e-p)/travel
            if move.imag<0:
                floor=min(limit,abs(local))
                cap=math.sqrt(max(0,floor**2-(local.real-move.real)**2))
                move=complex(move.real,max(move.imag,min(0,local.imag+cap)))
            elif catch:
                move=complex(move.real,min(move.imag,max(0,outer-.05-abs(e-p))))
            if abs(e-p-move*travel)>=.7:
                p+=move*travel
            if mode=='walk':
                e+=min(WALK/HZ,max(0,abs(p-e)-.7))*(p-e)/abs(p-e)
            elif mode=='push':
                e+=v/HZ
                if (f+1)%HZ==0:
                    v*=DRAG
                    v=complex(v.real if abs(v.real)>=.003 else 0,v.imag if abs(v.imag)>=.003 else 0)
            if f<=a:
                # Ease from the last facing toward the target during the gather.
                u=min(1,(f-start*HZ)/(a-start*HZ))
                turn=math.atan2((face(e-p)/bearing).imag,(face(e-p)/bearing).real)*u*u*(3-2*u)
                aim=bearing*complex(math.cos(turn),math.sin(turn))
            if a<=f<b and not hit:
                miss=gap(head,p-e,aim)
                closest=min(closest,miss)
                if miss[0]<=0:
                    hit='H'

                if abs(e-p)<inner:
                    shaft=min(shaft,gap(haft,p-e,aim)[0])
                if f==b-1 and not hit and rule in ('B','D') and shaft<=0:
                    hit='S'
                if hit:
                    first=f/HZ
                    if mode=='push':
                        info=BAL[BLOWS[i]]
                        power=.4*info['push']*(.5 if hit=='S' else 1)
                        if 'push_direction' in info:
                            x,y,z=info['push_direction']
                            v=v/2+power*aim*complex(x,-z)/math.hypot(x,y,z)
                        else:
                            v=(v/2+power*(e-p)/abs(e-p))*SLIDE
            if record and f%(HZ//6)==0:
                frames.append([p.real,p.imag,math.atan2(aim.imag,aim.real),e.real,e.imag])
        bearing=aim
        results.append([hit,round(closest[0],5),closest[1],first,round(abs(p-origin),4)])
    return results,frames


def forward_check(cm):
    return all(result[0] for mode in ('still','push','walk')
               for result in run(cm/100,'forward',mode,'D')[0])


def sweep(d):
    return {rule:{mode:{r:run(d,r,mode,rule)[0] for r in ROUTES}
                  for mode in ('still','push','walk')} for rule in ('base','A','B','C','D')}


if __name__=='__main__':
    before=monotonic()
    OUT.mkdir(exist_ok=True,parents=True)
    TRACKS={r:load(r) for r in ROUTES}
    BANDS=bands(TRACKS['none'])
    print(BANDS,flush=True)
    distances=[i/2 for i in range(3,11)]
    with ProcessPoolExecutor(max_workers=8) as pool:
        table=dict(zip(distances,pool.map(sweep,distances)))
        assert all(pool.map(forward_check,range(150,401)))
    (OUT/'results.json').write_text(json.dumps(table))
    print('elapsed',monotonic()-before)
    from report import write
    write(OUT,table,BANDS)
    takes=[]
    for r,d in [(r,2.5) for r in ROUTES]+[('forward',1.5),('forward',4.)]:
        results,poses=run(d,r,'still','D',True)
        takes.append(dict(route=r,source=ROUTES.index(r)*336,distance=d,poses=poses,
                          hits=[x[0] or '-' for x in results]))
    (OUT/'takes.json').write_text(json.dumps(takes))
