"""Blender performance cache, in blocks and twentieths of a second."""
import json
import math
import sys
from pathlib import Path
import bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE),str(HERE.parent/'main')]
from take import rig, sample, stage, midpoint, yaw, fold, turn, v, Z, Y, POINT, CENTRE
from poses import drawing, HEIGHT, STAKE, NAMES, RADIUS

OUT = Path('build/review/final').resolve()


def score(name):
    # Each key pairs clock time with a drawing. Preserve the original
    # sub-tick pose at which the rising edge first crossed the target.
    rise = 13.457162825
    if name in HEIGHT:
        return 27, [(12.5,13.25,15.75)], [
            (8,8),(9,9),(10,10),(11.75,11),(12.5,11.98),
            (13.5,rise),(14.5,15.18),(15.75,16.23),(18,19.05),(20,20.8),
            (23,22.4),(25,24),(27,26)]
    release, gather, catch = (11.29,12.72,20.36) if name=='left' else (11.02,12.8,20.40)
    return 27, [(7,9.25 if name=='left' else 9,12.5),(14,16.25,19.5)], [
        (0,0),(1.5,1.5),(4,3.25),(6.5,5),(7,5.75),
        (9.25,8),(12.5,release),(14,gather),(16.25,15),(19.5,17.35),
        (21.5,19),(23,catch),(24,22.12 if name=='left' else 21.93),(25.5,23.62 if name=='left' else 23.69),(26,24.1),
        (27,26)]


def scalar(t,*keys):
    return sample(keys,t)[0]


def boot(c,k,start,toe,airborne_carry):
    # Roll about the toe edge, correcting the lowest boot corner.
    goal = toe.copy()
    if toe.z < .22 or airborne_carry:
        lo,hi = toe.z,toe.z+.23
        for _ in range(20):
            _,q,sole = rig.limb(c,'Leg.'+k,start,goal,0,-2)
            low = min((sole+q @ rig.pixels(x,h,y)).z for h in (0,-4) for x in (-2,2) for y in (-2,2))
            if abs(low-toe.z)<.00001:
                break
            if low < toe.z:
                lo = goal.z
            else:
                hi = goal.z
            goal.z = (lo+hi)/2
    rig.transform(c['toe.'+k],goal)


