"""Render pose tests or real-time frames of the baked reel with Workbench."""
import json
from pathlib import Path
import sys
import bpy

scene = bpy.context.scene
out = Path(bpy.data.filepath).parent
index = json.loads((out / 'index.json').read_text())
view = sys.argv[-1]
scene.camera = scene.objects['Side' if view == 'Side' else 'Over']
if view == 'Side':
    scene.render.resolution_x = 1080
if view == 'Body':
    scene.display.shading.show_cavity = False
    scene.display.shading.light = 'FLAT'
    scene.display.shading.color_type = 'SINGLE'
    scene.display.shading.single_color = (0, 0, 0)
    scene.render.film_transparent = True
    scene.render.image_settings.color_mode = 'RGBA'
    for obj in scene.objects:
        if obj.type == 'MESH' and ((not obj.parent and not obj.modifiers) or
                                   (obj.parent and obj.parent.name in ('Target', 'hammer', 'Quake'))):
            obj.hide_render = True
for name, (start, keys) in index.items():
    if (name == 'chain') != (view == 'Chain'):
        continue
    if "--only" in sys.argv and name not in sys.argv[sys.argv.index("--only") + 1:-1]:
        continue
    folder = out / 'frames' / name / view
    folder.mkdir(parents=True, exist_ok=True)
    rate = (12 if view == "Over" else 3) if "--polish" in sys.argv else (12 if name == "chain" else 3)
    for j, t in enumerate(keys if view in ('Body', 'Poses') else range(rate * keys[-1] // 4)):
        if "--start" in sys.argv and j < int(sys.argv[sys.argv.index("--start") + 1]):
            continue
        if "--part" in sys.argv and j % 3 != int(sys.argv[sys.argv.index("--part") + 1]):
            continue
        frame = start + min(keys[-1] - 1, t if view in ('Body', 'Poses') else t * 4 / rate)
        scene.frame_set(int(frame), subframe=frame % 1)
        scene.render.filepath = str(folder / f'{j:04}.png')
        bpy.ops.render.render(write_still=True)
