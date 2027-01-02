"""Quarter-tick extrema of solved world joints. Print the first tied sample."""
import json
from math import atan2, degrees, dist
from pathlib import Path
import sys

root = Path(sys.argv[1])
print('| Move | Low head | High head | Widest stance | Largest lean |')
print('|---|---|---|---|---|')
for name in ('forward', 'back', 'crouch', 'jump', 'sprint'):
    samples = json.loads((root/name/'world.json').read_text())
    values = []
    for frame in samples:
        joints = frame['tracks']
        head, hips = joints['head'], joints['hips']
        stance = dist(joints['toe.l'][:2], joints['toe.r'][:2])
        lean = degrees(atan2(dist(head[:2], hips[:2]), head[2]-hips[2]))
        values.append((head[2], head[2], stance, lean))
    cells = []
    for column, pick in zip(zip(*values), (min, max, max, max)):
        v = pick(column)
        i = next(i for i, val in enumerate(column) if abs(v-val) < 1e-6)
        cells.append(f'{v:.3f} @ {i/4:g}')
    print('|', name, '|', ' | '.join(cells), '|')
