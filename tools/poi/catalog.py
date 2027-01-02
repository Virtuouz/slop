#!/usr/bin/env python3
"""The families of places that exist, what they have in common and what is missing.

python3 tools/poi/catalog.py                 a table of all
python3 tools/poi/catalog.py similar <id>    the nearest to one, and why
python3 tools/poi/catalog.py gaps            what there is little of
python3 tools/poi/catalog.py check           refuses a near copy or a brief with a word nobody knows; exit code 1
"""

import gzip
import itertools
import json
import re
import sys
from collections import Counter
from pathlib import Path

FAMILIES = Path(__file__).resolve().parents[2] / "mods/places/families"
VOCABULARY = json.loads((Path(__file__).parent / "vocabulary.json").read_text())
# Above these a family is a variation of the other. To be set again from pairs that people judge.
TOO_NEAR, NEAR = 0.75, 0.6
# How much each trait counts. What a player does counts twice as much as what the place looks like.
PLAY = {"activity": 2, "combat": 1, "occupants": 1.5, "rooms": 2.5, "site": 1, "scale": 1, "levels": 1}
LOOKS = {"materials": 1.5, "roof": 1, "outside": 2, "drawing": 6}
# The land itself, and what lies about everywhere.
PLAIN = {"air", "dirt", "grass_block", "coarse_dirt", "dirt_path", "lantern", "podzol", "rooted_dirt", "chest", "barrel"}


def load():
    found = {}
    for path in sorted(FAMILIES.glob("*/brief.json")):
        brief = json.loads(path.read_text())
        found[brief["id"]] = traits(brief, path.parent / "pack")
    return found


def files(pack, kind):
    return [json.loads(p.read_text()) for p in sorted(pack.glob(f"data/*/{kind}/**/*.json"))]


def traits(brief, pack):
    """What the brief says, and what the pack shows; names of things that only this family has don't count as alike."""
    pois = files(pack, "slop_poi/poi")
    purposes = files(pack, "slop_poi/purpose")
    styles = files(pack, "slop_poi/style")
    rooms = {r["id"].split("/")[-1].split(":")[-1] for p in purposes for group in p.get("rooms", {}).values() for r in group}
    floors = [p.get("floors", {}) for p in pois]
    blocks = [s["blocks"] for s in styles]
    return {
        "brief": brief, "activity": brief.get("activity"), "combat": brief["combat"], "occupants": brief.get("occupants"),
        "site": brief["site"], "scale": brief["scale"], "rooms": rooms,
        "levels": (max([f.get("up", {}).get("max", 0) for f in floors] or [0]), max([f.get("down", {}).get("max", 0) for f in floors] or [0])),
        "materials": {c["id"].split(":")[1] for b in blocks for role in ("wall", "base", "trim") for c in b.get(role, [])[:1]},
        "roof": tuple(sorted({c["id"] for s in styles for c in s["roof_shapes"]} | {c["id"] for b in blocks for c in b["roof"][:1]})),
        "drawing": {b.decode() for p in pack.glob("data/*/structure/*.nbt") for b in re.findall(rb"minecraft:([a-z_]+)", gzip.decompress(p.read_bytes()))} - PLAIN if not rooms else set(),
        "outside": {t["piece"].split("/")[-1].rstrip("_0123456789") for s in styles for t in s.get("outside", {}).get("around", {}).get("things", [])},
    }


def alike(a, b):
    if isinstance(a, set):
        # A place without rooms isn't like one with them. Only what neither has isn't counted.
        return len(a & b) / len(a | b) if a or b else None
    if a is None or b is None or a == b == ():
        return None
    return float(a == b)


def similarity(a, b):
    """From 0 to 1, and the share of each trait. What neither of them has isn't counted."""
    parts = {t: (w, alike(a[t], b[t])) for t, w in {**PLAY, **LOOKS}.items()}
    counted = {t: (w, s) for t, (w, s) in parts.items() if s is not None}
    return sum(w * s for w, s in counted.values()) / sum(w for w, _ in counted.values()), counted


def nearest(families, name):
    others = [(*similarity(families[name], families[o]), o) for o in families if o != name]
    return sorted(others, key=lambda x: -x[0])


def explain(parts):
    same = [t for t, (_, s) in parts.items() if s >= 0.5]
    return "alike in " + (", ".join(same) or "nothing")


def check(families):
    wrong = []
    for name, family in families.items():
        for axis, words in VOCABULARY.items():
            said = family["brief"].get(axis)
            if said not in words:
                wrong.append(f"A-101 {name}: {axis} is {said!r}; one of {', '.join(words)}")
        for field in ("fantasy", "decision", "silhouette", "principal_room", "trace_of_use"):
            if len(family["brief"].get(field, "")) < 12 or "TODO" in family["brief"][field]:
                wrong.append(f"A-102 {name}: the brief has no {field}")
    for a, b in itertools.combinations(families, 2):
        score, parts = similarity(families[a], families[b])
        if score >= TOO_NEAR:
            wrong.append(f"A-103 {a} and {b} are {score:.2f} alike: one is a variation of the other ({explain(parts)})")
    calm = sum(f["combat"] == "none" for f in families.values())
    if len(families) >= 8 and calm * 4 < len(families):
        wrong.append(f"A-104 only {calm} of {len(families)} have no combat; a quarter should")
    return wrong


def main(args):
    families = load()
    if args[:1] == ["similar"]:
        for score, parts, other in nearest(families, args[1])[:5]:
            print(f"{score:.2f}  {other:20} {explain(parts)}" + ("  <- too near" if score >= TOO_NEAR else "  <- near" if score >= NEAR else ""))
    elif args[:1] == ["gaps"]:
        for axis, words in VOCABULARY.items():
            have = Counter(f["brief"].get(axis) for f in families.values())
            print(f"{axis:10} " + ", ".join(f"{w} {have[w]}" for w in sorted(words, key=lambda w: have[w])))
    elif args[:1] == ["check"]:
        wrong = check(families)
        print("\n".join(wrong) or f"{len(families)} families, none too near another")
        return 1 if wrong else 0
    else:
        for name, f in families.items():
            near = nearest(families, name)[:1]
            print(f"{name:20} {f['scale']:9} {f['site']:12} {str(f['activity']):11} {f['combat']:7} {str(f['occupants']):11}"
                  + (f" nearest {near[0][2]} {near[0][0]:.2f}" if near else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
