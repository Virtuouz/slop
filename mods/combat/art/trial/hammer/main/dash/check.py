"""Compare solved poses at the two joins, plants, and drum travel."""
from pathlib import Path
from math import dist
import json
import subprocess
import sys

out, gate = map(Path, sys.argv[1:3])


def local(row, key, pivot='root'):
    return [a-b for a, b in zip(row[key][:3], row[pivot][:3])]


def peak(rows, a, b, key):
    return max(80*dist(r[key][:3], s[key][:3]) for r, s in
               zip(rows[round(a*4):round(b*4)], rows[round(a*4)+1:]))


for name in ['none', 'forward', 'back', 'left', 'right', 'mixed']:
    folder = out/name
    world, marks = folder/'world.json', folder/'marks.json'
    with (folder/'motion.txt').open('w') as log:
        result = subprocess.run([sys.executable, '-I', gate, world, marks], stdout=log)
        assert result.returncode in (0, 1)
    rows = [sample['tracks'] for sample in json.loads(world.read_text())]
    assert len(rows) == 225
    if name == 'none':
        base = rows
    error = max(dist(local(r, 'centre', 'hips'), local(b, 'centre', 'hips'))
                for r, b in zip(rows, base))
    assert error < 1e-5
    assert all(r['hammer'][3:] == b['hammer'][3:] for r, b in zip(rows, base))
    # Compare the whole fighter on both sides of each splice.
    for t in (13, 29):
        for j in range(t*4-1, t*4+2):
            r, b = rows[j], base[j]
            for k in b.keys()-{'Target'}:
                assert dist(local(r, k), local(b, k)) < 1e-5, (name, t, k)
                assert dist(r[k][3:], b[k][3:]) < 1e-4, (name, t, k)
    # Includes the release and recovery holds as well as the three braces.
    plants = {'l': [(0, 2), (7.5, 16), (20.5, 33), (40.5, 45.75), (48.75, 56)],
              'r': [(0, 2.75), (8.75, 9.75), (21.75, 22.5),
                    (26.25, 28.75), (39.5, 48.5), (55.5, 56)]}
    slip = max(dist(rows[round(a*4)]['toe.'+s][:3], r['toe.'+s][:3])
               for s, spans in plants.items() for a, b in spans
               for r in rows[round(a*4):round(b*4)+1])
    assert slip < .00001
    peaks = [[round(peak(rows, a, b, key), 2) for a, b in [(1, 8), (15, 21.5), (32, 41.5)]]
             for key in ('hips', 'root')]
    print(name, 'hip and root peaks', *peaks, 'toe drift', f'{slip:.7f}', 'arc error', f'{error:.7f}')
    print((folder/'motion.txt').read_text().splitlines()[0])
    if (folder/'contacts.json').exists():
        rough = out.parent/'rough'/name
        source = [x['tracks'] for x in json.loads((rough/'world.json').read_text())]
        assert json.loads((rough/'marks.json').read_text()) == json.loads(marks.read_text())
        assert all(r['root'] == b['root'] for r, b in zip(rows, source))
        if name == 'none':
            for r, b in zip(rows, source):
                for k in b:
                    if not k.startswith(('leg.r', 'trouser.r', 'knee.r', 'ankle.r', 'toe.r', 'heel.r', 'sole.r')):
                        assert r[k] == b[k], k
        report = (folder/'motion.txt').read_text().splitlines()
        assert len(report) < len((rough/'motion.txt').read_text().splitlines())
        assert not any(line.startswith('FOOT') for line in report)
        print('Drum contacts', (folder/'contacts.json').read_text())
