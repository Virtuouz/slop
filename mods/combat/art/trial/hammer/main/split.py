"""Blender 4.3, open the cached Fast take and pass a fresh output directory."""
import json
from pathlib import Path
import sys

import bpy
from mathutils import Matrix

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[2])]
import hammer_rig as rig
from take import v, sample, fold, yaw, midpoint, limit, Z
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, convert
from kit.hammer_lift import setup
from hammer_bake import evaluate
from bake import write
from pack import drawing


def recover(scene):
    """Keep the drum behind. Gather the boots while turning under the handle."""
    c = rig.controls()
    scene.frame_set(0)
    rest = rig.pose()
    scene.frame_set(192)
    first = rig.pose()
    scene.objects['Controls'].animation_data_clear()
    belt = rig.rotation(c["Pelvis"])
    slide = c["Hand.r"]["slide"]
    for f in range(1, 57):
        t = f/4
        u = (t/14)**2*(3-2*t/14)
        root = v(0, .61+.16*u, 0)
        hip = (first['hips'][0]-first['root'][0]).lerp(rest['hips'][0], u)
        pelvis = belt.slerp(rest['hips'][1], u)
        chest = yaw(124+164*u) @ fold(-5+13*u)
        waist = first['waist'][1].slerp(rest['waist'][1], u)
        look = first['head'][1].slerp(rest['head'][1], u)
        for name, q in [('Waist', waist), ('Chest', chest), ('Look', look)]:
            c[name].rotation_euler = q.to_euler()
        for s, sign in rig.SIDES.items():
            toe = first['toe.'+s][0]
            w = max(0, min(1, (t-(0 if sign < 0 else 6))/6))
            foot = toe.lerp(v(0, .77, 0)+rest['toe.'+s][0], w*w*(3-2*w))
            foot.z += .4*w*(1-w)
            rig.transform(c['toe.'+s], foot)
            rig.transform(c['PoleLeg.'+s], root+yaw(-36*.32*u) @ v(sign*.64, .95, .25))
            rig.transform(c['PoleArm.'+s], root+hip+chest @ v(sign*.91, -.35, .05))
        rig.transform(c['Travel'], root)
        rig.transform(c['Pelvis'], hip, pelvis)
        neck = root+hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
        shoulders = {s: neck+chest @ rig.pixels(5*s, 2, 0) for s in (-1, 1)}
        q = first['hammer'][1].slerp(rest['hammer'][1], u)
        axis = q @ Z
        grip, span = sample([(0, slide, .04), (6, -.55, .035), (10, -.49, .06), (12, -.23, .14), (14, 0, .165)], t)
        start = first['wrist.r'][0]-first['root'][0]
        end = rest['wrist.r'][0]
        goal = root+start.lerp(end, u)+v(0, 0, .05*4*u*(1-u))
        weight, = sample([(0, 0), (3, 1), (11, 1), (14, 0)], t)
        goal = goal.lerp(neck+chest @ v(0, .44, -.20), weight)
        release = sample([(0, 1), (7, 1), (13, 0)], t)[0]
        mid = midpoint(goal-axis*span, axis, span, shoulders, release > 0)
        rig.transform(c['Hammer'], mid+axis*(span-grip), q)
        c['Hand.r']['slide'] = grip
        c['Hand.l']['slide'] = grip-2*span
        c['Hand.l']['free'] = int(release > 0)
        left = shoulders[1]
        offset = first['wrist.l'][0]-first['arm.l'][0]
        rig.transform(c['Hand.l'], left+limit((mid-axis*span-left).lerp(offset, release)))
        yield rig.pose()


def split(dest):
    scene = bpy.context.scene
    assert scene.frame_end == 336 and scene['slop_rig'] == 'hammer-2'
    scene['slop_frames'] = '{}'
    aliases, _ = setup(scene)
    names = {k: aliases.get(k, k) for k in [*JOINTS, *OPTIONAL, *PROBES]}
    full = [evaluate(scene, f, names, True) for f in range(337)]
    tail = []
    axes = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
    audit = []
    for pose in recover(scene):
        audit.append(dict(frame=len(audit)+193, tracks={k: [*v, *q] for k, (v, q) in pose.items()}))
        row = {}
        for name, target in names.items():
            pos, turn = pose[target]
            mat = axes @ turn.to_matrix()
            q = (mat if name == 'hammer' else mat @ axes.transposed()).to_quaternion()
            row[name] = [*(axes @ pos), q.x, q.y, q.z, q.w]
        tail.append(row)
    dest.mkdir(parents=True, exist_ok=True)
    write(dest/'exit/bake/world.json', audit)
    for name, rows in [('main', full[:193]+tail), ('main_slam', full[172:])]:
        origin = rows[0]['travel'][:3]
        rows = [{k: [*(a-b for a, b in zip(v, origin)), *v[3:]] for k, v in r.items()} for r in rows]
        _, _, marks = drawing(name)
        write(dest/(name+'.gltf'), convert(rows, 4, marks, shaft_grip=True))
        write(dest/(name+'.json'), rows)


if __name__ == '__main__':
    split(Path(sys.argv[-1]))
