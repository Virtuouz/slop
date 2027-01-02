"""Blender 4.3.2. Run from the checkout root."""
import json
import sys
from math import cos, sin, pi, radians, tan
from pathlib import Path

import bpy
from mathutils import Vector, Quaternion

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[1])]
import hammer_rig as rig
import score as s

OUT = Path('build/review/polish').resolve()
MOVES = {'Short':41, 'Long':47, 'SwitchOut':20, 'SwitchIn':22, 'Ledge':44,
         'Stab':38, 'Behind':36, 'Vault':39, 'Pull':30, 'Manual':44, 'chain':238}
RIDES = {'Stab':s.STAB, 'Behind':s.BACK, 'Vault':s.OVER}


def v(x,y,z):
    return Vector((x,-y,z))


def yaw(a):
    return Quaternion((0,0,1),radians(a))


def tilt(a,b):
    return Quaternion((1,0,0),radians(a)) @ Quaternion((0,1,0),radians(b))


def clamp(x):
    return max(0,min(x,1))


def ease(x):
    u = clamp(x)
    return u*u*(3-2*u)


def pulse(t,a,b,c,d):
    return ease((t-a)/(b-a))*ease((d-t)/(d-c))


def sample(keys,t):
    """Monotone Hermite so toe holds stay put even beside a large step."""
    if t <= keys[0][0]:
        return keys[0][1:]
    if t >= keys[-1][0]:
        return keys[-1][1:]
    i = next(i for i,k in enumerate(keys) if k[0] >= t)
    a,b = keys[i-1:i+1]
    h = b[0]-a[0]
    u = (t-a[0])/h

    def slope(i,j):
        if i == 0 or i == len(keys)-1:
            return 0
        p,q,r = keys[i-1:i+2]
        x,y = (q[j]-p[j])/(q[0]-p[0]), (r[j]-q[j])/(r[0]-q[0])
        return 2*x*y/(x+y) if x*y > 0 else 0

    return [a[j]+(b[j]-a[j])*ease(u)+h*u*(1-u)*((1-u)*slope(i-1,j)-u*slope(i,j))
            for j in range(1,len(a))]


def cue(name,t):
    if name=='Manual':
        return cue('Stab',t) if t<30 else (s.TURN,min(12,t-30),v(0,4.75,0))
    if name in RIDES:
        if t<9:
            return s.LONG,t+33,Vector()
        return RIDES[name],t-9,Vector()
    if name!='chain':
        return dict(Short=s.SHORT,Long=s.LONG,SwitchOut=s.OUT,Pull=s.PULL,
                    SwitchIn=s.IN,Ledge=s.LEDGE)[name],t,Vector()
    for start,clip,advance in reversed([(0,s.LONG,0),(24,s.STAB,0),(45,s.TURN,4.75),
            (57,s.SHORT,4),(98,s.OUT,4),(118,s.PULL,2),(148,s.PULL,2),
            (155,s.BACK,-2.3),(182,s.EXIT,-2.3),(194,s.LEDGE,5.12)]):
        if t>=start:
            return clip,t-start,v(0,advance,0)


def rhythm(t):
    return sample([(0,0),(7,7),(11,10.4),(13,13),(18,19),(25,25),
                   (26.5,26.23),(29,31),(31.6,34),(34,34.3),(35.8,35.45),(37,37),(38,38),(41,41)],t)[0]


