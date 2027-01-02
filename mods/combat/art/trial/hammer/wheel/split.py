"""Run in Blender on a folder holding wheel/master.blend, a cached 80 Hz hammer-2 scene.

blender -b --factory-startup --python-exit-code 1 -P split.py -- SCENES DEST
Writes DEST/wheel.gltf and DEST/cuts.json. No fit. The scene keeps its Action."""
import json
from pathlib import Path
import sys

import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent/"light"))
import split as light
from bake import write

light.NODES = {"wheel": ["wheel"]}

if __name__ == "__main__":
    base, dest = (Path(p).resolve() for p in sys.argv[sys.argv.index("--")+1:])
    dest.mkdir(parents=True)
    spec = light.split(base, dest, "wheel")
    # The scene is open after the split: the flight it was drawn for goes with the marks.
    spec["flight"] = json.loads(bpy.context.scene["slop_cut"])["flight"]
    write(dest/"cuts.json", {"wheel": spec})