def pose(name,curves,t,elbows=None):
    frame = round(t*4)

    if name not in HEIGHT or t>9:
        t = scalar(t, *score(name)[2])
    elif t<5:
        t = scalar(t,(0,0),(1,1.12),(2,1.97),(3,2.6),(3.5,2.95),(4,4),(5,5),(6,6))
    load = 1.28
    body,steps,tool = curves
    c = rig.controls()
    air = name in HEIGHT
    x,y,h,belt,ribs,bend,bank,gaze = sample(body,t)
    hip = v(x,y,h)
    toes = {k:v(*sample(rows,t)) for k,rows in steps.items()}
    if not air:
        pivot = enemy(name)
        angle = 22 if name=='right' else -16
        arc = angle*scalar(t,(1,0),(5,1))
        hip = pivot+yaw(arc) @ (hip-pivot)
        for k in 'lr':
            foot = angle*scalar(t,(2 if k=='l' else 4,0),(4 if k=='l' else 7,1))
            toes[k] = pivot+yaw(foot) @ (toes[k]-pivot)
        belt += arc
        ribs += arc
        gaze += arc

    wheel = scalar(t,(0,0),(4,1),(20,1),(25,0))
    if not air:
        ribs -= wheel*12+scalar(t,(0,0),(2.5,6),(5,0))
        if name=="left":
            ribs -= scalar(t,(2,0),(3.5,11),(5,-6),(8.5,12),(10,9),(12,0))
        bend *= 1-.42*wheel
        bank *= 1-.5*wheel
        hip.z += .1*wheel+scalar(t,(2,0),(3.8,.13),(5.5,0))
    else:
        bend -= scalar(t,(9,0),(12,15),(14.5,29),(17,0))
        bank *= 1-.75*wheel
        open_pose = scalar(t,(3,0),(4.5,1),(7,1),(8.25,0))
        bend -= 35*open_pose
    # Set the hips first, then resist the outward pull across the braced foot.
    if not air:
        give = scalar(t,(0,0),(3,0),(6,0),(8,0),(10,.48),(12,0),(15,0),(17.85,1),(21,0))
        brace = scalar(t,(8,0),(10.3,.6),(12,0),(15,0),(18,1),(20,1),(22,.45),(25,0))
        hip.z -= .073*load*give+.083*brace
        bend -= 20*brace
        catch = scalar(t,(17.5,0),(20.5,1),(22,1),(24.5,0))
        bend -= 19*catch
        hip.z += scalar(t,(19.4,0),(21.4,.052),(22.25,.046),(23.3,0))
        bank += (17 if name=="left" else -15)*catch
        hip += yaw(ribs) @ v(0,-.09*brace,0)
        bank -= (4 if name=="right" else 10)*load*give
        belt += load*scalar(t,(0,0),(2,-12),(5,0),(8,0),(10,-9),(13,0),(15,0),(17,10),(20,0))
    else:
        give = scalar(t,(15.65,0),(16.7,1),(19,0))
        hip.z -= .095*load*give
        bend += 6*load*give
    pelvis = yaw(belt)
    chest = yaw(ribs) @ fold(bend) @ turn(Y,bank)
    waist = yaw((belt+ribs)/2) @ fold(.72*bend) @ turn(Y,.67*bank)
    look = yaw(gaze) @ fold(.34*bend+6) @ turn(Y,.12*bank)
    look = look.slerp(yaw(.65*ribs+.35*gaze) @ fold(-39),wheel)
    look = look @ fold(scalar(t,(7,0),(8.4,-20),(9,0),(14.9,0),(16,-15),(18,0)) if not air else scalar(t,(16,0),(16.85,-49),(18.6,0)))
    if air:
        height = HEIGHT[name]
        slope = {1.2:0,.09:.24,.65:-.13}[height]
        advance = scalar(t,(0,1),(2,1),(4,0))
        hip.y += (-.30*t-hip.y)*advance
        fall = scalar(t,(0,1),(1,1),(5,0))
        hip.z += (height+slope*t-.015*t*t+.56-hip.z)*fall
        # Rise around the support, then drop into the landing.
        arc = 1.53-.072*(t-6.35)**2
        hip.z += (arc-hip.z)*scalar(t,(2,0),(4,1),(8.6,1),(10.35,0))
        around = scalar(t,(2,0),(4,1),(9,1),(12,0))
        radial = yaw(ribs) @ v(0,-1,0)
        hip = hip.lerp(STAKE+radial*1.185+Z*(hip.z-STAKE.z),around)
        pelvis = pelvis @ fold(82*around)
        waist = waist.slerp(yaw(ribs) @ fold(92),around)
        look = look.slerp(yaw(ribs) @ fold(-50+28*open_pose),around)
        for k,sign in rig.SIDES.items():
            start = v(.16,.3,0) if k=='l' else v(-.42,-.12,0)
            toes[k] = toes[k].lerp(hip+start-v(-.06,0,.56),scalar(t,(0,1),(3,0)))
            leg = yaw(ribs) @ v(sign*.12,-.72,-.02)
            fan = scalar(t,(7,0),(8.5,0),(9.75,75),(11,40),(12,0))
            leg = yaw(fan) @ leg
            leg.z -= scalar(t,(6,0),(8,.08),(9.75,.48),(12,0))
            toes[k] = toes[k].lerp(hip+leg,around)
    for _ in range(10):
        for k,toe in toes.items():
            if toe.z>.32 or air and t<10:
                continue
            base = toe-pelvis @ rig.pixels(rig.RIG['leg_'+k][1][0],0,0)
            d = hip-base
            hip = hip.lerp(base+d.normalized()*min(.718,max(.422,d.length)),scalar(toe.z,(.15,1),(.32,0)))
    rig.transform(c['Pelvis'],hip,pelvis)
    for key,q in [('Waist',waist),('Chest',chest),('Look',look)]:
        c[key].rotation_euler = q.to_euler()
    neck = hip-rig.pixels(*rig.down(*map(rig.file_turn,(chest,waist,pelvis))))
    shoulders = {s:neck+chest @ rig.pixels(5*s,2,0) for s in (-1,1)}
    if air:
        # Put the shoulder centre behind the pole, leaving room for both fists.
        delta = STAKE+radial*(.38+.115*open_pose)-(shoulders[-1]+shoulders[1])/2
        delta.z = 0
        delta *= around
        hip += delta
        neck += delta
        rig.transform(c['Pelvis'],hip,pelvis)
        for side,sign in rig.SIDES.items():
            shoulders[sign] += delta
            toes[side] += delta*around
    phase,_,slide,span,push,lift,roll = sample(tool,t)
    # Keep the hands moving as the blade lags, then let the wheel overtake them.
    if air:
        phase += load*scalar(t,(10,0),(12,-11),(13.457162825,0),(15.7,0),(18,0))
    else:
        phase += load*scalar(t,(0,0),(2.6,0),(5,0),(6,-8),(8,0),(9,2),(11.8,-6),(15,0),(16.6,3),(19,0))
    plane = ribs if air else ribs+scalar(t,(0,0),(2.5,19),(5,0))
    if not air:
        tilt = scalar(t,(0,0),(2.5,29),(4,90),(6,81),(8,81),(9.35,102),(11,81),(15,81),(16.4,106),(18,80),(21,69),(24,14),(26,0))
        slide -= scalar(t,(5,0),(6,.09),(7,0),(13,0),(13.75,.06),(14.5,0))
        if name=='left':
            slide -= scalar(t,(6.5,0),(8.6,.16),(10,.15),(11,0))
        slide -= scalar(t,(14,0),(15.75,.085 if name=="right" else .12),(17,.08 if name=="right" else .11),(18,0))
        push += .38*wheel
        lift += scalar(t,(0,0),(4,.45),(6,.26),(9,.04),(12,.14),(14,.17),(17,.1),(20,.07),(24,0))
    else:
        slide -= scalar(t,(11,0),(11.75,.09),(12.25,.055),(13.9,0),(15,.015),(16,.012),(17,0))

        tilt = scalar(t,(0,0),(2.5,99),(9,90),(12,76),(13.5,79),(14.65,103),(17,73),(21,64),(26,0))
        lift += scalar(t,(9,0),(11,.54),(13,.71),(14.7,.31),(15.55,.48),(16.4,.15),(18,0),(21.5,.13),(24,0))
        push += .28*wheel
    slide += scalar(t,(10,0),(12,.19),(14,0),(20,0),(22,.23),(24,0)) if air else scalar(t,(19,0),(21.5,.22),(24,0))
    # Widen the grip outside the crossover, keeping both elbows within reach.
    span = max(.135,span)
    q = yaw(plane) @ fold(tilt) @ yaw(phase) @ fold(90) @ yaw(roll-90)
    carry = scalar(t,(0,1),(3,0),(23,0),(26,1))
    q = q.slerp(yaw(ribs+phase) @ fold(95) @ yaw(roll-90),carry)
    pin = 0
    if air:
        pin = scalar(t,(2.5,0),(4,1),(9,1),(11.75,0))
        pole = yaw(ribs) @ fold(90) @ yaw(-180) @ fold(90) @ yaw(-90)
        q = q.slerp(pole,pin)
        slide += ((shoulders[-1].z+shoulders[1].z)/2-STAKE.z-slide-(.13+.025*open_pose)*around)*pin
    axis = q @ Z
    guide = (shoulders[-1]+shoulders[1])/2+yaw(ribs) @ v(0,push,lift)
    cross = axis.dot(chest @ v(1,0,0))
    crossed = scalar(cross,(.12,0),(.55,.95),(.91,1))
    span -= (.046 if air else .018)*crossed
    height = .014 if air else .025 if name=="left" else .02
    guide = guide.lerp((shoulders[-1]+shoulders[1])/2+chest @ v(0,.62,height),crossed)
    mid = midpoint(guide,axis,span,shoulders)
    for _ in range(8):
        for sign in (-1,1):
            anchor = shoulders[sign]+axis*(sign*span)
            chord = mid-anchor
            reach = .525-(.002 if air else .005)*crossed
            if chord.length>reach:
                mid = anchor+chord.normalized()*reach
    if not air:
        slide += scalar(t,(6,0),(7.4,.064),(8.4,.135),(9,0),(13.75,0),(15,.095),(15.55,.145),(16.2,0))
        if name=="right":
            slide += scalar(t,(14.5,0),(15.4,.05),(16.2,0),(17.6,.08),(19,.04),(20,0))
    else:
        slide -= scalar(t,(11.6,0),(12.6,.06),(13.45,0),(14,0))
        slide -= scalar(t,(12.4,0),(13.35,-.033),(14,0))
    # Shorten the counterweight as it points down.
    if axis.z>.2 and pin<.999:
        slide = min(slide,(mid.z-.08)/axis.z)
    origin = mid-axis*slide
    if air:
        weight = scalar(t,(3,0),(4,1),(9,1),(10.5,0))
        wanted = origin.lerp(STAKE,weight)
        origin = midpoint(wanted+axis*slide,axis,span,shoulders)-axis*slide
        shift = (STAKE-origin)*weight
        origin += shift
        hip += shift
        rig.transform(c['Pelvis'],hip,pelvis)
        for k,s in rig.SIDES.items():
            shoulders[s] += shift
            toes[k] += shift
    rig.transform(c['Hammer'],origin,q)
    for k,s in rig.SIDES.items():
        c['Hand.'+k]['slide'] = slide-s*span
        c['Leg.'+k]['pivot'] = 2
        joint = hip+pelvis @ rig.pixels(rig.RIG['leg_'+k][1][0],0,0)
        knee = hip+yaw(belt) @ v(s*.53,1,.28)
        # Align the boot with the pelvis through the free leg's fan.
        chord = (toes[k]-joint).normalized()
        side = pelvis @ v(1,0,0)
        square = joint+chord.cross(side).normalized()
        if name=='left' and k=='r':
            knee = knee.lerp(square,scalar(t,(14,0),(15.4,1),(17,1),(19,0)))
        elif air:
            knee = knee.lerp(square,scalar(t,(1,0),(2.5,1),(11,1),(12,0)))
        rig.transform(c['PoleLeg.'+k],knee)
        boot(c,k,joint,toes[k],air and t<1)
        line = (origin+axis*(slide-s*span)-shoulders[s]).normalized()
        guide = turn(line,-46 if k=='l' else -10.36) @ (chest @ v(s*.35,-.35,-1))
        guide = guide.lerp(chest @ v(s*1.25,-.85,-.55),wheel)
        pole = c['PoleArm.'+k]
        if elbows is not None:
            guide = turn(line,elbows[k][frame]) @ guide
        rig.transform(pole,shoulders[s]+guide)
    if air:
        # Bank into the new approach before contact. The entire plant and exit
        # use a constant rotation, so the butt stays fixed during support.
        pivot = enemy(name)
        rotation = yaw(scalar(t,(0,0),(1,-2),(3.95,-55)))
        for key in ('Pelvis','Hammer','PoleArm.l','PoleArm.r','PoleLeg.l','PoleLeg.r','toe.l','toe.r'):
            point = rig.at(c[key])
            rig.transform(c[key],pivot+rotation @ (point-pivot))
        for key in ('Pelvis','Hammer','Chest','Waist','Look'):
            c[key].rotation_euler = (rotation @ rig.rotation(c[key])).to_euler()
    if elbows:
        for k in 'lr':
            c['Wrist.'+k].rotation_euler = elbows['w'+k][frame].to_euler()
    else:
        for k in 'lr':
            c['Wrist.'+k].rotation_euler = (0,0,0)
    return rig.pose()




