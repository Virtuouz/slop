"""shake.py world.json... [-v] · looks for shaking limbs in a drawn take. Exit 1 = a limb jumps, do not show the film.
Owner, 2027-01-01: "There is jittering in the in the player models for the dagger and shield blender films. Same for the hammer."
Samples: 4 per tick, tracks [x y z  qw qx qy qz]. JUMP = the change of speed flips from one sample to the next
(out and back, or one leap between two calm samples). A blow or a landing changes speed once and does not count.
Limits per 1/80 s: body, arms and legs 25 mm or 8 degrees; weapon 60 mm or 15 degrees. SHAKE = small flips (6 mm or 2 degrees) in over 4 % of samples."""
import json, math, sys
BODY = ('hips','chest','waist','head','arm','elbow','wrist','leg','knee','ankle','toe','sleeve','trouser')
def tracks(R, k):
    P = [r['tracks'][k] for r in R]; q = [list(P[0][3:7])]
    for p in P[1:]:
        a = list(p[3:7]); q.append(a if sum(x*y for x, y in zip(a, q[-1])) >= 0 else [-x for x in a])
    return [p[:3] for p in P], q
def flips(v, unit):
    d = [[v[i+1][j]-2*v[i][j]+v[i-1][j] for j in range(len(v[0]))] for i in range(1, len(v)-1)]; out = [0]
    for a, b in zip(d, d[1:]):
        x, y = math.hypot(*a), math.hypot(*b)
        out.append(min(x, y)*unit if sum(p*q for p, q in zip(a, b)) < -.5*x*y else 0)
    return out
def check(R, skip=()):
    rows = []
    for k, p in R[0]['tracks'].items():
        if len(p) < 7 or k.startswith(('enemy', 'Finger', 'Tail', 'plant', 'root')) or k in skip: continue
        pos, q = tracks(R, k); a, b = flips(pos, 1000), flips(q, math.degrees(2)); body = k.split('.')[0] in BODY
        A, B = (25, 8) if body else (60, 15)
        jumps = [i/4 for i in range(len(a)) if a[i] > A or b[i] > B]
        small = sum(x > 6 or y > 2 for x, y in zip(a, b))/len(a)*100
        rows.append((len(jumps), small, max(a), max(b), jumps, k))
    return rows
if __name__ == '__main__':
    bad = 0
    for f in [a for a in sys.argv[1:] if a != '-v']:
        rows = check(json.load(open(f))); n = sum(r[0] for r in rows); t = sorted({x for r in rows for x in r[4]})
        worst = sorted(rows, reverse=True)[:12 if '-v' in sys.argv else 2]; shaky = [r[5] for r in rows if r[1] > 4]
        bad |= bool(n or shaky)
        print('%-70s JUMP %4d on %3d ticks, SHAKE in %2d parts · %s' % ('/'.join(f.split('/')[-5:-1]), n, len({int(x) for x in t}), len(shaky), ', '.join('%s %.0fmm %.0f°' % (r[5], r[2], r[3]) for r in worst)))
        if '-v' in sys.argv: print('   at', t[:40])
    sys.exit(bad)
