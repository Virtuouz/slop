"""Run after weapon_gates.py with the review folder as argument."""
import csv
import json
import math
from pathlib import Path
import sys

root = Path(sys.argv[1])
track = root / 'battle_axe/main/trace.jsonl'
events = root / 'picture/battle_axe/events.csv'
rows = [r for r in map(json.loads, track.read_text().splitlines()) if 'right_tip' in r.get('body', {})]
keys = {'chest': 'neck', 'head': 'crown', 'tip': 'right_tip'}


def point(joint):
    if joint in keys:
        return keys[joint]
    name, side = joint.split('.')
    limb = {'arm': 'shoulder', 'wrist': 'fist', 'leg': 'hip'}.get(name, name)
    return ('left_' if side == 'l' else 'right_') + limb


print('# Battle axe contact entries')
print('The gate extrapolates three moving samples into the first slowed sample. '
      'Residual is the distance from that prediction. Step is the measured motion '
      'into contact. Hold is the measured motion through the next frame. Distances in mm.')
print()
print('| Tick | Take | Joint | Played ticks | Residual | Step | Hold |')
print('|---|---|---|---|---|---|---|')
for event in csv.DictReader(events.read_text().splitlines()):
    if event['check'] != 'entry' or event['take'] != 'main':
        continue
    t = float(event['real_tick'])
    i = next(i for i, row in enumerate(rows) if row['t'] == t)
    before, now, after = rows[i-1:i+2]
    key = point(event['joint'])
    def step(other):
        return 1000 * math.dist(now['body'][key], other['body'][key])
    assert before['pictureNode'] == now['pictureNode'] == after['pictureNode']
    assert after['pictureTick'] == now['pictureTick'] and after['t'] > t
    played = now['pictureTick'] - before['pictureTick']
    print(f"| {t:g} | {now['pictureNode']} | {event['joint']} | {played:.4f} | "
          f"{event['mm']} | {step(before):.2f} | {step(after):.2f} |")