def prop_tree():
    bpy.context.view_layer.update()
    points,faces = [],[]
    for part in bpy.data.objects['hammer'].children:
        if part.name.startswith(('long_handle','scythe_blade')):
            start = len(points)
            points.extend(part.matrix_local @ p.co for p in part.data.vertices)
            faces.extend([start+i for i in face.vertices] for face in part.data.polygons)
    return BVHTree.FromPolygons(points,faces)


def clear_sleeve(prop,solved,k,angle):
    # Check the actual six sleeve rings up to the glove against the metal.
    base,q = solved['hammer']
    fist = solved['wrist.'+k][0]
    line = (fist-solved['arm.'+k][0]).normalized()
    chest,orient = solved['chest']
    sleeve = []
    for j in range(6):
        point,rot = solved[f'sleeve.{k}.{j}']
        for x,y in [(-2,-2),(2,-2),(2,2),(-2,2)]:
            sleeve.append(point-fist+rot @ rig.pixels(x,0,y))
    faces = [[i+j,i+4+j,i+4+(j+1)%4,i+(j+1)%4] for i in range(0,20,4) for j in range(4)]
    spin = turn(line,angle)
    elbow = fist+spin @ (solved['elbow.'+k][0]-fist)
    p = orient.inverted() @ (elbow-chest)
    if max(abs(p.x)-.273,abs(p.y)-.17,abs(p.z+.117)-.159)<0:
        return False
    vertices = [q.inverted() @ (fist-base+spin @ vtx) for vtx in sleeve]
    return not prop.overlap(BVHTree.FromPolygons(vertices,faces))