def pose(clip,t,base,chain):
    rows = [list(sample(keys,t)) for keys in clip]
    if chain and clip is s.OUT and t<3:
        for i,keys in enumerate(s.SHORT):
            prev = list(sample(keys,41))
            if not i:
                prev[3] += 360
                prev[4] += 360
            rows[i] = [a*ease(t/3)+b*(1-ease(t/3)) for a,b in zip(rows[i],prev)]
    if chain and clip is s.BACK:
        # After the yank there is only 1.7 blocks of runway.
        for row in rows:
            row[1] += 4.3*(1-ease(t/12))
            row[0] -= .62*pulse(t,0,6,8,13)

    # Move the landing lane clear of the target, including the planted feet.
    offset = 0
    if clip is s.STAB:
        offset = .49*ease((t-10)/5)
    if clip is s.TURN:
        offset = .49*(1-ease((t-2)/9))
    if clip is s.BACK:
        offset = .42*ease((t-16)/3)
    if clip is s.EXIT:
        offset = .42*(1-ease((t-3)/7))
    for row in rows:
        row[0] += offset
    x,y,z,h,c,f,b,*hands = rows[0]
    if clip is s.TURN and t<2:
        w = ease(t/2)
        prev = sample(s.STAB[0],21)
        prev[1] -= 4.75
        prev[0] += .49
        x,y,z,h,c,f,b,*hands = [a+(d-a)*w for a,d in zip(prev,rows[0])]
    if chain and (clip is s.STAB or clip is s.BACK) and t<3:
        old,at = (s.LONG,24) if clip is s.STAB else (s.PULL,7)
        for i,keys in enumerate(old):
            prev = list(sample(keys,at))
            if clip is s.BACK:
                prev[1] += 4.3
            rows[i] = [a+(d-a)*ease(t/3) for a,d in zip(prev,rows[i])]
        x,y,z,h,c,f,b,*hands = rows[0]
    if clip is s.PULL and 7<t<22:
        w = pulse(t,7,10,18,22)
        hands = [a+(b-a)*w for a,b in zip(hands,(-.19,.49,-.21,.11,.47,-.22))]
    flip = pulse(t,10,15,19,23) if clip is s.OVER else 0
    fold = f-360*round(f/360)
    pelvis = yaw(h) @ tilt(f*flip if t<16 else (f-360)*flip,b*flip)
    chest = yaw(c) @ tilt(f,b)
    waist = yaw((h+c)/2) @ tilt(f-.27*fold*(1-flip),b*.7)
    look = yaw(c-.52*(c-360*round(c/360))*(1-ease((abs(c-360*round(c/360))-55)/85))) @ tilt(
        f-.63*fold*(1-flip)+5,b*.33)
    hip = base+v(x,y,z)
    toes = {k:base+v(*row) for k,row in zip('lr',rows[1:])}
    # Give steps between two different grounded keys a passing height.
    for k,keys in zip('lr',clip[1:]):
        for a,endkey in zip(keys,keys[1:]):
            if a[0]<t<endkey[0] and a[3]==endkey[3]==0 and a[1:3]!=endkey[1:3]:
                if clip is not s.BACK or k!='l':
                    toes[k].z += .14*sin(pi*(t-a[0])/(endkey[0]-a[0]))
    if clip is s.TURN:
        toes['l'].x += .49*(1-ease((t-2)/6))-offset
        toes['r'].x += .49*(1-ease((t-1)/5))-offset
    if clip is s.EXIT:
        toes['l'].x += .42*(1-ease((t-4)/5))-offset
        toes['r'].x += .42*(1-ease(t/6))-offset
    if chain and clip is s.OUT and t<3:
        for side,start in [('r',0),('l',1)]:
            a = s.SHORT[1 if side=='l' else 2][-1][1:]
            target = s.L if side=='l' else s.R
            u = clamp((t-start)/2)
            toes[side] = base+v(*a).lerp(v(*target),ease(u))+v(0,0,.16*sin(pi*u))
    if chain and clip is s.BACK and t<5:
        for side,at,key in [('l',3,s.PULL[1]),('r',2,s.PULL[2])]:
            old = base+v(*sample(key,7))+v(0,4.3,0)
            toes[side] = old.lerp(toes[side],ease((t-at)/(5-at)))
    if chain and clip is s.STAB and t<4:
        for side,key in zip('lr',s.LONG[1:]):
            old = base+v(*sample(key,24))
            toes[side] = old.lerp(toes[side],ease(t-3) if side=='l' else ease((t-2)/2))
    for _ in range(6):
        for side,toe in toes.items():
            anchor = toe-pelvis @ rig.pixels(rig.RIG['leg_'+side][1][0],0,0)
            line = hip-anchor
            hip = anchor+line.normalized()*max(.49 if toe.z in (0,4) else .4,min(.718,line.length))
    controls = rig.controls()
    rig.transform(controls['Pelvis'],hip,pelvis)
    for name,q in [('Chest',chest),('Waist',waist),('Look',look)]:
        controls[name].rotation_euler = q.to_euler()
    neck = hip-rig.pixels(*rig.down(*map(rig.file_turn,(chest,waist,pelvis))))
    shoulder = neck+chest @ v(0,0,-.125)
    frame = yaw(c) @ tilt(f-fold*(1-flip),b*.36)
    for side,sign in rig.SIDES.items():
        suffix = '.'+side
        rig.transform(controls['toe'+suffix],toes[side])
        rig.transform(controls['PoleLeg'+suffix],hip+pelvis @ v(.54*sign,1,.28))
        rig.transform(controls['PoleArm'+suffix],shoulder+frame @ v(sign*.86,-.28,-.6))
        goal = shoulder+frame @ v(*(hands[:3] if sign<0 else hands[3:]))
        rig.transform(controls['Hammer' if sign<0 else 'Hand.l'],goal)
    # Raise the toe pivot just enough to clear the outside edge of a banked boot.
    for side,toe in toes.items():
        level = 4 if clip is s.LEDGE and t>=30 else 0
        if toe.z-level > .2:
            continue
        start = hip+pelvis @ rig.pixels(rig.RIG['leg_'+side][1][0],0,0)
        goal = toe.copy()
        for _ in range(5):
            _,boot,sole = rig.limb(controls,'Leg.'+side,start,goal,0,-2)
            low = min((sole+boot @ rig.pixels(a,0,b)).z for a in (-2,2) for b in (-2,2))
            goal.z += .7*(toe.z-low)
        rig.transform(controls['toe.'+side],goal)
    joints = rig.pose()
    # Settle the lowest bent trouser section or boot corner on its support.
    level = 4 if clip is s.LEDGE and t>=31 else 0
    bottom = min((point+rotation @ corner).z
                 for key,(point,rotation) in joints.items()
                 if key.startswith(('ankle.', 'trouser.'))
                 for corner in (BOOT if key.startswith('ankle.') else BEND))
    lift = max(0,level-bottom)
    if lift:
        joints = {k:(point+v(0,0,lift),q) for k,(point,q) in joints.items()}
    for side,toe in toes.items():
        if abs(toe.z-level)<.00001:
            joints['plant.'+side] = toe,Quaternion()
    return joints


