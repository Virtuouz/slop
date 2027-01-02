"""Blender rough. Cut copies share the ghost's timing, with keyed transitions."""
import json
import sys
from pathlib import Path
import bpy
from math import cos, pi, radians, sin
from mathutils import Matrix, Vector

sys.path.insert(0, str(Path(__file__).resolve().parents[3]))
from kit.eye_stage import stage, scene, pose, rig, key, linear, REACH
from kit.eye_hands import solve, REAR_GRIP

source, destination = map(Path, sys.argv[sys.argv.index('--')+1:])
data = json.loads(source.read_text())
rows = data['rows'][8:]
ready = pose(data['ready'])
stage()
RATE = 1.5
scene.frame_end = 224
scene["eye_rate"] = RATE


def mix(a,b,t):
    return tuple(x.lerp(y,t) if isinstance(x,Vector) else x.slerp(y,t) for x,y in zip(a,b))


def fade(name, start, end):
    action = bpy.data.actions.new(name)
    curve = action.fcurves.new('influence')
    for t,v in [(start,0), (end,1)]:
        point = curve.keyframe_points.insert(t,v)
        point.handle_left_type = point.handle_right_type = 'AUTO_CLAMPED'
    return curve.evaluate


def take(name, samples, start=0):
    objects = rig(name, reach=.38 if name=='Round three' else REACH,
                  rear_grip=REAR_GRIP if name in ('Main','Long','Single') else None)
    for i,p in enumerate(samples):
        key(objects, (start+i)/RATE, p)
    linear(objects)
    c = bpy.data.collections[name]
    c.hide_render = c.hide_viewport = name != 'Main'


# Locate centre crossing between 80 Hz keys. Use the same 3:2 clock for ghost and drawing.
stock = [pose(r['combo']) for r in rows]
i = next(i for i,p in enumerate(stock) if p[0].x<0)
cross = i-1 + stock[i-1][0].x/(stock[i-1][0].x-stock[i][0].x)
contact = mix(stock[i-1],stock[i],cross-i+1)[0]
take('Flow',stock,48-cross)
take('Round three',map(lambda row: pose(row['old'], .38),rows))


loop = [pose(r['loop']) for r in rows]


def source_pose(age, samples=stock):
    frame = max(0, cross+4*age)
    i = int(frame)
    return mix(samples[i], samples[i+1], frame-i)


inside = fade('Inside right border', -6, -3.5)
open_out = fade('Sight line', -3.5, -1)



# Source ticks. Flow's second crossing is 24.42 ticks after the opener.
j = next(j for j in range(i+1,len(stock)) if stock[j][0].x>0)
second = j-1 + stock[j-1][0].x/(stock[j-1][0].x-stock[j][0].x)
gap = (second-cross)/4
scene['second_shift'] = 0
bank = fade('High left',16,30)
release = fade('Right exit',41,55)
recover = fade('Release clearance',49,58)

lift = fade('High right',43,55)
lower = fade('Left exit',66,76)
settle = fade('Return',67,84)
pickup = fade('Lift',0,6)


def roll(p,degrees,pivot):
    centre,q,other,right,left = p
    # Rotate all three local frames together around the contact ray.
    axis = pivot*(centre.z/pivot.z)
    turn = Matrix.Rotation(radians(degrees),3,'Z')
    return (axis+turn @ (centre-axis),turn.to_quaternion() @ q,other,turn @ right,turn @ left)


def opener(age):
    p = source_pose(age)
    offset = .115*inside(age)*(1-open_out(age))
    return (p[0]+Vector((-offset,0,0)), *p[1:])


def native(t,single):
    if t<6:
        return mix(ready,opener((t/6)*(cross/4-6)-cross/4),pickup(t))
    p = opener(t-12)
    if not single and t>40:
        p = mix(p,source_pose(t-12,loop),chain(t))
    angle = -25*bank(t)*(1-release(t))
    if not single:
        angle += 25*lift(t)*(1-lower(t))
    p = roll(p,angle,source_pose(gap)[0].lerp(contact,chain(t)))
    # Increase the distance of the whole assembly to keep the wide right exit in view.
    clearance = -.33*p[0].z*bank(t)*(1-recover(t))
    p = (p[0]+Vector((0,0,-clearance)),*p[1:])
    return p if single else mix(p,ready,settle(t))


chain = fade('Continue pair',40,53)

# Time in playback ticks. A single speed hump with zero acceleration at
# the ends buys the three ticks before the cross. Spend them on its exit.
def ramp(t, start, end):
    u = min(1, max(0, (t-start)/(end-start)))
    return u - sin(2*pi*u)/(2*pi)


def timed(t, short, single):
    if short:
        u = min(1, max(0, (t-10)/7))
        gain = u**3*(20-45*u+36*u*u-10*u**3)
        give = 0 if single else ramp(t, 25, 36)
        t += 3*(gain-give)
    return native(t*RATE,single)


def window(t, a,b,c,d):
    return min(ramp(t,a,b),1-ramp(t,c,d))


def drawing(t, short=True, single=False):
    t /= RATE
    raw = timed(t,short,single)
    gather = window(t,10.15,12.8,15.25,17.25) if short else 0
    exit_start = 24 if short else 27
    ease = window(t,exit_start,exit_start+3.7,34.5,37)
    amount = max(gather,ease)
    if not amount:
        return raw
    # Symmetric filter over complete poses softens the reversal at the
    # top of the gather. Never filter the contact or the last four ticks.
    width = 2.85 if gather else 2.5
    total = 1
    smooth = raw
    for i in range(1,13):
        w = .5+.5*cos(pi*i/13)
        dt = width*i/13
        pair = mix(timed(t-dt,short,single),timed(t+dt,short,single),.5)
        total += 2*w
        smooth = mix(smooth,pair,2*w/total)
    p = mix(raw,smooth,amount)
    if gather:
        # Complete four degrees of the shaft roll during the outgoing cut.
        # Ease back onto the stock orientation before the next cut starts.
        lead = ramp(t,10.15,11.4) - .4*ramp(t,11.4,13.2) - .6*ramp(t,11.4,17.25)
        q = p[1] @ Matrix.Rotation(radians(-4*lead),3,'Z').to_quaternion()
        p = (p[0],q,*p[2:])
    return p


take('Long',(drawing(i/4,False) for i in range(337)))
take('Single',(drawing(i/4,True,True) for i in range(249)))
take('Main',(drawing(i/4) for i in range(337)))
for t,name in [(0,'Carry'),(9,'Gather'),(12,'Sweep'),(16,'Sink'),(21,'Rise'),(25,'Link'),
               (29,'High left'),(32,'Cross'),(37,'Low right'),(39,'Catch'),(54,'Lift'),
               (59,'High right'),(62,'Slam'),(67,'Low left'),(73,'Return'),(84,'Carry')]:
    scene.timeline_markers.new(name,frame=round(4*t/RATE))
for name in ("Main","Single","Long"):
    solve(name)
scene.frame_set(0)
bpy.ops.wm.save_as_mainfile(filepath=str(destination.resolve()))