def arm_curves(name,curves,end):
    # Find the bend plane that presents the forearm across the shaft.
    # Smooth the pole directions independently of grip and tool travel.
    metal = prop_tree()
    samples = []
    bends = {k:{0:(0,[],None,None)} for k in 'lr'}
    for f in range(end*4+1):
        solved = pose(name,curves,f/4)
        samples.append(solved)
        axis = solved['hammer'][1] @ Z
        for k in bends:
            fist = solved['wrist.'+k][0]
            line = (fist-solved['arm.'+k][0]).normalized()
            rings = []
            for j in range(6):
                centre,q = solved[f'sleeve.{k}.{j}']
                rings.append((centre-fist,q @ v(2*rig.P,0,0),q @ v(0,2*rig.P,0)))
            prop = solved['hammer'][1]
            x,y = prop @ v(1,0,0),prop @ Y
            chest,orient = solved["chest"]
            elbow = solved["elbow."+k][0]-fist
            relative = orient.inverted()
            options = {}
            # Select one continuous path rather than flipping between
            # equivalent angles when the shaft crosses a shoulder.
            for a in (range(-180,180,10) if 0<f<4*end else [0]):
                # Project cuff rings onto the plane across the handle.
                rot = turn(line,-a)
                u,w = rot @ x,rot @ y
                def margin(n):
                    return min(n.dot(c)-abs(n.dot(r))-abs(n.dot(s)) for c,r,s in rings)
                gap = max(margin(u),margin(-u),margin(w),margin(-w))-.048
                for sign in (-1,1):
                    diagonal = u+sign*w
                    gap = max(gap,(max(margin(diagonal),margin(-diagonal))-.095)*.707)
                penalty = 700*max(0,.012-gap)**2+.000004*a*a
                joint = relative @ (fist+turn(line,a) @ elbow-chest)
                outside = max(abs(joint.x)-.274,abs(joint.y)-.171,abs(joint.z+.118)-.165)
                penalty += 300000*max(0,.009-outside)**2
                if name in HEIGHT and 49 <= f <= 64 and not clear_sleeve(metal,solved,k,a):
                    penalty += 160 if f<=52 else 4
                lower = rot.inverted() @ solved['elbow.'+k][1]
                point = rot.inverted() @ elbow
                def transition(item):
                    cost,_,q,p = item
                    if q is None:
                        return cost
                    delta = 1-abs(q.dot(lower))
                    travel = (point-p).length_squared
                    return cost+90*delta+18000*delta**2+240*travel+16000*travel**2
                previous = min(bends[k].values(),key=transition)
                options[a] = (transition(previous)+penalty,previous[1]+[a],lower,point)
            bends[k] = options
    result = {k:paths[0][1] for k,paths in bends.items()}
    for k in 'lr':
        lower = []
        for row,a in zip(samples,result[k]):
            axis = (row['wrist.'+k][0]-row['arm.'+k][0]).normalized()
            lower.append(turn(axis,a) @ row['elbow.'+k][1])
        result['w'+k] = []
        for i,q in enumerate(lower):
            # Soften cuff twist without losing the shaft centre or extending the arm.
            soft = q.copy()
            for j in (1,2,3,4):
                a,b = lower[max(0,i-j)],lower[min(len(lower)-1,i+j)]
                soft = soft.slerp(a.slerp(b,.5),.78/j)
            axis = samples[i]['hammer'][1] @ Z
            normal = soft @ Z
            square = normal-axis*normal.dot(axis)
            desired = normal.rotation_difference(square).slerp(rig.I,.45) @ soft
            offset = q.inverted() @ desired
            if offset.w < 0:
                offset.negate()
            weight = scalar(i,(0,0),(4,1),(len(lower)-5,1),(len(lower)-1,0))
            result['w'+k].append(rig.I.slerp(offset,min(weight,.77/max(.01,offset.angle))))
    return grip_path(samples,result,name)


