"""Two-bone eye rig. Solve a continuous elbow pole on the reach circle."""
import bpy
import numpy as np
from math import radians, tan
from mathutils import Vector
from kit.eye_stage import boxes, object_in, linear, scene

REAR_GRIP = .68
UPPER, LOWER = 1.0, 1.09
Z = Vector((0,0,1))


def unit(v):
    return v / np.linalg.norm(v,axis=-1,keepdims=True)


def elbows(points, shoulder, side, slam):
    delta = points-shoulder
    length = np.linalg.norm(delta,axis=1,keepdims=True)
    along = (length**2 + UPPER**2 - LOWER**2)/(2*length)
    axis = unit(delta)
    centre = shoulder+along*axis
    if np.any(abs(along) >= UPPER):
        raise ValueError("Grip outside arm reach")
    radius = np.sqrt(UPPER**2-along**2)
    out = -side*unit(np.cross([0,1,0],axis))
    down = side*np.cross(axis,out)
    angles = np.linspace(-.3,1.8,121)
    def circle(a):
        return centre[:,None]+radius[:,None]*(down[:,None]*np.cos(a)+out[:,None]*np.sin(a))
    e = circle(angles[:,None])
    x,y,z = e.transpose(2,0,1)
    u,v,w = points.T[:,:,None]
    # Intersect the forearm with the bottom frustum plane.
    slope = tan(radians(35))
    height = v-slope*w
    depth = slope*z-y
    f = np.maximum(.04,height)
    edge = side*(u*depth+x*f)/np.maximum(.05,-w*depth-z*f)
    target = np.clip((side*u+.55*f)/(-w),.12,.94)
    cost = (edge-target)**2 + 200*np.minimum(0,edge-.17)**2
    cost += 3500*np.minimum(0,depth-.125)**2 + .018*(angles-.8)**2
    # Minimise travel of the pole across the whole take.
    penalty = 4*(angles[:,None]-angles)**2
    path = []
    best = cost[0]
    for row in cost[1:]:
        options = best[:,None]+penalty
        path.append(options.argmin(axis=0))
        best = row+options.min(axis=0)
    indices = [best.argmin()]
    for prev in reversed(path):
        indices.append(prev[indices[-1]])
    kernel = np.hanning(15)
    a = np.convolve(np.pad(angles[indices[::-1]],7,mode='edge'),kernel/kernel.sum(),'valid')
    original = circle(a[:,None,None])[:,0]
    if side < 0:
        # Ease the left elbow down around carry and the slam gather only.
        t = np.arange(len(a))/12

        def ease(x):
            u = np.clip(x,0,1)
            return u*u*(3-2*u)

        carry = ease((5-t)/4) + ease((t-t[-1]+5)/4)
        gather = ease((t-28)/5)*ease((40-t)/3) if slam else 0
        a -= .16*carry + .10*gather
    return original, circle(a[:,None,None])[:,0]


def rotate(obj,q,frame):
    obj.rotation_mode = 'QUATERNION'
    obj.rotation_quaternion = -q if obj.rotation_quaternion.dot(q)<0 else q
    obj.keyframe_insert('rotation_quaternion',frame=frame)


def sleeve_clearance(collection, arm, haft):
    """Trim the view mesh against the moving sleeve without moving the grip."""
    # One closed envelope for both cuff and sleeve. Leave a millimetre
    # of clearance beyond the rendered skin, including the tapered end.
    near, far = .064, LOWER+.001
    mask = boxes(collection, arm.name+' clearance', [
        ((0,0,-(near+far)/2),(.182,.182,far-near),'bd740e')],arm)
    mask.hide_render = True
    mask.hide_set(True)
    cut = haft.modifiers.new(arm.name+' clearance','BOOLEAN')
    cut.operation = 'DIFFERENCE'
    cut.solver = 'EXACT'
    cut.object = mask


def solve(name):
    c = bpy.data.collections[name]
    c.hide_viewport = False
    drum = bpy.data.objects[name+' drum']
    poses = []
    for i in range(round(drum.animation_data.action.frame_range[1]*3)+1):
        scene.frame_set(i//3, subframe=i%3/3)
        poses.append((drum.location.copy(),drum.rotation_quaternion.normalized()))
    for suffix,side,reach in [('R',1,.425),('L',-1,REAR_GRIP)]:
        prefix = name+' '+suffix
        arm = bpy.data.objects[prefix]
        bpy.data.objects.remove(bpy.data.objects[prefix+' skin'],do_unlink=True)
        arm.animation_data_clear()
        arm.parent = None
        sleeve = boxes(c,prefix+' skin',[
            ((0,0,-(LOWER+.18)/2),(.18,.18,LOWER-.18),'bd740e'),
            ((0,0,-.1225),(.18,.18,.115),'ed9c20')],arm)
        # Taper the off-camera elbow end of the sleeve.
        for vertex in sleeve.data.vertices[:4]:
            vertex.co.x *= .65
            vertex.co.y *= .65
        sleeve_clearance(c,arm,bpy.data.objects[name+" haft"])
        hand = object_in(c,prefix+' fist',parent=drum)
        hand.location = (0,0,-reach)
        boxes(c,prefix+' glove',[((0,0,0),(.18,.18,.18),'503425')],hand)
        shoulder = object_in(c,prefix+' shoulder')
        shoulder.location = (.34*side,-.47,.28)
        arm['length'] = LOWER
        arm['upper'] = UPPER
        points = np.array([p-reach*(q@Z) for p,q in poses])
        original, joints = elbows(points, np.array(shoulder.location), side, name != "Single")
        for i,(p,e,(_,q)) in enumerate(zip(points,joints,poses)):
            # Keep the previous fist keys while changing the elbow pole.
            direction = Vector(p-original[i]).normalized()
            arm.location = Vector(p)
            arm.keyframe_insert('location',frame=i/3)
            # Minimal swing from a fixed forward frame avoids roll at the elbow.
            orientation = (-Z).rotation_difference(direction) @ Z.rotation_difference(-Z)
            adjusted = Vector(p-e).normalized()
            rotate(arm,(-Z).rotation_difference(adjusted) @ Z.rotation_difference(-Z),i/3)
            shaft = q@Z
            palm = (direction-.32*direction.dot(shaft)*shaft).normalized()
            rotate(hand,q.inverted() @ direction.rotation_difference(palm) @ orientation,i/3)
        linear([arm,hand])
    c.hide_viewport = name!='Main'
