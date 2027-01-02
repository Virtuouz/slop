"""Portable Java block studies. JSON by default. Optional structure output via nbtlib."""
import argparse
import json
from collections import Counter
from pathlib import Path

DIRECTIONS = ["north", "east", "south", "west"]
NAMES = ("chair", "desk", "table", "washstand", "bookcase", "chandelier", "wall")


def make(name, turns=0):
    blocks = {}

    def put(x, y, z, block, **props):
        for _ in range(turns % 4):
            x, z = -z, x
        if "facing" in props:
            props["facing"] = DIRECTIONS[(DIRECTIONS.index(props["facing"]) + turns) % 4]
        if turns % 2 and props.get("axis") in ("x", "z"):
            props["axis"] = "z" if props["axis"] == "x" else "x"
        if (x,y,z) in blocks:
            raise ValueError(f"Overlapping placement at {x,y,z}")
        blocks[x,y,z] = {"Name": "minecraft:" + block}
        if props:
            blocks[x,y,z]["Properties"] = props

    if name == "chair":
        put(0,0,0,"spruce_stairs", facing="north",half="bottom",shape="straight",waterlogged="false")
    elif name in ("desk","washstand"):
        for x in (0,2):
            put(x,0,0,"barrel",facing="south",open="false")
        if name == "desk":
            put(1,0,0,"spruce_slab",type="top",waterlogged="false")
            put(0,1,0,"lantern",hanging="false",waterlogged="false")
            put(2,1,0,"white_carpet")
        else:
            put(1,0,0,"water_cauldron",level="3")
            put(2,1,0,"flower_pot")
    elif name == "table":
        for x in range(5):
            if x in (0,4):
                put(x,0,0,"stripped_spruce_log",axis="y")
            else:
                put(x,0,0,"spruce_slab",type="top",waterlogged="false")
        put(4,1,0,"flower_pot")
    elif name == "bookcase":
        for x in range(3):
            for y in range(3):
                if x != 1:
                    put(x,y,0,"spruce_log",axis="y")
                else:
                    put(x,y,0,"flower_pot" if y == 1 else "bookshelf")
            put(x,3,0,"spruce_slab",type="bottom",waterlogged="false")
    elif name == "chandelier":
        put(0,2,0,"chain",axis="y",waterlogged="false")
        put(0,1,0,"stripped_dark_oak_log",axis="y")
        for x,z in ((1,0),(-1,0),(0,1),(0,-1)):
            put(x,1,z,"stripped_dark_oak_log",axis="x" if x else "z")
            put(x,0,z,"lantern",hanging="true",waterlogged="false")
    elif name == "wall":
        for x in range(13):
            for y in range(7):
                if 8 <= x <= 10 and 2 <= y <= 4:
                    continue
                material = "stone_bricks"
                if x == 3 and 2 <= y <= 5 or y == 1 and 2 <= x <= 4:
                    material = "stone"
                if y == 0 and x in (2,3):
                    material = "mossy_stone_bricks"
                put(x,y,0,material)
                if x in (0,6,12):
                    put(x,y,1,"andesite")
    else:
        raise ValueError(name)
    axes = list(zip(*blocks))
    size = [max(a)-min(a)+1 for a in axes]
    items = [{"pos":[v-min(a) for v,a in zip(p,axes)],**state}
             for p,state in sorted(blocks.items(),key=lambda e:e[0][1])]
    return {"piece":name,"front":DIRECTIONS[(2+turns)%4],"size":size,
            "counts":dict(Counter(t["Name"] for t in items)), "blocks":items}


def export(data, path, version):
    import nbtlib as n
    palette, entries = [], []
    for b in data["blocks"]:
        state = {k:v for k,v in b.items() if k != "pos"}
        if state not in palette:
            palette.append(state)
        entries.append(n.Compound({"pos":n.List[n.Int](b["pos"]),
                                   "state":n.Int(palette.index(state))}))
    states = []
    for item in palette:
        tag = n.Compound({"Name":n.String(item["Name"])})
        if "Properties" in item:
            tag["Properties"] = n.Compound({k:n.String(v) for k,v in item["Properties"].items()})
        states.append(tag)
    n.File({"DataVersion":n.Int(version), "size":n.List[n.Int](data["size"]),
            "palette":n.List[n.Compound](states), "blocks":n.List[n.Compound](entries),
            "entities":n.List[n.Compound]()},gzipped=True).save(str(path))


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("name", choices=NAMES)
    p.add_argument("--turns", type=int, choices=range(4),default=0)
    p.add_argument("--nbt", type=Path)
    p.add_argument("--data-version",type=int)
    args = p.parse_args()
    data = make(args.name,args.turns)
    if args.nbt:
        if not args.data_version or args.data_version < 1:
            p.error("Supply the target Java DataVersion from a matching structure.")
        if args.nbt.exists():
            p.error("Choose a new output path.")
        export(data,args.nbt,args.data_version)
    print(json.dumps(data,indent=2))