def grip_path(samples, result, name):
    """Plan both wrist rotations together along the two forearm paths."""
    import numpy as np
    history = []
    for i,row in enumerate(samples):
        shaft = row['hammer'][1] @ Z
        separation = (row['wrist.r'][0]-row['wrist.l'][0]).length
        choices = []
        for k in 'lr':
            line = (row['wrist.'+k][0]-row['arm.'+k][0]).normalized()
            lower = turn(line,result[k][i]) @ row['elbow.'+k][1]
            soft = lower @ result['w'+k][i]
            options = []
            for direction in (v(1,0,0),Y,Z):
                normal = soft @ direction
                goal = normal.rotation_difference(shaft if normal.dot(shaft)>0 else -shaft)
                for fraction in (0,.34,.65,.85,1):
                    if not fraction and direction!=Z:
                        continue
                    q = rig.I.slerp(goal,fraction) @ soft
                    offset = lower.inverted() @ q
                    if offset.w<0:
                        offset.negate()
                    limit = scalar(i,(0,0),(5,.95),(len(samples)-6,.95),(len(samples)-1,0))
                    offset = rig.I.slerp(offset,min(1,limit/max(.001,offset.angle)))
                    q = lower @ offset
                    x,y,z = q.inverted() @ shaft
                    radius = rig.P*(2*abs(x)+2*abs(y)+1.25*abs(z))
                    cost = offset.angle**2+2*(1-abs(q.dot(soft)))
                    options.append((q,offset,radius,cost))
            choices.append(options)
        pairs = [(a,b) for a in choices[0] for b in choices[1]]
        costs = np.array([a[3]+b[3]+1e6*max(0,a[2]+b[2]+.001-separation)**2 for a,b in pairs])
        # Allow the fists to meet on an oblique face during a change of grip.
        # Test the three face normals from each box as well as the shaft.
        if separation < .39 and name not in HEIGHT:
            axes = np.array([[list(option[0].to_matrix()) for option in hand]
                             for hand in choices])
            extent = rig.P*np.array([2,2,1.25])
            projections = np.abs(np.einsum('aij,bik->abjk',*axes))
            projected = separation*np.abs(np.einsum('haij,i->haj',axes,tuple(shaft)))
            margin = np.maximum((projected[0,:,None,:]-extent-projections@extent).max(axis=2),
                                (projected[1,None,:,:]-extent-projections.transpose(0,1,3,2)@extent).max(axis=2))
            costs = np.array([a[3]+b[3] for a,b in pairs])
            costs += 3e7*np.maximum(0,.0007-margin.ravel())**2
        current = np.array([[tuple(a[0]),tuple(b[0])] for a,b in pairs])
        parent = None
        if i:
            delta = 1-np.abs(np.einsum('ijk,ljk->ilj',current,previous))
            transitions = total + (160*delta+8000*delta**2).sum(axis=2)
            parent = transitions.argmin(axis=1)
            costs += transitions.min(axis=1)
        history.append((pairs,parent))
        total,previous = costs,current
    j = total.argmin()
    for i in reversed(range(len(history))):
        pairs,parent = history[i]
        for k,choice in zip('lr',pairs[j]):
            result['w'+k][i] = choice[1]
        if i:
            j = parent[j]
    if name not in HEIGHT:
        ease_grip(samples,result)
    return result


