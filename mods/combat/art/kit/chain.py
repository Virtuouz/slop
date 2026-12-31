"""Play an explicit route from the table, assuming each press is buffered."""
import json
import os
import subprocess

from kit import CALIBRATION
from kit.export import DATA, java


def route(folder, nodes):
    def read(name):
        return json.loads((folder/DATA/(name+".json")).read_text())

    entry = "catch"
    for i, node in enumerate(nodes):
        kind = "heavy" if node.startswith("heavy_") else "cut"
        rules = read("profile/"+kind)["rules"]
        graph = read("graph/"+kind)
        if node not in graph["nodes"]:
            raise ValueError(f"unknown cell {node}")
        part = graph["nodes"][node]
        if not i:
            for opener in rules["openers"]:
                if opener["target"]["node"] == node:
                    entry = opener["target"]["entry"]
                    break
        # Numeric entries are already node ticks. Only names refer to clip marks.
        if isinstance(entry, str):
            art = read("support/"+part["clip"].split(":")[1])["art"]
            start = art["entries"][entry]
        else:
            start = entry
        end = part["ticks"]
        if i+1 < len(nodes):
            for link in rules["nodes"][node]["exits"]:
                if link["target"]["node"] == nodes[i+1]:
                    end, entry = link["yield_at"], link["target"]["entry"]
                    break
            else:
                raise ValueError(f"no exit from {node} to {nodes[i+1]}")
        if start >= end:
            raise ValueError(f"empty visit to {node}")
        yield node, str(start), str(end)


def film(folder, nodes, mirror=False):
    steps = [arg for visit in route(folder, nodes) for arg in visit]
    if not steps:
        raise ValueError("supply --route or define chain in the table")
    binding = json.loads((folder/DATA/"profile/cut.json").read_text())["rules"]["binding"]
    calibration = folder/DATA/"calibration"/(binding["main"].split(":")[-1]+".json")
    scale = json.loads(calibration.read_text()) if calibration.exists() else CALIBRATION
    java("Preview", folder, str(mirror), "--chain", str(scale["base"]), *steps)
    subprocess.run([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error", "-y",
                    "-i", folder/"chain.mp4", "-vf", "setpts=4*PTS", "-r", "20",
                    "-threads", "2", folder/"slow.mp4"], check=True)
    print(folder/"chain.mp4", folder/"slow.mp4")
