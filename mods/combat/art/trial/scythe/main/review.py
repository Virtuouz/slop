"""Workbench films and thumbnail sheets for the scythe phrase."""
from pathlib import Path
import subprocess
import sys

import bpy

scene = bpy.context.scene
folder = Path(bpy.data.filepath).parent


def render(name, frames):
    for f in frames:
        scene.frame_set(f)
        scene.render.filepath = str(folder/name/f'{f:04}.png')
        bpy.ops.render.render(write_still=True)


def sheets():
    sys.path.insert(0, str(Path(__file__).parent))
    from take import POSES
    poses = scene.get('poses', POSES)
    prefix = folder.name if 'poses' in scene else 'main'
    camera = scene.camera = scene.objects['Over']
    font = bpy.data.curves.new('Tick', 'FONT')
    label = bpy.data.objects.new('Tick', font)
    scene.collection.objects.link(label)
    label.parent = camera
    label.location = (-2.38, 1.12, -2)
    font.size = .15
    label.color = (.015, .025, .04, 1)
    for name in ('Poses', 'Body'):
        if name == 'Body':
            scene.world.color = (1, 1, 1)
            scene.display.shading.show_shadows = False
            scene.display.shading.light = 'FLAT'
            for o in scene.objects:
                if o.type == 'MESH':
                    o.color = (0, 0, 0, 1)
                    if (not o.parent and o.name.startswith('Plate')) or o.parent in (scene.objects['Target'], scene.objects['hammer']):
                        o.hide_render = True
        if name == 'Body':
            label.location = (-1.92, .88, -2)
        for tick in poses:
            font.body = f'{tick:g}'
            render(name, [round(tick*4)])
        crop = 'crop=400:420:82:60,' if name == 'Body' else ''
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-pattern_type', 'glob',
                        '-i', str(folder/name/'*.png'), '-vf', crop+f'tile=4x{len(poses)//4}:padding=4:color=white',
                        '-frames:v', '1', '-q:v', '2', str(folder.parent/(prefix+'-'+name+'.jpg'))], check=True)


step, *views = sys.argv[sys.argv.index('--')+1:]
if step == 'sheet':
    sheets()
else:
    for name in views or ('Over', 'Side'):
        scene.camera = scene.objects[name]
        render(name, range(0, scene.frame_end+1, int(step)))