def ease_grip(samples,result):
    """Relax the box-face transitions while maintaining a separating plane."""
    axes = (v(1,0,0),Y,Z)
    sizes = (2*rig.P,2*rig.P,1.25*rig.P)
    def separate(delta, pair):
        basis = [tuple(q @ a for a in axes) for q in pair]
        for axis in basis[0]+basis[1]:
            radius = sum(abs(axis.dot(a))*size for box in basis for a,size in zip(box,sizes))
            if abs(delta.dot(axis)) > radius+.0002:
                return True
        return False
    lower = []
    hands = []
    for i,row in enumerate(samples):
        forearms = []
        for k in 'lr':
            axis = (row['wrist.'+k][0]-row['arm.'+k][0]).normalized()
            forearms.append(turn(axis,result[k][i]) @ row['elbow.'+k][1])
        lower.append(forearms)
        hands.append([q @ result['w'+k][i] for q,k in zip(forearms,'lr')])
    for _ in range(10):
        for i in range(1,len(samples)-1):
            row = samples[i]
            delta = row['wrist.r'][0]-row['wrist.l'][0]
            goal = [a.slerp(b,.5) for a,b in zip(hands[i-1],hands[i+1])]
            for j,k in enumerate('lr'):
                for amount in (.78,.35,.12,.04):
                    trial = hands[i].copy()
                    trial[j] = trial[j].slerp(goal[j],amount)
                    offset = lower[i][j].inverted() @ trial[j]
                    if offset.w < 0:
                        offset.negate()
                    if offset.angle <= .95 and separate(delta,trial):
                        hands[i] = trial
                        result['w'+k][i] = offset
                        break


