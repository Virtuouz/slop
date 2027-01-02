"""Quarter tick source for the importer and the common stage."""
import sys,json,math
from pathlib import Path
here=Path(__file__).resolve().parent
sys.path[:0]=[str(here),str(Path('../../library').resolve()),str(here.parents[1])]
import pike as p
from mathutils import Vector,Quaternion

game=here/'game'
hits={'main':[5,11,19,25,34],'forward':[8.5],'back':[6],'set':[12,20.5],
      'left':[5],'right':[5],'jump':[8.5],'sprint':[8.5],'sprint_jump':[8.5],'special':[21]}

def draw(n,t):
    air=n in ('jump','sprint_jump')
    base={'jump':'Forward','sprint':'Forward','sprint_jump':'Forward',
          'left':'Thrust','right':'Thrust','special':'Thrust'}.get(n,n.title())
    u=max(0,t-16) if n=='special' else t
    a=p.pose(base,u)
    if n in ('left','right'):
        # The lead steps across the line, then the trailing boot gathers.
        sign=1 if n=='left' else -1
        for k,v in a.items():
            v[0]+=sign*.32*p.ease(t/14)
        for side in 'lr':
            foot,q=p.feet(base,t,side)
            foot.x+=sign*.32*p.ease((t-1)/5 if side=='l' else (t-8)/6)
            a['ankle.'+side]=p.track(foot,q)
            a['toe.'+side]=p.track(foot+q@p.xyz(0,2*p.P,-p.LOW[2]),q)
            a['leg.'+side],a['knee.'+side]=p.M.hinge(p.M.socket(a['hips'],side),foot,q@p.xyz(0,1,0),*p.LOW[:2],t,'leg.'+side)
    if n=='special' and t<16:
        angle=math.tau*t/16
        arc=math.sin(angle/2)**2
        pivot=Vector(a['palm.r'][:3])
        q=Quaternion((1,0,0),.12*math.sin(angle)*arc) @ Quaternion((0,0,1),.16*arc)
        for k in ('tip','butt','centre','palm.l','wrist.l'):
            v=a[k]
            a[k]=p.track(pivot+q@(Vector(v[:3])-pivot),q@Quaternion(v[3:]))
        shoulder=Vector(a['arm.l'][:3])
        palm=Vector(a['palm.l'][:3])
        guide=p.xyz(0,1,-.5).rotation_difference(palm-shoulder)@Vector((1.6,.5,-1))
        arm,elbow=p.M.hinge(shoulder,palm,guide,p.P*math.sqrt(17),5*p.P+.096,t,'arm.l')
        a['arm.l']=p.track(shoulder,p.rot(arm)@Quaternion((0,1,0),.24497866))
        a['elbow.l']=elbow
        a['wrist.l']=p.track(palm+p.rot(elbow)@p.Z*.096,p.rot(elbow))
    if air:
        # Rotate the whole striking frame about the shoulder line.
        angle=(.49 if n=='jump' else .32)*math.sin(math.pi*min(1,t/16))**2
        q=Quaternion((1,0,0),angle)
        pivot=Vector(a['chest'][:3])
        for k,v in a.items():
            if k.split('.')[0] in ('arm','elbow','palm','wrist','butt','centre','tip','chest'):
                a[k]=p.track(pivot+q@(Vector(v[:3])-pivot),q@Quaternion(v[3:]))
    return a

def export():
    moves=[]
    for n,ts in hits.items():
        end={'left':14,'right':14,'special':30}.get(n,p.body.get(n.title(),p.body['Forward'])[-1][0])
        rows=[]
        for i in range(end*4+1):
            t=i/4
            a=draw(n,t)
            rows.append(dict(tick=t,tracks=a))
        (game/(n+'.world.json')).write_text(json.dumps(rows,separators=(',',':')))
        windows=[]
        for t in ts:
            butt=n=='main' and t==25
            windows.append(dict(start=5 if n=='set' and t==12 else t-1,end=t+1,contact=t,
                line=['butt','palm.r'] if butt else ['palm.l','tip'],radius=.115,
                damage=1.7 if n=='special' else 1,stagger='medium'))
        moves.append(dict(name=n,input=n,ticks=dict(end=end,firstHit=ts[0],lastHit=ts[-1]),windows=windows))
    (game/'moves.json').write_text(json.dumps(dict(ticksPerSecond=20,samplesPerTick=4,axes=['left','back','up'],quaternion='wxyz',moves=moves),indent=2))

if sys.argv[-1]=='export':
    export()