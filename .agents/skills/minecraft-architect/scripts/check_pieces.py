"""Run with python -B check_pieces.py [--nbt] in a Python environment."""
from pathlib import Path
from tempfile import TemporaryDirectory
import sys
from pieces import NAMES, make, export


def check():
    counts = dict(zip(NAMES,[1,5,6,4,12,10,103]))
    with TemporaryDirectory() as d:
        for name in NAMES:
            ref = make(name)
            for t in range(4):
                model = make(name,t)
                assert model["size"] == (ref["size"][::-1] if t%2 else ref["size"])
                assert model["counts"] == ref["counts"]
                cells = {tuple(b["pos"]):b for b in model["blocks"]}
                assert len(cells) == len(model["blocks"]) == counts[name]
                for pos,b in cells.items():
                    assert all(0 <= a < n for a,n in zip(pos,model["size"]))
                    props = b.get("Properties",{})
                    if "facing" in props:
                        assert props["facing"] == (["north","east","south","west"] if name=="chair"
                                                    else ["south","west","north","east"])[t]
                    if b["Name"] == "minecraft:lantern":
                        x,y,z=pos
                        assert (x,y+(-1 if props["hanging"]=="false" else 1),z) in cells
                if "--nbt" in sys.argv:
                    import nbtlib
                    path = Path(d)/"sample.nbt"
                    export(model,path,3955)
                    decoded = nbtlib.load(str(path)).unpack()
                    assert decoded["size"] == model["size"]
                    assert decoded["DataVersion"] == 3955
                    assert [{"pos":b["pos"],**decoded["palette"][b["state"]]}
                            for b in decoded["blocks"]] == model["blocks"]
    print("28 orientations passed", "including NBT round trips" if "--nbt" in sys.argv else "(geometry only)")


if __name__ == "__main__":
    check()
