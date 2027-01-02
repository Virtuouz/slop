"""Authored space is left, forward, up. Time in game ticks."""
from math import sin, pi, radians, sqrt
from mathutils import Vector as V, Quaternion as Q
import moves as M
from moves import flat, pos, rot, track, rig, P, LOW, Z

X = V((1,0,0))
def xyz(x,f,z):
    return V((x,-f,z))

def ease(u):
    u=max(0,min(1,u))
    return u*u*(3-2*u)

def curve(t,keys):
    # Nonuniform Hermite. Carry secant speed between the outer drawings.
    if t<=keys[0][0]: return keys[0][1:]
    for i,(a,b) in enumerate(zip(keys,keys[1:])):
        if t>b[0]: continue
        p,q=keys[max(i-1,0)],keys[min(i+2,len(keys)-1)]
        dt=b[0]-a[0]
        u=(t-a[0])/dt
        def axis(w,x,y,z):
            m=(y-w)*dt/(b[0]-p[0]) if i and w!=x and x!=y else 0
            n=(z-x)*dt/(q[0]-a[0]) if q!=b and x!=y and y!=z else 0
            return x+(y-x)*ease(u)+u*(1-u)*((1-u)*m-u*n)
        return tuple(map(axis,p[1:],a[1:],b[1:],q[1:]))
    return keys[-1][1:]

# Ankle centres, with the right boot turned out.
stance={'l':(.1225,.434,0),'r':(-.1225,-.35376,-74)}
steps={}
body={}
steel={}
guard=(0,.588,-56,-59,4)
ready=(-.29,-.25,.39,6,8,0,.25,1.03)

def feet(name,t,s):
    x,f,yaw=stance[s]
    h=0
    for foot,start,end,dx,df,angle,lift in steps[name]:
        if foot!=s or t<=start: continue
        u=min(1,(t-start)/(end-start))
        x,f,yaw=[a+(b-a)*ease(u) for a,b in zip((x,f,yaw),(dx,df,angle))]
        h=lift*sin(pi*u)**2
    return xyz(x,f,h+LOW[2]),flat(yaw)

def pose(name,t):
    if name in turns:
        f,h,hip=curve(t,body[name])
        lateral=[]
        yaw,lean=curve(t,turns[name])
        if name=='Main':
            lean,=curve(t,main_lean)
    else:
        f,h,hip,yaw,lean,*lateral=curve(t,body[name])
    root=xyz(lateral[0] if lateral else 0,f,h)
    belt=flat(hip)
    chest=Q(X,radians(lean))@flat(yaw)
    a={'hips':track(root,belt)}
    for s in 'lr':
        foot,q=feet(name,t,s)
        start=M.socket(a['hips'],s)
        a['ankle.'+s]=track(foot,q)
        a['toe.'+s]=track(foot+q@xyz(0,2*P,-LOW[2]),q)
        a['leg.'+s],a['knee.'+s]=M.hinge(start,foot,q@xyz(0,1,0),*LOW[:2],t,'leg.'+s)
    neck=root+4*P*Z+8*P*(chest@Z)
    a.update(waist=track(root+4*P*Z,belt.slerp(chest,.5)),chest=track(neck,chest),
             head=track(neck,flat(yaw*.12)))
    x,y,z,az,el,roll,rear,front=curve(t,steel[name])
    # Slide the shaft through both hands on extension. The rear palm
    # keeps its arc while the point finishes within 2.94 of the hips.
    if not (name == 'Main' and 20 < t < 30):
        slide = .21*ease((y-.31)/.32)
        rear += slide
        front += slide
    if name == "Main":
        # Draw the butt through both open palms as the shoulders wind up.
        # Release the shaft into the last thrust without flipping the wrists.
        draw = .92*ease((t-29.25)/3.5)*(1-ease((t-32.75)/1.4))
        rear += draw
        front += draw
    # The hands scoop under the shoulder on the way through.
    for start,b in pushes.get(name,[]):
        if start<t<b:
            bow=sin(pi*(t-start)/(b-start))**2
            z-=.153*bow
            x-=.016*bow
    q=flat(az)@Q(X,radians(90-el))@flat(roll)
    axis=q@Z
    butt=root+xyz(x,y,z)-axis*rear
    for k,d in [('butt',0),('centre',2.525),('tip',2.7)]:
        a[k]=track(butt+axis*d,q)
    for s,sign in rig.SIDES.items():
        shoulder=neck+chest@rig.pixels(sign*5,2,0)
        palm=butt+axis*(front if s=='l' else rear)
        # Carry the down-and-out guide from a forward chord into this arm plane.
        guide=xyz(0,1,-.5).rotation_difference(palm-shoulder)@V((sign*1.6,.5,-1))
        arm,elbow=M.hinge(shoulder,palm,guide,P*sqrt(17),5*P+.096,t,'arm.'+s)
        # The upper sleeve runs four pixels down and one pixel out.
        upper=rot(arm)@Q((0,1,0),sign*0.24497866)
        lower=rot(elbow)
        a['arm.'+s]=track(shoulder,upper)
        a['elbow.'+s]=elbow
        a['wrist.'+s]=track(palm+lower@Z*.096,lower)
        a['palm.'+s]=track(palm,lower)
    return a

# Supports. The last two contacts re-establish the original ankle spacing.
def home(s,start,end,f,lift=.11):
    x,y,a=stance[s]
    return s,start,end,x,f+y,a,lift

