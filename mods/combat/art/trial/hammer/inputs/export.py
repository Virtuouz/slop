"""Blender 4.3. Export the two polish passes from their quarter-tick world caches."""
import json
from math import dist
from pathlib import Path
import sys

from mathutils import Matrix, Quaternion, Vector

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, convert, timeline
from bake import write, apply, mul
from kit.hammer_exchange import limbs, inv, sub, PARENT

axes = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
aliases = dict(travel='root', main='wrist.r', off='wrist.l', right_toe='toe.r',
               left_toe='toe.l', right_heel='heel.r', left_heel='heel.l')


def transform(row):
    result = {}
    for key in [*JOINTS, *OPTIONAL, *PROBES]:
        p = row[aliases.get(key, key.replace('_', '.'))]
        matrix = axes @ Quaternion(p[3:]).to_matrix()
        q = (matrix if key == 'hammer' else matrix @ axes.transposed()).to_quaternion()
        result[key] = [*(axes @ Vector(p[:3])), q.x, q.y, q.z, q.w]
    return result


def fit_boot(row, *, fitted=None):
    """Restore the toe when the source's elastic shins exceed the player rig."""
    from math import sin, cos
    from kit.roll import bent
    from kit import PIXEL

    def chord(k):
        y, z = bent(12, 6, k)
        return Vector((0, -y-2*sin(k), -z+2*cos(k)))*PIXEL

    lines = {s: Vector(row[foot+'_toe'][:3])-Vector(row['leg_'+s][:3])
             for s, foot in [('r', 'right'), ('l', 'left')]}
    correction = Vector((0, 0, 0))
    for _ in range(6):
        for line in lines.values():
            d = line-correction
            correction += d.normalized()*max(0, d.length-chord(.4084).length)
    for key in ('hips', 'arm_r', 'arm_l'):
        row[key][:3] = Vector(row[key][:3])+correction
    for s, line in lines.items():
        q = row['leg_'+s][3:]
        turn = Quaternion((q[3], *q[:3]))
        lo, hi = .4084, 2.6
        target = line-correction
        # At maximum reach the inverse chord has an infinite slope. Reserve up
        # to 7 mm of boot clearance so that entering extension is differentiable.
        slack = max(0, chord(lo).length - target.length)
        reach = target.length - .007 * max(0, 1 - slack / .014)**2
        for _ in range(25):
            k = (lo+hi)/2
            if chord(k).length > reach:
                lo = k
            else:
                hi = k
        top = (turn @ chord(k)).rotation_difference(target) @ turn
        if fitted is not None:
            fitted[s] = Vector(row['leg_'+s][:3]) + correction + top @ chord(k)
        for key, rot in [('leg_', top), ('knee_', top @ Quaternion((1, 0, 0), k))]:
            row[key+s][3:] = [rot.x, rot.y, rot.z, rot.w]


def export(folder):
    name = folder.name
    rows = [transform(x['tracks']) for x in json.loads((folder/'world.json').read_text())]
    if name in ('sprintjump','jump','back'):
        for row in rows:
            fit_boot(row)
    leave = json.loads((folder/'links.json').read_text())['follow_from']
    hit, = json.loads((folder/'marks.json').read_text())['swings']
    end = (len(rows)-1)/4
    supports = []
    for toe in ('right_toe', 'left_toe'):
        first = 0
        for i in range(1, len(rows)+1):
            if i == len(rows) or dist(rows[first][toe][:3], rows[i][toe][:3]) > .002:
                if i-first >= 3 and rows[first][toe][1] < .1:
                    supports.append([toe, first/4, (i-1)/4, 'pivot'])
                first = i
    spec = dict(entries=dict(catch=0), markers=dict(main_half_turn=0), patches={},
                supports=supports, danger=[hit['start'], hit['end'], hit['contact']])
    spec['yield'] = leave
    if name == 'sprintjump':
        spec['entries']['catch'] = 4.5
        for row in rows:
            row['travel'][1] = max(0, row['travel'][1])
        spec['markers'].update(launch=8, landing=28)
    if name == 'jump':
        spec['entries']['catch'] = 4
    _, _, marks = timeline(spec, end, float)
    # Split the wheel's airborne height out of the pose for collision and landing.
    if name == 'jump':
        for i in range(17, 60):
            row = rows[i]
            row['travel'][1] = max(0, min(1.25, row['hips'][1]-.60,
                *(row[side+'_'+point][1] for side in ('left','right') for point in ('toe','heel'))))
    clip = bake_rows(rows, marks)
    clip['extras']['events'] = spec
    write(HERE/(name+'.gltf'), clip)


def bake_rows(rows, marks, *, boot=False):
    end = (len(rows)-1)/4
    clip = convert(rows, 4, marks, shaft_grip=True, boot=boot)
    # Flexible Blender sleeves become fixed length model arms. Preserve the drum and
    # slide channels and reconstruct the actual fists from the model's curved limbs.
    def local(row):
        rotations = {k: row[k][3:] for k in [*JOINTS, *OPTIONAL]}
        for k, parent in PARENT.items():
            rotations[k] = mul(inv(row[parent][3:]), rotations[k])
        return rotations

    def mix(q, r, f):
        v = Quaternion((q[3], *q[:3])).slerp(Quaternion((r[3], *r[:3])), f)
        return (v.x, v.y, v.z, v.w)

    for hand in ('main', 'off'):
        offsets = []
        for i in range(int(end*16)+1):
            a, b = rows[i//4], rows[min(i//4+1, len(rows)-1)]
            f = (i%4)/4
            first, last = local(a), local(b)
            turns = {k: mix(q, last[k], f) for k, q in first.items()}
            def place(key):
                return Vector(a[key][:3]).lerp(Vector(b[key][:3]), f)
            points = limbs(turns, place('hips'))
            shoulder = place('arm_r' if hand == 'main' else 'arm_l')
            fist = Vector(points[hand+'_fist']).lerp(shoulder, .012)
            q = mix(a['hammer'][3:], b['hammer'][3:], f)
            offsets.append([i/16, *apply(inv(q), sub(fist, place('hammer'))), 0, 0, 0, 1])
        clip['extras']['slop_support']['sockets'][hand]['offset'] = offsets
    return clip


if __name__ == '__main__':
    for group, names in [('polish2', 'forward left right crouch sprint'), ('polish', 'back jump sprintjump')]:
        for name in names.split():
            print(name, flush=True)
            export(Path('build/review')/group/name)
