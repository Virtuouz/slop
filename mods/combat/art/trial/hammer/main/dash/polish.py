"""Directional accents on the rough. Inputs are in game ticks and Blender world axes."""
import math
from mathutils import Vector, Quaternion
import hammer_rig as rig
from review import boxes, shapes, overlap


def smooth(x):
    u = min(1, max(0, x))
    return u*u*(3-2*u)


def accent(c, t, key, a, b, way):
    u = (t-a)/(b-a)
    peak = dict(left=.57, right=.37, forward=.48, back=.41)[key]
    effort = smooth((t-a+1)/(1+peak*(b-a)))*smooth((1-u)/(1-peak))
    side = way.x
    # On retreat the belt goes first. Keep the upper body over the departing toe.
    pitch = dict(forward=30, back=22, left=4, right=4)[key]
    roll = dict(forward=-13, back=14, left=29, right=-29)[key]
    q = Quaternion((pitch, roll, 0),
            math.radians(min(30, math.hypot(pitch, roll))*effort))
    turn = (side*(17-38*smooth((u-.35)/.48)) + (12 if key == 'back' else -10 if key == 'forward' else 0))*effort
    delta = Vector((side*.075, .135 if key == 'back' else -.055 if key == 'forward' else 0,
                    -.095 if key == 'forward' else -.055 if key == 'back' else -.025))*effort
    if t < 5:
        delta.z += .05*smooth((t-1.65)/.8)*smooth((4.65-t)/1.15)
    # Carry the gaze against the bank. Do not yaw the weapon or change facing.
    look = c['Look']
    nod = dict(forward=15, back=-27, left=0, right=0)[key]
    head = Quaternion((1, 0, 0), math.radians(nod*effort)) @ Quaternion((0, 1, 0), math.radians(side*16*effort))
    look.rotation_euler = (head @ rig.rotation(look)).to_euler('XYZ', look.rotation_euler)
    return q, turn, delta


def skate(c, t, key, i, a, b, joint, side, toe):
    # Poses at maximum extension relative to the leg socket. Push away from
    # the destination with the outside leg, fold the catching leg underneath.
    if not a < t < b:
        return
    sign = rig.SIDES[side]
    poses = {
        'forward': ((.12, -.35, .22), (.09, .65, .095)),
        'back': ((.24, .32, .19), (-.24, -.59, .085)),
        'left': ((.43, .06, .22), (-.59, -.19, .085)),
        'right': ((.59, .19, .095), (-.39, -.15, .24)),
    }
    x, y, z = poses[key][int(side == 'r')]
    if i == 2 and key == 'back':
        x, y, z = (.26, .39, .15) if side == 'l' else (-.26, -.54, .18)
    if i == 2 and key == 'forward':
        x, y, z = (.08, .60, .10) if side == 'l' else (-.12, -.37, .19)
    if i == 2 and side == 'r' and key in ('forward', 'right'):
        # Retain the high counterweight before driving the right knee down.
        z += .21
        y -= .13
    u = (t-a)/(b-a)
    reach = smooth((u-.23)/.31)*smooth((.88-u)/.32)
    goal = Vector((joint.x+x, joint.y+y, z))
    toe.location += (goal-rig.at(toe))*reach
    pole = c['PoleLeg.'+side]
    pole.location += Vector((sign*.38, -.18, .16))*reach


def pivot(c, t, joint):
    # Turn the knee plane around the fixed ball of the boot.
    weight = smooth((t-38)/3)*smooth((46.5-t)/2.5)
    if weight:
        pole = c['PoleLeg.r']
        axis = joint-rig.at(c['toe.r'])
        q = Quaternion(axis, math.radians(35*weight))
        rig.transform(pole, joint+q @ (rig.at(pole)-joint))


def reactions(samples):
    """Check drum boxes throughout each active window before allowing a recoil."""
    drum = [p for p in shapes('hammer') if p[0].z >= 1]
    wood = list(shapes('Target'))
    idle = samples[0]['Target']
    hits = []
    # Indices are twelfths of a game tick. Reaction ranges end at the
    # following window, so a miss holds the previous resting transform.
    original = {j: row['Target'] for j, row in samples.items()}
    for start, end, beat, stop in ((88, 112, 96, 248), (248, 268, 256, 488), (488, 512, 496, 673)):
        body = boxes(idle, wood)
        contact = next((j for j, row in samples.items() if start <= j <= end and
                        any(overlap(p, block) for p in boxes(row['hammer'], drum) for block in body)), None)
        hits.append(None if contact is None else round(contact/12, 3))
        origin = samples[start]['Target']
        delay = max(0, (contact or beat)-beat)
        for j, row in samples.items():
            if start <= j < stop:
                if contact is None:
                    row['Target'] = idle
                else:
                    source = max(start, j-delay)
                    reaction = original.get(source, original.get(source-1))
                    row['Target'] = [v+x-y for v, x, y in zip(reaction[:3], idle, origin)]+reaction[3:]
        if stop < 673:
            idle = samples[stop-2]['Target']
    return hits
