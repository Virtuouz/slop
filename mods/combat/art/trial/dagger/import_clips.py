"""Compile both grips using the standard body, root and primary weapon channels."""
import json
from pathlib import Path
import struct
import sys
import tarfile

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from import_weapon import JOINTS, package, pose


def paired_clip(data, rows):
    # V2 stores three positions at full precision, the rest in millimetres.
    # V3 inserts one extra packed joint just before each frame's root travel.
    stride = (len(JOINTS) + 1) * 14 + 3 * 6 + 6
    if data[:5] != b'SLCP\x02':
        raise ValueError('expected a single grip')
    start = len(data) - stride * len(rows)
    out = bytearray(data[:start])
    out[4] = 3
    for row in rows:
        joint = pose(row, 'off', row['tracks']['hips'], True)
        end = start + stride
        out.extend(data[start:end-6])
        out.extend(struct.pack('>7h', *(round(x*1000) for x in joint[:3]),
                               *(round(x*32767) for x in joint[3:])))
        out.extend(data[end-6:end])
        start = end
    return bytes(out)


def add_grips(folder, moves, drawings):
    for move in moves:
        name = move['name']
        rows = json.loads(drawings[move.get('file', name+'.world.json')])
        if 'off' in rows[0]['tracks']:
            clip = folder/(name+'.clip')
            clip.write_bytes(paired_clip(clip.read_bytes(), rows))


def read_drawings(game):
    with tarfile.open(game/'drawings.tar.xz', 'r|xz') as bundle:
        return {entry.name: bundle.extractfile(entry).read() for entry in bundle}


if __name__ == '__main__':
    game, out = map(Path, sys.argv[1:])
    package(game, out)
    drawings = read_drawings(game)
    add_grips(out, json.loads(drawings['moves.json']), drawings)
