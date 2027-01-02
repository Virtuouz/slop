"""Check the rendered joints and grip travel at 80 Hz in the baked takes."""
from pathlib import Path
import sys
import math

import bpy
from mathutils import Vector


def angle(a, b):
    return math.degrees(2*math.acos(min(1, abs(a.normalized().dot(b.normalized())))))


root = Path(sys.argv[-1])
lines = ['move hand | peak reach | socket miss | wrist from forearm | fist turn/frame | elbow turn/frame | slide/frame']
for name in ('forward','back','crouch','jump','sprint'):
    bpy.ops.wm.open_mainfile(filepath=str((root/name/(name+'.blend')).resolve()))
    scene = bpy.context.scene
    objects = scene.objects
    for side in ('.l','.r'):
        samples = []
        for i in range(scene.frame_end+1):
            scene.frame_set(i)
            hand = objects['wrist'+side]
            elbow = objects['elbow'+side].rotation_quaternion.copy()
            fist = hand.rotation_quaternion.copy()
            staff = objects['hammer']
            axis = staff.rotation_quaternion @ Vector((0,0,1))
            offset = hand.location-staff.location
            slide = offset.dot(axis)
            miss = (offset-axis*slide).length
            reach = (hand.location-objects['arm'+side].location).length
            samples.append((reach,miss,angle(elbow,fist),angle(last_fist,fist) if i else 0,
                            angle(last_elbow,elbow) if i else 0,abs(slide-last_slide) if i else 0))
            last_fist,last_elbow,last_slide = fist,elbow,slide
        peaks = []
        for values in zip(*samples):
            peak = max(values)
            peaks.append(f'{peak:.6f} at {values.index(peak)/4:g}')
        lines.append(' | '.join([name+side,*peaks]))
print(*lines,sep='\n')
(root/'grips.txt').write_text('\n'.join(lines)+'\n')
