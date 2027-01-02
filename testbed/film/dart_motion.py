"""Compare the rendered smooth.shots trace to the approved Blender exports.

python3 testbed/film/dart_motion.py POLISH BEFORE AFTER OUTPUT
"""
import csv
import json
import math
from pathlib import Path
import sys

JOINTS = {
    'hips': 0, 'head': 3, 'wrist.r': 6, 'wrist.l': 13, 'ankle.r': 9, 'ankle.l': 16,
    'arm.r': 4, 'elbow.r': 5, 'leg.r': 7, 'knee.r': 8,
    'arm.l': 11, 'elbow.l': 12, 'leg.l': 14, 'knee.l': 15,
}
LINE = ['tip', 'rope0', 'rope5', 'rope11', 'rope17', 'rope23']
KEYS = list(JOINTS)[:6] + LINE


def load(folder, name):
    out = []
    for line in (folder / name / 'trace.jsonl').read_text().splitlines():
        row = json.loads(line)
        # Count exactly the pictures in the film, including any repeats.
        out.extend([row] * row.get('pictures', 0))
    return out


def blender(frame):
    result = {}
    for key in [*JOINTS, *LINE]:
        if key.startswith('rope'):
            x, y, z = frame['rope'][int(key[4:])]
        else:
            x, y, z = frame['tracks'][key][:3]
        result[key] = [x, z, -y]
    return result


def game(row):
    pose = row['body']
    return {k: pose['joint' + str(i)] for k, i in JOINTS.items()} | {k: pose[k] for k in LINE}


def peak(seq, contacts):
    jumps = [(math.dist(a, b), i) for i, (a, b) in enumerate(zip(seq, seq[1:]), 1)]
    acc = [(math.dist([x + z for x, z in zip(a, c)], [2*y for y in b]), i)
           for i, (a, b, c) in enumerate(zip(seq, seq[1:], seq[2:]), 1)]
    # The acceleration stencil spans three frames. Discard it if it touches a contact.
    outside = [(v, i) for v, i in acc if all(abs(i - 3*t) > 1 for t in contacts)]
    return max(jumps), max(acc), max(outside)


def main(polish, before, after, output):
    output.mkdir(parents=True, exist_ok=True)
    links = json.loads((polish / 'links.json').read_text())
    report = []
    runs = [('before', before), ('after', after)]
    for tag, folder in runs:
        rows = load(folder, 'walk')
        periods = [b['t'] - a['t'] for a, b in zip(rows, rows[1:])]
        print(tag, 'walk', len(rows), 'root', peak([r['at'] for r in rows[40:110]], []),
              'clock', min(periods), max(periods), 'repeats', periods.count(0))
        (output / (tag + '-walk.json')).write_text(json.dumps(rows))
    for name in ['Short', 'Long', 'Stab']:
        # Blender's endpoint is shared with the following clip.
        ref = [blender(x) for x in json.loads((polish / name / 'frames.json').read_text())[:-1]]
        takes = {'Blender': ref}
        phase = {'Blender': [(i % 3)/3 for i in range(len(ref))]}
        for tag, folder in runs:
            rows = load(folder, 'smooth' + name)
            (output / (tag + '-' + name + '.json')).write_text(json.dumps(rows))
            rows = rows[:len(ref)]
            takes[tag] = [game(r) for r in rows]
            phase[tag] = [row['partial'] for row in rows]
            assert len(rows) == len(ref)
            print(name, tag, 'partial difference',
                  max(abs(r['partial'] - r['body']['partial']) for r in rows),
                  'root', peak([r['body']['root'] for r in rows], [])[1],
                  'camera', peak([r['camera'] for r in rows], [])[1])
        (output / ('Blender-' + name + '.json')).write_text(json.dumps(ref))
        for tag, take in takes.items():
            arms = [math.dist(x['elbow.r'], x['wrist.r']) for x in take]
            print(name, tag, 'forearm', round(min(arms), 4), round(max(arms), 4))
        print('take point Blender before after ratio (outside contacts)')
        for key in KEYS:
            results = []
            for tag, take in takes.items():
                peaks = peak([x[key] for x in take], links[name]['contacts'])
                results.append(peaks[-1][0])
                values = [q for v, i in peaks for q in
                          (round(v, 6), i, i//3, i % 3, round(phase[tag][i], 5))]
                report.append([name, key, tag, *values, round(results[-1]/results[0], 5)])
            print(name, key, *[round(v, 4) for v in results], round(results[-1]/results[0], 4))
    with (output / 'peaks.csv').open('w', newline='') as file:
        writer = csv.writer(file)
        columns = [m + '_' + k for m in ('step', 'acc', 'outside')
                   for k in ('blocks', 'frame', 'tick', 'third', 'partial')]
        writer.writerow(['take', 'point', 'source', *columns, 'outside_ratio'])
        writer.writerows(report)


if __name__ == '__main__':
    main(*map(Path, sys.argv[1:]))
