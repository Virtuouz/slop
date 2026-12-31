"""Run the offline bend_cut exchange after :mods:combat:prepareSketch."""
import argparse
from hashlib import sha256
import json
import os
from pathlib import Path
import subprocess
import sys

from kit import ROOT
from kit.export import CLASSPATH

ART = Path(__file__).resolve().parent


def run(*args, **options):
    print("+", *args, flush=True)
    subprocess.run(args, check=True, **options)


def film(folder, ffmpeg, side):
    if sorted((folder/"frames").glob("cut-*.png")) != [
            folder/"frames"/f"cut-{i:04d}.png" for i in range(0, 273, 2)]:
        raise ValueError("expected Cycles frames 0000, 0002, ... 0272")
    encode = ["-c:v", "libx264", "-crf", "18", "-pix_fmt", "yuv420p"]
    run(ffmpeg, "-v", "error", "-framerate", "40", "-pattern_type", "glob",
        "-i", "frames/cut-*.png", *encode, "blender.mp4", cwd=folder)
    for name, title in (("left", "BLENDER    /    RIGID"), ("right", "PACKED    /    KIT")):
        (folder/f"{name}.srt").write_text(f"1\n00:00:00,000 --> 00:00:04,000\n{title}\n")
    # Preview writes all quarter ticks at 20 fps. Select the same samples as Cycles.
    style = "FontName=DejaVu Sans,FontSize=10,Bold=1,Outline=0,MarginV=18"
    filters = ("[0:v]crop=952:720,scale=640:484[left];"
               "[1:v]select='not(mod(n,2))',settb=1/40,setpts=N,"
               f"crop=360:272:{0 if side else 360}:0,scale=640:484[right];"
               + "".join(f"[{side}]setsar=1,pad=640:720:0:118:0x101925,"
                         f"subtitles={side}.srt:force_style='{style}'[{side}film];"
                         for side in ("left", "right"))
               + "[leftfilm][rightfilm]hstack=shortest=1")
    run(ffmpeg, "-v", "error", "-i", "blender.mp4", "-i", "returned/quarter.mp4",
        "-filter_complex", filters, "-r", "40", *encode, "pair.mp4", cwd=folder)


def check_marks(folder):
    def read(path):
        return json.loads(path.read_text())

    control = folder/"control/data/sketch/slop_combat"
    returned = folder/"returned/data/sketch/slop_combat"
    for file in ("graph/cut.json", "profile/cut.json"):
        if read(control/file) != read(returned/file):
            raise ValueError(f"{file} changed during the fixed-clock edit")
    for name in ("control", "returned"):
        source = read(folder/name/"source/sketch/cut.gltf")["extras"]["slop_support"]
        packed = read(folder/name/"data/sketch/slop_combat/support/cut.json")["art"]
        for key in ("entries", "spans", "sockets", "root", "strike", "solid"):
            if source[key] != packed[key]:
                raise ValueError(f"{name} lost {key} in support bake")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, help="fresh output directory")
    parser.add_argument("--side", action="store_true", help="use the side panel instead of rear")
    args = parser.parse_args()
    if not CLASSPATH.exists():
        parser.error("prepare :mods:combat:prepareSketch first")
    folder = args.folder.resolve()
    if folder.exists():
        parser.error(f"refusing to overwrite {folder}")
    blender = os.getenv("BLENDER", "blender")
    ffmpeg = os.getenv("FFMPEG", "ffmpeg")
    os.environ["FFMPEG"] = ffmpeg
    os.environ["SKETCH_SWORD_PROBES"] = "1"
    for key in ("SLOP_STUDY", "SKETCH_REVIEW", "SKETCH_CONTACTS", "SKETCH_ZOOM", "SKETCH_REAR"):
        os.environ.pop(key, None)
    python = [sys.executable, "-B"]
    exchange = [*python, ART/"exchange.py", ART/"test/bend_cut.py", "arch"]
    compare = [*python, ART/"deviation.py"]
    run(*exchange, folder)
    manifest = dict(source=subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT,
                                                   text=True).strip(),
                    changes=subprocess.check_output(["git", "status", "--short"], cwd=ROOT,
                                                    text=True).splitlines(),
                    item="minecraft:iron_sword study", rig="sketch:player",
                    model="StudySword / rigid exchange boxes", hand="right", carry=0,
                    grip="fixed main, zero offset, left free", calibration="slop_combat:straight_sword",
                    input="offline, no taps, ticks 0..68", nodes=["sketch:cut / cut"],
                    packs="isolated sketch only", move="test/bend_cut.py arch",
                    control="fighter.gltf", edit="arch.blend -> edited.gltf",
                    camera="side" if args.side else "rear",
                    actions="actions.json", fps=80, step=2, render="Cycles CPU 720p 4 samples",
                    export="glTF separate, scene, Y up, linear, every frame",
                    blender=subprocess.check_output([blender, "--version"], text=True).splitlines()[:6],
                    scripts={p.name: sha256(p.read_bytes()).hexdigest() for p in
                             (ART/"blender_cut.py", ART/"kit/interchange.py", ART/"exchange.py",
                              ART/"kit/Preview.java", ART/"deviation.py", Path(__file__))})
    (folder/"manifest.json").write_text(json.dumps(manifest, indent=2))
    run(*exchange, folder/"control", "--take", folder/"fighter.gltf")
    run(*compare, folder/"fighter.gltf", folder/"control")
    print(manifest["blender"][0], flush=True)
    print("Blender output in", folder/"blender.log", flush=True)
    with (folder/"blender.log").open("w") as log:
        run(blender, "--background", "--factory-startup", "--threads", "6",
            "--python-exit-code", "1", "--python", ART/"blender_cut.py", "--", folder,
            *(["--side"] if args.side else []), stdout=log, stderr=subprocess.STDOUT)
    run(*compare, folder/"fighter.gltf", folder/"control", "--probes", folder/"import.json")
    run(*exchange, folder/"returned", "--take", folder/"edited.gltf")
    run(*compare, folder/"edited.gltf", folder/"returned", "--probes", folder/"probes.json")
    check_marks(folder)
    film(folder, ffmpeg, args.side)


if __name__ == "__main__":
    main()