def setup():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.world = bpy.data.worlds.new('Studio')
    scene.world.color = (.29,.34,.41)
    scene.view_settings.view_transform = 'Standard'
    scene.view_settings.exposure = .6
    scene.render.fps = 80
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.shading.show_shadows = True
    scene.display.shading.shadow_intensity = .22
    scene.display.render_aa = 'FXAA'
    scene.render.resolution_x,scene.render.resolution_y = 960,540
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 10
    controls = rig.armature(scene)
    target,_ = stage(scene)
    for obj in scene.objects:
        if obj.name.startswith('Plate') and not obj.parent:
            if obj.location.z < 0:
                obj.color = (.56,.63,.71,1)
            elif 0 < obj.location.z < .003:
                obj.location.z = .006
                obj.color = (.29,.36,.44,1)
                for i in (0,1):
                    if obj.dimensions[i] < .05:
                        obj.scale[i] *= 2
    controls.hide_set(True)
    controls.hide_render = True
    return scene,target


def side_view(camera,name,target,world):
    # Offset the left profile so the dummy does not mask a full leg.
    side = yaw(-24 if name=='left' else 0)
    points = [target]
    for frame in world:
        tracks = frame['tracks']
        for key in ('butt','centre','tip','head','hips'):
            points.append(Vector(tracks[key][:3]))
        points.append(1.65*Vector(tracks['centre'][:3])-.65*Vector(tracks['tip'][:3]))
    points = [side.inverted() @ p for p in points]
    y = (min(p.y for p in points)+max(p.y for p in points))/2
    eye = Vector((-7.6,y,1.86))
    camera.location = side @ eye
    camera.rotation_quaternion = side @ Vector((7.6,0,-.52)).to_track_quat('-Z','Y')
    width = max((abs(p.y-y)+.35)/(p.x-eye.x) for p in points)
    camera.data.lens = min(36,17/width)


def enemy(name):
    return v(-.24,3.61,0) if name in HEIGHT else v(0,RADIUS,0)


def camera(scene):
    over = scene.camera = scene.objects['Over']
    eye = v(-3,-3.1,3.12)
    over.rotation_quaternion = (v(0,5,1.62)-eye).to_track_quat('-Z','Y')
    over.data.sensor_fit = "VERTICAL"
    over.data.angle_y = math.radians(70)
    return over,eye