steps.update(
    Main=[('l',1,6,.13,.63,0,.09),('r',6,19,-.16,1.27,-10,.18),
          home('l',25,34,1.68,.18),home('r',35,42,1.68)],
    Forward=[('r',0,8,-.14,1.31,-8,.21),('l',8,15,.15,2.25,0,.18),
             home('r',15,21,2.56),home('l',21,27,2.56)],
    Back=[home("l",0,7,-.86),home("r",7,14,-.86)],
    Set=[])
# Body rows carry time, travel, height and pelvis. Walks and braces
# also supply chest and inclination. Thrusts have their own shoulder times.
body.update(
    Main=[(0,*guard[:3]),(2,-.045,.48,-68),(5,.103,.43,-27),(8,.169,.44,-58),(11,.39,.49,-17),
          (16,.79,.56,-8),(22,1.01,.45,38),(27,1.19,.52,15),
          (30.7,1.39,.47,-63),(34,1.69,.43,-15),(40,1.74,.55,-48),(46,1.68,*guard[1:3])],
    Forward=[(0,*guard[:3]),(4.8,.45,.48,-55),(8,.92,.44,9),
             (12,1.48,.55,13),(15,1.82,.44,-25),(21,2.29,.625,-40),(28,2.56,*guard[1:3])],
    Back=[(0,*guard[:3]),(2.5,-.018,.557,-66),(6,-.31,.552,-30),(10,-.61,.575,-42),(14,-.86,*guard[1:3])],
    Set=[(0,*guard),(5,-.035,.219,-62,-43,-6),(12,-.035,.219,-62,-43,-6),
         (14,-.105,.18,-68,-48,-10),(19,.025,.39,-48,-51,16),
         (21,.116,.46,-36,-44,24),(29,0,*guard[1:])])
# Rear palm relative to hips, bearing, elevation, edge roll, grips from butt.
steel.update(
    Main=[(0,*ready),(3.38,-.416,-.5,.31,6,8,0,.25,1.21),
          (5.25,-.055,.55,.58,2,5,0,.25,.475),(6.8,-.33,-.057,.34,4,5,0,.25,.85),
          (9.3,-.32,-.335,.33,7,5,0,.25,1.02),
          (11.1,-.025,.58,.57,1,5,0,.25,.47),(15.7,-.262,.225,.5,-47,1,70,.25,.5),
          (19,.05,.304,.56,0,0,90,.25,.49),(21.5,-.235,.245,.215,86,0,90,.32,.67),(25,.17,.72,.595,166,-21,90,.55,1.08),
          (28, -0.186, 0.528, 0.373, 101.668, 1.109, 43, 0.4, 1.012),
          (30.4, -0.12, 0.032, 0.281, 24.343, 8.54, 5, 0.25, 0.888),
          (31.4, -0.07, 0.045, 0.341, 9.892, 0.048, 0, 0.25, 1.097),
          (34.4, -0.131, 0.535, 0.359, 1.767, -1.032, 0, 0.25, 0.525),
          (38, -0.129, 0.095, 0.234, 15.415, 2.308, 0, 0.25, 0.904),(46,*ready)],
    Forward=[(0,*ready),(6.93,-.445,-.49,.315,13,13,0,.25,1.06),
             (8.6,-.035,.62,.56,1,5,0,.25,.46),(10.7,-.29,.08,.33,8,10,0,.25,.84),
             (16,-.245,-.15,.44,7,11,0,.25,.94),(28,*ready)],
    Back=[(0,*ready),(4.32,-.45,-.512,.31,14,23,0,.25,1.08),
          (6,-.045,.54,.61,1,7,0,.25,.47),(7.7,-.07,.45,.58,3,7,0,.25,.52),
          (9.84,-.33,-.07,.35,6,9,0,.25,.95),(14,*ready)],
    Set=[(0,*ready),(5,-.22,.07,.11,6,30,0,.61,1.16),(12,-.22,.07,.11,6,30,0,.61,1.16),
         (14,-.22,.125,.12,6,28,0,.59,1.09),(18,-.28,-.17,.21,7,19,0,.25,1.1),
         (20.4,-.09,.49,.57,4,12,0,.25,.57),(22.2,-.35,.035,.39,5,11,0,.25,.78),(29,*ready)])
# A single beat of Main for the two stop thrusts under pursuit.
steps['Thrust']=[('l',1,6,.13,.63,0,.09),home('l',8,14,0,.09)]
body['Thrust']=[(0,*guard[:3]),(2,-.045,.48,-68),(5,.103,.43,-27),(8,.115,.445,-45),(14,*guard[:3])]
steel['Thrust']=[*steel['Main'][:3],(7.6,-.37,-.1,.22,11,10,0,.25,.9),(14,*ready)]


turns={
    'Main':[(0,-59,4),(1.85,-77,5),(5.45,-19,40),(8.15,-77,19),(11.85,-16,43),
            (17.4,-60,12),(22,64,16),(27,48,8),(30.55,-79,6),(34.3,-21,48),(40,-46,13),(46,-59,4)],
    'Forward':[(0,-59,4),(5.6,-76,7),(8.5,-24,42),(12,-24,21),(15,-16,11),(21,-46,6),(28,-59,4)],
    'Back':[(0,-59,4),(3,-76,4),(6,-24,37),(10,-46,14),(14,-59,4)],
    'Thrust':[(0,-59,4),(1.85,-77,5),(5.85,-17,40),(14,-59,4)]}
pushes={'Main':[(3.38,5.25),(5.25,8.6),(9.3,11.1)],'Thrust':[(3.38,5.25)],'Forward':[(6.93,8.6)],'Back':[(4.32,6)]}

main_lean=[(0,4),(2,4),(6.8,39),(11,40),(17,14),(22,16),(27,8),(31,6),(34,46),(40,13),(46,4)]
