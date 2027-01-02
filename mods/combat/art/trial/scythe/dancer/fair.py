"""Render the two historical drawings in the current review scene."""
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE))
import dance
from dance import rig, v


def render(rough,name):
    parts,_,end = rough.phrase([name])
    scene,dummy = dance.setup()
    dummy.location = dance.enemy('left' if name=='left' else 'sprintjump')
    over,eye = dance.camera(scene)
    folder = dance.OUT/'fair'/name
    folder.mkdir(parents=True,exist_ok=True)
    for f in range(end*4):
        solved = rough.draw(rough.bridge(parts,0),f/4,False)
        rig.display(solved)
        over.location = solved['hips'][0]+eye-v(0,0,.56)
        scene.render.filepath = str(folder/f'{f:04}.png')
        bpy.ops.render.render(write_still=True)


with TemporaryDirectory() as tmp:
    for module in ('dance','poses','beats'):
        src = 'c97b9a40b:'+str(HERE.relative_to(Path.cwd())/(module+'.py'))
        dest = 'blocking' if module=='dance' else module
        Path(tmp,dest+'.py').write_bytes(subprocess.check_output(['git','show',src]))
    sys.path.insert(0,tmp)
    del sys.modules['poses']
    import blocking
    for key in ('left','sprint'):
        render(blocking,key)