def build(name,mode):
    folder = OUT/name
    folder.mkdir(parents=True,exist_ok=True)
    scene,dummy = setup()
    air = name in HEIGHT
    target = enemy(name)
    curves = drawing(name)
    end, hits, _ = score(name)
    first, last = hits[0][1],hits[-1][1]
    ticks = [0,2,4,6,8,10,12,first,first+1,first+2,18,end] if air else [0,3,5,first,first+1,first+3,last-1,last,last+1,last+3,end-3,end]
    scene.frame_start,scene.frame_end = 0,end*4
    over,eye = camera(scene)
    for tick in ticks:
        scene.timeline_markers.new(str(tick),frame=int(tick*4))
    elbows = arm_curves(name,curves,end)
    link = hits[-1][2]+.25
    world = []
    gaps = []
    for f in range(end*4+1):
        t = f/4
        if mode=='cache':
            scene.frame_set(f)
        solved = pose(name,curves,t,elbows)
        rig.display(solved)
        if air:
            rise = scalar(t-last+13,(13,0),(14,.81),(15,.95),(18,0),(19,.06),(20,0))
            recoil = scalar(t-last+13,(13,0),(16,1))
            dummy.location = target+v(-.56*recoil,.40*recoil,rise)
            dummy.rotation_quaternion = turn(Y,scalar(t,(8.5,0),(10,-9),(last-.5,0),(last+2,-24),(18,0)))
        else:
            recoil = scalar(t,(first,0),(first+1.5,1))
            spin = scalar(t-last+11.5,(11.5,0),(14.5,112),(17,104))
            dummy.location = target+v((.18 if name=='right' else -.18)*recoil,.09*recoil,0)
            dummy.rotation_quaternion = yaw(spin if name=='left' else -spin)
        base,q = solved['hammer']
        tracks = {k:[*solved[k][0],*solved[k][1]] for k in ('hips','chest','head','toe.l','toe.r')}
        for key,point in [('butt',Vector()),('centre',CENTRE),('tip',POINT)]:
            tracks[key] = [*(base+q @ point),*q]
        for k in 'lr':
            gaps.append(((solved['socket.'+k][0]-solved['wrist.'+k][0]).length,t,k))
        world.append(dict(tracks=tracks))
        if t==link:
            hands = {k:dict(from_butt=rig.controls()['Hand.'+k]['slide'],
                             position=list(solved['socket.'+k][0])) for k in 'lr'}
            across = solved['hips'][1].inverted() @ (base+q @ CENTRE-solved['hips'][0])
            side = 'left' if across.x>0 else 'right'
        root = solved['hips'][0].copy()
        root.z -= .56
        over.location = root+eye
        if mode=='cache':
            # Key the animator controls as well as the visible mesh cache.
            c = rig.controls()
            if not f:
                rig.initial_keys(c)
            else:
                for key in ('Pelvis','Hammer','toe.r','toe.l','PoleLeg.r','PoleLeg.l','PoleArm.r','PoleArm.l'):
                    rig.key(c[key],'location')
                for key in ('Pelvis','Waist','Chest','Look','Hammer','Wrist.l','Wrist.r'):
                    rig.key(c[key],'rotation_euler')
                for key in ('Hand.l','Hand.r'):
                    rig.key(c[key],'slide')
            for obj in [over,dummy]+[scene.objects[key] for key in solved]:
                obj.keyframe_insert('location',frame=f)
                obj.keyframe_insert('rotation_quaternion',frame=f)
        elif mode=='proof' and t in ticks:
            scene.render.filepath = str(folder/'proof'/f'{f:03}.png')
            bpy.ops.render.render(write_still=True)
    print('GAP',name,max(gaps))
    swings = list(zip(['Rise'] if air else ['Orbit I','Orbit II'],hits))
    marks = dict(tool='centre',mass='centre',swings=[dict(name=n,start=a,contact=t,end=b)
                 for n,(a,t,b) in swings],handovers=[],pins=[[4,9]] if air else [],ends=[[end,end]] if air else [[0,0],[end,end]])
    i = int(link*4)
    velocity = (Vector(world[i+1]['tracks']['hips'][:3])-Vector(world[i-1]['tracks']['hips'][:3]))*40
    pickup = dict(tick=link,hands=hands,blade_side=side,weight='left',
                  travel_blocks_per_second=velocity.xy.length,velocity=list(velocity),
                  pose=world[i]['tracks'])
    (folder/'links.json').write_text(json.dumps(pickup,indent=2))
    (folder/'marks.json').write_text(json.dumps(marks,indent=2))
    (folder/'world.json').write_text(json.dumps(world))
    (folder/'ticks.json').write_text(json.dumps(ticks))
    if mode=='cache':
        side_view(scene.objects["Side"],name,target,world)
        scene.frame_set(0)
        bpy.context.preferences.filepaths.save_version = 0
        bpy.ops.wm.save_as_mainfile(filepath=str(folder/'dance.blend'))



if __name__ == '__main__':
    mode,*names = sys.argv[sys.argv.index('--')+1:]
    for name in names or NAMES:
        build(name,mode)
    links = {n:json.loads((OUT/n/'links.json').read_text()) for n in NAMES
             if (OUT/n/'links.json').exists()}
    (OUT/'links.json').write_text(json.dumps(links,indent=2))