BEND = [rig.pixels(i,0,k) for i in (-2,2) for k in (-2,2)]
BOOT = [rig.pixels(i,j,k) for i in (-2,2) for j in (-1,3) for k in (-2,2)]


def orbit(hip,t,keys):
    angle,r,z = sample(keys,t)
    return hip+yaw(angle) @ v(0,r,z)


def spin(p,t):
    a = (t-12)*pi*.3
    return p+v(-.27,.83*sin(a),-.78*cos(a))


def cast(p,goal,u):
    direction = (goal-p).normalized()
    return p.lerp(goal-direction*.42,u),direction


def yank(t):
    return sample([(0,0),(12,0),(15,.56),(18,1.86),(21,2.19),(24,2.3)],t)[0]


def weapon(clip,t,base,joints,chain,second):
    p = joints['wrist.r'][0]
    hip = joints['hips'][0]
    wraps = []
    slack = .14
    axis = None
    def wrap(name,offset,w):
        if w>0:
            wraps.append((name,joints[name][0]+offset,w))

    def longshot(t):
        nonlocal slack,axis
        if t<12:
            return spin(p,t).lerp(v(-.79,.06,.21),ease((t-10)/2))
        hit = min(42,15+9*int((t-12)//9))
        u = t-hit
        goal = v(0,6,{15:1,24:1.54,33:1.25,42:.58}[hit])
        start = {15:v(-.79,.06,.21),24:v(-.82,-.14,1.46),
                 33:v(-.2,1.11,1.0),42:v(-.84,.19,1.59)}[hit]+base
        wrap('elbow.r',v(-.17,.03,.09),pulse(t,19,20.5,21,22.2))
        wrap('toe.r',v(-.06,.06,.09),pulse(t,28,29.8,30,31))
        if u<=0:
            slack = .14*clamp(-u-2)
            ring,axis = cast(start,goal,1+u/3)
            return ring
        slack = .5*sin(pi*clamp(u/5))+.14*clamp(u/5)
        ring,axis = cast(start,goal,1)
        end = {15:v(-1.08,.33,1.09),24:v(-.66,.38,.29),
               33:v(.79,.1,1.98),42:v(-.74,-.49,1.04)}[hit]+base
        if u<5:
            return ring.lerp(end,u/5)+v(-.38,0,.27)*sin(pi*u/5)
        axis = None
        if hit==42:
            return end
        next_pos = {15:v(-.82,-.14,1.46),24:v(-.2,1.11,1.0),33:v(-.84,.19,1.59)}[hit]+base
        return end.lerp(next_pos,u-5)+v(0,-.24,.26)*sin(pi*(u-5))

    if clip is s.LONG:
        ring = longshot(t)
    elif clip is s.PULL:
        end = 3.7 if second else 6
        goal = v(0,end-yank(t),1.1)
        start = base+v(-.74,.1,.47)
        ring,axis = cast(start,goal,clamp((t-4)/3))
        slack = 0
        if t<4:
            ring = spin(p,t+20).lerp(start,ease(t/4))
            axis = None
            slack = .16
        if t>21:
            w = ease((t-21)/5)
            ring = ring.lerp(spin(p,t-10),w)+v(-.44,0,.12)*sin(pi*w)
            slack = .4*sin(pi*w)+.15*w
            if t>=26:
                axis = None
    elif clip is s.TURN:
        ring = orbit(hip,t,[(0,-97,1.36,.5),(3,37,1.85,.3),(6,172,1.94,1.4),
                            (8,266,1.76,1.12),(10,360,1.71,.68),(12,440,1.55,.49)])
        if t<3:
            ring = spin(p,21+t).lerp(ring,ease(t/3))
        ring = ring.lerp(base+v(-.88,-.31,.78),ease((t-10)/2))
        slack = .32
    elif clip is s.EXIT:
        turn = 180*(1-ease(t/9))
        ring = p+yaw(turn) @ v(-1.1,.23,.56)
        ring = (p+yaw(180) @ (spin(p,t+27)-p)).lerp(ring,ease(t/2))
        ring = ring.lerp(spin(p,t-4),ease((t-8)/4))
    elif clip is s.SHORT:
        # The five planes share a target lane. Heights are absolute.
        ring = base+v(*sample([
            (0,-.88,.44,.78),(4,-1.23,-.4,.43),(7,-.6,-1.05,.44),
            (10,-1.4,.09,1.1),(13,-.19,1.85,1.19),(15,1.87,1.1,1.34),
            (16,1.9,.24,2.08),(17.5,1.09,1.38,2.33),(19,.09,1.85,1.04),
            (20.5,-1.29,.76,.22),(22,-.07,-1.58,.47),(23.5,2.03,-.2,.44),
            (25,.19,1.85,.39),(26.5,-1.28,.48,.39),(27.5,-.76,.16,1.14),
            (29,.18,-.22,2.52),(30,-.15,1.32,2.26),(31,-.16,1.82,1.57),
            (32.5,-.45,1.51,.21),(34,-1.43,-.17,.28),(35.5,-.55,.07,.72),
            (37,-.13,2.08,.88),(38,-.15,1.67,.76),(41,-.82,.33,.29)],t))
        slack = .31
        if 35.5<t<39:
            axis = v(0,1,0)
            slack = .06

    elif clip is s.OUT:
        goal = v(0,6,1.1) if chain else v(0,4,1.1)
        if t<5:
            ring = orbit(hip,t,[(0,-94 if chain else -78,1.18 if chain else .94,.07 if chain else .5),
                                (2,-105,1.18,.03),(4,-86,1.29,1.1),(5,-109,.44,.86)])
        else:
            ring,axis = cast(base+v(-.5,-.23,1.52),goal,clamp((t-5)/3))
            slack = 0
            if t>8:
                w = clamp((t-8)/5)
                ring = ring.lerp(spin(p,t),w)+v(-.55,0,.2)*sin(pi*w)
                slack = .49*sin(pi*w)+.14*w
                if t>=13:
                    axis = None
    elif clip is s.IN:
        ring,axis = cast(v(-.72,0,1),v(0,6,1.2),clamp(t/3))
        slack = 0
        if t>3:
            w = clamp((t-3)/5)
            ring = ring.lerp(orbit(hip,t,[(3,5,2,.7),(8,107,1.83,.95),
                (11,208,1.66,1.17),(14,320,1.82,.35),(15,360,1.95,.55),
                (18,457,1.26,.71),(22,282,.94,.33)]),w)
            slack = .5*sin(pi*w)+.15*w
            if t>=8:
                axis = None
    elif clip is s.LEDGE:
        if t<4:
            ring = spin(p,t+8).lerp(base+v(-.7,.31,.33),ease((t-2)/2))
        else:
            ring,axis = cast(base+v(-.7,.31,.33),base+v(0,7,4),clamp((t-4)/3))
            slack = 0
            if t>27:
                w = ease((t-27)/4)
                ring = ring.lerp(spin(p,t+1),w)+v(-.57,0,.16)*sin(pi*w)
                slack = .17*w
                if t>=31:
                    axis = None
    else:
        stop = {id(s.STAB):13,id(s.BACK):16,id(s.OVER):14}[id(clip)]
        ring,axis = cast(base+v(-.84,.19,1.59),base+v(0,6,.58),1)
        if chain:
            high = clip is s.STAB
            ring,axis = cast(v(-.82,-.14,1.46) if high else v(-.74,2.1,.47),
                             v(0,6,1.54) if high else v(0,3.7,1.1),1)
        slack = 0
        if t>stop:
            w = ease((t-stop)/3)
            slack = .2*w
            if clip is s.STAB:
                dest = orbit(hip,t,[(13,-40,.75,.62),(15,-76,.77,.56),
                    (18,0,1,.47),(20,62,1.01,.52),(23,-78,.94,.33)])
                axis = v(0,1,0)
            else:
                dest = p+yaw(180 if clip is s.BACK else 0) @ v(-.55,.37,.17)
                axis = None
            if clip is s.STAB:
                dest.x -= .49*pulse(t,13,16,19,22)
                dest.y -= .58*pulse(t,17.9,18.6,19.8,20.99)
                dest = dest.lerp(spin(p,t),ease((t-18)/4))
                if t>=21:
                    axis = None
            else:
                rel = spin(p,t)-p
                dest = dest.lerp(p+yaw(180 if clip is s.BACK else 0) @ rel,ease((t-stop)/6))
            if clip is s.OVER:
                dest += v(-.42,0,.1)*pulse(t,22,24,26,28)
            if clip is s.BACK:
                dest += v(.52,.31,.04)*pulse(t,18,21,24,27)
            ring = ring.lerp(dest,w)
    # One continuous recovery arc from the retreat and from the bank.
    if chain and ((clip is s.OUT and t>=12) or (clip is s.PULL and not second and t<4)):
        u = t-12 if clip is s.OUT else t+8
        arc = v(*sample([(0,-1.41,3.51,.63),(3,-1.56,2.25,.27),
                         (7,-.96,1.04,1.59),(10,-.69,1.36,1.78),(12,-.74,2.1,.47)],u))
        ring = ring.lerp(arc,ease(u/2))
        axis = None
    if chain and ((clip is s.EXIT and t>=5) or (clip is s.LEDGE and t<4)):
        u = t-5 if clip is s.EXIT else t+7
        arc = v(*sample([(0,.92,6.32,1.21),(3,-1.24,6.55,1.87),
                         (6,-1.76,5.25,1.64),(9,-1.22,4.84,.59),(11,-.7,5.43,.33)],u))
        ring = ring.lerp(arc,ease(u/2))
    # Keep the steel outside the catching wrist and the lifted boot.
    if clip is s.PULL and (not chain or second or t>=4):
        ring.x -= .41*(pulse(t,.7,1.9,3.5,4)+pulse(t,26,27.7,28.4,29.9))
    elif clip is s.LONG:
        ring.x -= .32*pulse(t,45,46.4,47,48)+.18*pulse(t,27,28.1,28.5,29.8)
    elif clip is s.OUT:
        ring.x -= .45*pulse(t,4,4.9,5.4,6.6)
    elif clip is s.IN:
        ring.x -= .34*ease(1-t/1.4)
    elif clip is s.TURN:
        ring.y -= .61*pulse(t,10,10.95,11.59,12)
    elif clip is s.LEDGE:
        ring.x -= .46*pulse(t,29,30.4,31,32.3)
    if clip is s.LEDGE and t>=30:
        ring.z = max(4.44,ring.z)
    ring.z = max(.2,ring.z)
    return ring,axis,slack,wraps


def obstacles(j):
    # Conservative rounded body sections for redirecting slack.
    balls = []
    for key,z,r in [('hips',.06,.26),('waist',.04,.29),('chest',-.11,.32),('head',.25,.38)]:
        point,q = j[key]
        balls.append((point+q @ v(0,0,z),r))
    for side in 'lr':
        for n in (0,2,4,5,6,7):
            balls.append((j[f'sleeve.{side}.{n}'][0],.215))
        for a,b in [('leg','knee'),('knee','ankle'),('arm','elbow'),('elbow','wrist')]:
            for u in ((.18,.42) if b=='wrist' else (.3,.7,1)):
                balls.append((j[a+'.'+side][0].lerp(j[b+'.'+side][0],u),.2))
    return balls


def route(points,balls):
    # Push whole spans out, including between samples. Keep both sockets.
    balls = [(c,r) for c,r in balls if min((c-points[0]).length,(c-points[-1]).length)>r+.001]
    for _ in range(8):
        changed = False
        for i in range(len(points)-1):
            for centre,r in balls:
                p,q = points[i:i+2]
                line = q-p
                if (centre-p).length > r+line.length:
                    continue
                u = clamp((centre-p).dot(line)/max(1e-8,line.length_squared))
                delta = p+line*u-centre
                if delta.length >= r-.0001:
                    continue
                push = delta.normalized()*(r-delta.length+.002)
                if i:
                    points[i] += push
                if i+2<len(points):
                    points[i+1] += push
                changed = True
        if not changed:
            break


def clear_boxes(points,j):
    """Separate a span from a plate along the least costly local box axis."""
    for _ in range(5):
        changed = False
        for key,lo,hi in PLATES:
            origin,q = j[key]
            inv = q.inverted()
            local = [inv @ (p-origin) for p in points]
            for i,(p,b) in enumerate(zip(local,local[1:])):
                choices = []
                for axis in range(3):
                    a,c = p[axis],b[axis]
                    if min(a,c)>hi[axis] or max(a,c)<lo[axis]:
                        break
                    for bound,sign in ((lo[axis],-1),(hi[axis],1)):
                        da,db = max(0,sign*(bound-a)),max(0,sign*(bound-c))
                        if (i==0 and da) or (i+2==len(points) and db):
                            continue
                        choices.append((da+db,axis,sign*da,sign*db))
                else:
                    if not choices:
                        continue
                    _,axis,da,db = min(choices)
                    if abs(da)+abs(db)<1e-5:
                        continue
                    changed = True
                    for k,d in ((i,da),(i+1,db)):
                        if d:
                            local[k][axis] += 1.02*d
                            points[k] = origin+q @ local[k]
        if not changed:
            break


PLATES = []


def cord(j,ring,slack,wraps,velocity):
    left,right = (j['wrist.'+side][0] for side in 'lr')
    points = [left.lerp(right,i/5)+v(0,.045,-.09)*sin(pi*i/5) for i in range(5)]
    path = [right]+[right.lerp(point,w) for _,point,w in wraps]+[ring]
    lag = -velocity.normalized()
    for k,(p,q) in enumerate(zip(path,path[1:])):
        n = 18-5*(len(path)-2) if q==ring else 5
        for i in range(n):
            u = i/n
            bend = lag*.65+v(-.33,0,-.7)
            point = p.lerp(q,u)+bend*(slack*sin(pi*u)*min(1,(q-p).length))
            point.z = max(.04,point.z)
            points.append(point)
    points.append(ring)
    balls = obstacles(j)
    grip = points[:6]
    free = points[5:]
    # Exit beside the cuff when a return runs back toward the elbow.
    fore = (right-j['elbow.r'][0]).normalized()
    direction = (free[1]-right).normalized()
    if direction.dot(fore)<-.22:
        side = (direction-fore*direction.dot(fore)).normalized()
        free[1] = right+side*.215+fore*.035
    route(grip,balls)
    route(free,balls)
    clear_boxes(grip,j)
    clear_boxes(free,j)
    return grip[:-1]+free


def stage(scene):
    rig.IRON,rig.DARK,rig.STEEL = (.029,.038,.057),(.009,.012,.022),(.073,.094,.128)
    rig.CLOTH,rig.TRIM = (.24,.022,.032),(.57,.32,.115)
    ctrl = rig.armature(scene)
    c = rig.controls()
    c['Hand.l']['free'] = 1
    c['Hand.r']['slide'] = 0
    for side in 'lr':
        c['Leg.'+side]['pivot'] = 2
    rig.geometry(scene)
    ctrl.hide_set(True)
    obj = bpy.data.objects
    for o in list(scene.objects):
        if o.type=='MESH' and (o.parent in (obj['hammer'],obj['Target']) or
                               (not o.parent and o.name.startswith('Plate'))):
            bpy.data.objects.remove(o,do_unlink=True)
    bpy.context.view_layer.update()
    pad = Vector((.029,)*3)
    for k in ('head','chest','waist','hips','ankle.l','ankle.r'):
        for o in obj[k].children:
            if o.type == 'MESH':
                PLATES.append((k,Vector(o.bound_box[0])+o.location-pad,
                               Vector(o.bound_box[6])+o.location+pad))
    floor = (.76,.8,.83)
    rig.box(None,(0,-5,-.06),(80,80,.12),floor)
    for i in range(-15,22):
        for x,y,w,d in [(i,-4,.013,42),(0,-i,36,.013)]:
            rig.box(None,(x,y,.001),(w,d,.002),(.5,.55,.59))
    for key,x,y in [('Enemy',0,6),('Shelf',0,7)]:
        root = rig.node(key)
        if key=='Enemy':
            for z,w,d,h in [(.38,.44,.36,.76),(1,.56,.44,.65),(1.6,.46,.46,.46)]:
                rig.box(root,(0,0,z),(w,d,h),(.41,.16,.105))
            for z in (.58,1.1,1.55):
                rig.box(root,(0,0,z),(.57,.45,.055),(.93,.52,.15))
            rig.box(root,(0,.24,1.59),(.32,.04,.08),rig.DARK)
        else:
            for i in range(4):
                rig.box(root,(0,-3.5,i+.5),(5,7,.993),(.24+.03*i,.29+.03*i,.35+.03*i))
            rig.box(root,(0,-.03,3.94),(5.02,.1,.12),(.85,.38,.08))
            for i in range(1,7):
                rig.box(root,(0,-i,4.002),(5,.017,.004),rig.DARK)
    for hand,sign in rig.SIDES.items():
        for i in range(5):
            finger = rig.box(obj['wrist.'+hand],(sign*(.099 if i<4 else -.098),
                (i-1.5)*.052 if i<4 else -.057,-.024),(.045,.042,.101),rig.STEEL)
            finger.name = f'Finger.{hand}.{i}'
    dart = rig.node('Dart')
    # Faceted thorn, brass throat, ring and two torn pennants.
    mesh = bpy.data.meshes.new('Thorn')
    mesh.from_pydata([(0,0,.42),(.051,0,.12),(0,.034,.12),(-.046,0,.12),
                      (0,-.034,.12),(0,0,.045)],[],
                     [(a,i,i%4+1) for i in range(1,5) for a in (0,5)])
    blade = rig.node('Needle',data=mesh)
    blade.parent = dart
    blade.color = (1.7,2.1,2.5,1)
    rig.box(dart,(0,0,.065),(.067,.068,.07),rig.TRIM)
    bpy.ops.mesh.primitive_torus_add(major_radius=.042,minor_radius=.012,major_segments=16,minor_segments=6)
    ring = bpy.context.object
    ring.parent = dart
    ring.rotation_euler.x = pi/2
    ring.color = (.49,.58,.68,1)
    for sign in (-1,1):
        flag = rig.box(dart,(sign*.046,0,-.066),(.054,.018,.2 if sign>0 else .15),(.16,.007,.022))
        flag.name = f'Tail.{sign}'
    for name,n,r,color in [('Line',24,.019,(.012,.007,.021)),('Wake',8,.021,(1,.78,.38)),
                           ('Spool',181,.012,(.014,.008,.021))]:
        data = bpy.data.curves.new(name,'CURVE')
        data.dimensions = '3D'
        data.bevel_depth = r
        data.bevel_resolution = 1
        data.splines.new('POLY').points.add(n-1)
        curve = rig.node(name,data=data)
        curve.color = (*color,1)
        if name=='Spool':
            curve.parent = obj['wrist.l']
            for a,pt in enumerate(data.splines[0].points):
                theta = a*pi/8
                pt.co = (.18*cos(theta),.18*sin(theta),.04+.0039*theta,1)
    cam = rig.node('Over',data=bpy.data.cameras.new('Over'))
    cam.data.clip_start = .8
    cam.data.sensor_fit = 'VERTICAL'
    cam.data.lens = cam.data.sensor_height/(2*tan(radians(35)))
    cam.rotation_quaternion = v(3,8.1,-1.5).to_track_quat('-Z','Y')
    side = obj['Side']
    side.data.lens = 32
    side.rotation_quaternion = v(6.8,0,-.23).to_track_quat('-Z','Y')
    cam.data.shift_y = -.085
    scene.camera = cam
    scene.world = bpy.data.worlds.new('Slate')
    scene.world.color = (.34,.39,.47)
    scene.view_settings.view_transform = 'Standard'
    scene.view_settings.exposure = .5
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.shading.show_shadows = True
    scene.display.shading.shadow_intensity = .28
    scene.display.render_aa = 'FXAA'
    scene.render.resolution_x,scene.render.resolution_y = 960,540
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 10
    scene.render.fps = 60


def bake(name,rate=4):
    objects_local = {o.name:o.location.copy() for o in bpy.context.scene.objects if o.name.startswith('Finger.')}
    rows = []
    for i in range(MOVES[name]*rate+1):
        clip,t,base = cue(name,i/rate)
        if clip is s.SHORT:
            t = rhythm(t)
        j = pose(clip,t,base,name=='chain')
        ring,axis,slack,wraps = weapon(clip,t,base,j,name=='chain',name=='chain' and i/rate>=148)
        rows.append((j,ring,axis,slack,wraps))
    world = []
    for i,(j,ring,axis,slack,wraps) in enumerate(rows):
        velocity = rows[min(i+1,len(rows)-1)][1]-rows[max(0,i-1)][1]
        axis = axis if axis is not None else velocity.normalized()
        if not axis.length:
            axis = v(0,1,0)
        if ring.z+.42*axis.z < (.055 if ring.z<4 else 4.055):
            axis.z = 0
            axis.normalize()
        q = axis.to_track_quat('Z','Y')
        points = cord(j,ring,slack,wraps,velocity)
        shelf = 12.12 if name=='chain' else 7 if name=='Ledge' else 100
        for point in points[1:-1]:
            point.z = max(point.z,4.035 if -point.y>=shelf-.02 else .023)
        length = sum((a-b).length for a,b in zip(points,points[1:]))
        j['Dart'] = ring,q
        j['tip'] = ring+axis*.42,q
        opening = clamp(velocity.length*rate-.22)
        for hand,sign in rig.SIDES.items():
            for n in range(5):
                k = f'Finger.{hand}.{n}'
                bend = (14+4*n)-(32 if hand=='r' else 13)*opening
                j[k] = objects_local[k],tilt(0,sign*bend*(-1 if n==4 else 1))
        for sign in (-1,1):
            k = f'Tail.{sign}'
            lag = q.inverted() @ (rows[max(0,i-1)][1]-ring)
            wind = (v(sign*.35,0,-1)+lag.normalized()*.82+v(0,.18*sin(i/rate*3+sign),0)).normalized()
            j[k] = wind*.084,wind.to_track_quat('Z','Y')
        tracks = {k:[*p,*rot] for k,(p,rot) in j.items()
                  if k.split('.')[0] in ('hips','chest','waist','head','wrist','elbow','arm',
                                         'leg','knee','ankle','toe','plant','Dart','tip','Finger','Tail')}
        target = enemy_position(name,i/rate)
        tracks['enemy'] = [*target,1,0,0,0]
        tracks['butt'] = tracks['Dart']
        tracks['centre'] = [*(ring+axis*.21),*q]
        world.append(dict(frame=i,tracks=tracks,rope=list(map(list,points)),
                          tick=i/rate,free=sum((a-b).length for a,b in zip(points[5:],points[6:])),
                          wraps=[k for k,_,_ in wraps],
                          guides=[dict(joint=k,point=list(p),weight=w) for k,p,w in wraps],paid=length,wound=12-length))
    folder = OUT/name
    folder.mkdir(exist_ok=True,parents=True)
    if rate == 4:
        (folder/'world.json').write_text(json.dumps(world,allow_nan=False))
    else:
        for key,stride in [('frames',1),('ticks',3)]:
            (folder/(key+'.json')).write_text(json.dumps(world[::stride],allow_nan=False))
    return rows,world


def enemy_position(name,t):
    if name=='Short':
        return v(0,2.06,0)
    if name in ('Pull','chain'):
        u = t-118 if name=='chain' else t
        return v(.11*sin(u*1.4)*pulse(u,12,15,22,25),6-yank(u),0)
    return v(0,4 if name=='SwitchOut' else 6,-10 if name=='Ledge' else 0)


def animate(scene):
    objects = bpy.data.objects
    curves = {}
    def channel(owner,path,values):
        for index,value in enumerate(values):
            curves.setdefault((owner,path,index),[]).extend((frame,value))

    frame = 0
    for name,duration in MOVES.items():
        print(name,frame,flush=True)
        bake(name)
        rows,world = bake(name,3)
        scene.timeline_markers.new(name,frame=frame)
        chain = name=='chain'
        for f in range(duration*3):
            t = f/3
            i = f
            j = rows[i][0]
            for k,(p,q) in j.items():
                if k not in objects or k in rig.PATCH or k.startswith(('hammer','goal','patch','load','socket')):
                    continue
                o = objects[k]
                o.location = p
                o.rotation_quaternion = q
                channel(o,'location',o.location)
                channel(o,'rotation_quaternion',o.rotation_quaternion)
            for key,coords in [('Line',world[i]['rope']),
                               ('Wake',[rows[max(0,i-a)][0]['tip'][0] for a in range(8)])]:
                for index,p in enumerate(coords):
                    channel(objects[key].data,f'splines[0].points[{index}].co',(*p,1))
            # Coil follows the lower arm. Vary the last active turn as line pays out.
            arm = j['elbow.l'][1]
            obj = objects['Spool']
            obj.rotation_quaternion = j['wrist.l'][1].inverted() @ arm
            channel(obj,'rotation_quaternion',obj.rotation_quaternion)
            obj.data.bevel_factor_end = world[i]['wound']/(.18*180*pi/8)
            channel(obj.data,'bevel_factor_end',(obj.data.bevel_factor_end,))
            root = sum((rows[max(0,min(i+3*d,len(rows)-1))][0]['hips'][0]
                        for d in range(-3,4)),Vector())/7
            root.z = max(0,root.z-.6)
            ledge = name=='Ledge' or chain

            side = root+v(-8.55,2.5,1.75)
            if name=='Short':
                side = root+v(-6.8,.65,1.75)
            elif name in RIDES or chain:
                side = root+v(-9.1,max(-1,2.55+root.y*.6),1.95)
            if ledge:
                w = ease((t-183)/11) if chain else 1
                side = side.lerp(root+v(-10.25,3,2.34),w)
            hits = {'chain':[15,24,42,55,70,75,82,86,94,106,125,155],
                    'Short':[13,18,25,29,37],'Manual':[9,27,40],'Pull':[7],
                    'Long':[15,24,33,42],'SwitchIn':[3],'SwitchOut':[8],
                    'Stab':[9,27],'Vault':[9],'Behind':[9]}
            recoil = sum(pulse(t,h,h+1,h+1.3,h+4) for h in hits.get(name,[]))
            u = t-118 if chain else t
            stagger = pulse(u,12,16,19,25) if chain or name=='Pull' else 0
            if name=='Short' or chain:
                recoil *= 1.3
            channel(objects['Enemy'],'rotation_quaternion',tilt(7*recoil-24*stagger,9*sin(u)*stagger))
            for key,pos in [('Over',root+v(-3,-3.1,3.12)),('Side',side),
                            ('Enemy',enemy_position(name,t)),
                            ('Shelf',v(0,12.12 if chain else 7,0 if ledge else -10))]:
                o = objects[key]
                o.location = pos
                channel(o,'location',o.location)
            frame += 1
    for (owner,path,index),values in curves.items():
        if not owner.animation_data:
            owner.animation_data_create()
            owner.animation_data.action = bpy.data.actions.new(owner.name)
        line = owner.animation_data.action.fcurves.new(path,index=index)
        line.keyframe_points.add(frame)
        line.keyframe_points.foreach_set('co',values)
        line.update()
    scene.frame_start,scene.frame_end = 0,frame-1
    scene.frame_set(frame-714)
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(OUT/'master.blend'),compress=True)


if __name__=='__main__':
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    stage(scene)
    animate(scene)
