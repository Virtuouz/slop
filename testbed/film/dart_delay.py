"""python3 testbed/film/dart_delay.py POLISH DUEL OUT"""
import csv
import json
from pathlib import Path
import sys

from dart_motion import JOINTS, KEYS, blender, game, peak


def samples(folder, side, row):
    frames = {}
    for line in (folder / (side + '.tsv')).read_text().splitlines():
        parts = line.split('\t')
        if parts[0] == str(row) and parts[3] == 'sample':
            frames[int(parts[4])] = dict(ms=int(parts[1]), body=json.loads(parts[5]))
    return frames


def main(polish, folder, out):
    links = json.loads((polish / 'links.json').read_text())
    report = []
    extended = []
    out.mkdir(parents=True,exist_ok=True)
    for row in (1, 2, 3, 4):
        if not (folder/f'{row}.json').exists():
            continue
        delay, jitter, _, case, _ = json.loads((folder / f'{row}.json').read_text())
        mode = "native" if case == "live_motion" else "film"
        target = out / mode
        target.mkdir(exist_ok=True)
        for side in ('Red', 'Blue'):
            frames = samples(folder, side, row)
            print(row, side, len(frames), 'frames through', max(frames))
            (target / f'{side}-{delay}-{jitter}.json').write_text(json.dumps(frames))
            for name, clip, lead, lo in [('Short','SHORT',7,0), ('Long','LONG',12,0),
                                          ('Stab','LONG',6,380)]:
                ref = [blender(x) for x in json.loads((polish/name/'frames.json').read_text())[:-1]]
                i = next(i for i, r in frames.items() if i >= lo and r['body'].get('clip') == clip
                         and r['body']['blow'] == 1)
                # Use the first active packet to place frame zero, including the
                # reference windup. Never shift individual peaks into the contact mask.
                first = frames[i]['body']
                start = i - round(3*first['partial']) - 3*(lead+max(0,first['age']-1))
                take = []
                missing = []
                for j in range(start, start+len(ref)):
                    if j not in frames:
                        missing.append(j)
                        take.append(game(frames[max(t for t in frames if t < j)]))
                    else:
                        take.append(game(frames[j]))
                contacts = links[name]['contacts']
                ratios = {}
                for key in KEYS + list(JOINTS)[6:]:
                    base = peak([x[key] for x in ref],contacts)[-1][0]
                    values = peak([x[key] for x in take],contacts)
                    ratio = values[-1][0]/base
                    if key not in KEYS:
                        extended.append([mode,side,delay,jitter,name,key,values[-1][1],round(base,6),round(ratio,5)])
                        continue
                    ratios[key] = ratio
                    report.append([mode,side,delay,jitter,name,key,start,
                                   *[q for value,k in values for q in (round(value,6),k,k//3,k%3)],
                                   round(base,6),round(ratios[key],5)])
                print(name,start,'missing',missing,'worst',max(ratios,key=ratios.get),
                      round(max(ratios.values()),3),'fail',
                      {k:round(v,2) for k,v in ratios.items() if v>1.2})
    with (out/'additional-joints.csv').open('w',newline='') as f:
        writer=csv.writer(f)
        writer.writerow(['mode','side','delay','jitter','take','point','outside_frame','reference','ratio'])
        writer.writerows(extended)
    with (out/'peaks.csv').open('w',newline='') as f:
        writer = csv.writer(f)
        writer.writerow(['mode','side','delay','jitter','take','point','start']+
                        [m+'_'+k for m in ('step','acc','outside')
                         for k in ('blocks','frame','tick','third')]+['reference','ratio'])
        writer.writerows(report)


if __name__ == '__main__':
    main(*map(Path,sys.argv[1:]))
