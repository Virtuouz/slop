"""Run in Blender on the cached final takes. Keep every quarter-tick world key."""
import json
from pathlib import Path
import sys
import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from split import world, setup, JOINTS, OPTIONAL, PROBES, evaluate, contacts, Motion, convert, write
from trial.scythe.main.pack import sections

VAULT = {'sprintjump-low': 'rising', 'sprintjump': 'apex', 'sprintjump-falling': 'falling'}


def export(scene, folder, dest):
    name = VAULT.get(folder.name, folder.name)
    scene['slop_frames'] = '{}'
    aliases, _ = setup(scene)
    names = {k: aliases.get(k, k) for k in JOINTS+list(OPTIONAL)+PROBES}
    rows = [evaluate(scene, f, names, True) for f in range(scene.frame_end+1)]
    lift = []
    for i, row in enumerate(rows):
        x, _, z = row['hips'][:3]
        height = 0
        if name in VAULT.values() or name == 'jump':
            height = max(0, min(row[k+'_toe'][1] for k in ('right', 'left'))-.018)
            if i >= (52 if name == 'jump' else 56) or name == 'jump' and i <= 16:
                height = 0
            lift.append([i/4, height])
        row['travel'] = [x-rows[0]['hips'][0], height, z-rows[0]['hips'][2], 0, 0, 0, 1]
    end = scene.frame_end/4
    link = json.loads((folder/'links.json').read_text())['tick']
    marks = dict(entries=dict(catch=0), cosmetic=dict(exit_move=link),
                 spans=contacts(Motion(), end, 0, end))
    rate = 4
    times = None
    if name in VAULT.values() or name == 'right':
        sys.path.insert(0, str(HERE.parent/'dancer'))
        import dance
        curves = dance.drawing(folder.name)
        elbows = dance.arm_curves(folder.name, curves, int(end))
        # Resolve the fast grip changes from the original controls halfway
        # between keys. Preserve the evaluated cache at every whole frame.
        dense = [rows[0]]
        for i, (a, b) in enumerate(zip(rows, rows[1:])):
            pose = dance.pose(folder.name, curves, (i+.5)/4, elbows)
            row = world(pose, names)
            row['travel'] = [(x+y)/2 for x, y in zip(a['travel'], b['travel'])]
            dense.extend((row, b))
        rows = dense
        if name == "right":
            # Only the first crossing needs subframes on the right orbit.
            times = [i/8 for i in range(len(dense)) if i%2 == 0 or 9 < i/8 < 10]
            rows = [dense[int(t*8)] for t in times]
        rate = 8
    clip = convert(rows, rate, marks, times=times, shaft_grip=True, boot=name in VAULT.values())
    clip['extras']['slop_support'].update(sections(name))
    if lift:
        clip['extras']['lift'] = lift
    write(dest/(name+'.gltf'), clip)


if __name__ == '__main__':
    dest = Path(sys.argv[-1]).resolve()
    dest.mkdir(exist_ok=True, parents=True)
    export(bpy.context.scene, Path(bpy.data.filepath).parent, dest)
