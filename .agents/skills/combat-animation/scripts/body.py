#!/usr/bin/env python3
"""body.py world.json... [-v] · does a BODY do this? Needs no marks. Exit 1 = do not show.
Owner, 2027-01-02: "These are fundamental misses ... body, speed, stance, etc style of issues" (a dagger run of ten
tiny steps a second in a squat; a hammer walk in which only the legs moved). Both had passed shake, tremble and pulse.
Blocks, Z up, 20 ticks/s, tracks [x y z qw qx qy qz]. Missing data is a finding, never a pass.

Travel = three or more footfalls, left and right in turn, while the hips move. In it:
  PATTER  more than 4.6 steps a second          SHUFFLE running (over 3.5 b/s) with strides under .9 block
  SQUAT   hips under 78 % (run) or 68 % (fight)  STATUE  chest, arms and head all still against the hips
Blows = peaks of the blade's speed:
  ARM ONLY  chest turns and travels hardly at all in the 9 ticks up to the peak"""
import json, math, os, sys
STAND = .72      # hip height with straight legs, blocks
def load(p):
    d = json.load(open(p))
    return d if isinstance(d, list) else d.get('frames') or d.get('samples')
def yaw(q):
    w, x, y, z = q; return math.degrees(math.atan2(2*(w*z+x*y), 1-2*(y*y+z*z)))
def span(v): return max(v)-min(v)
def unwrap(v):
    o = [v[0]]
    for a in v[1:]: o.append(o[-1]+(a-o[-1]+180) % 360-180)
    return o
def falls(R):
    out = []
    for k in ('toe.l', 'toe.r'):
        z = [r['tracks'][k][2] for r in R]; low = sorted(z)[len(z)//5]; up = None
        for i, h in enumerate(z):
            if h-low > .025: up = i if up is None else up
            elif up is not None:
                a, b = R[up]['tracks'][k], R[i]['tracks'][k]; d = math.dist(a[:2], b[:2])
                if d > .1: out.append((i, k[-1], d))
                up = None
    return sorted(out)
def local(R, k, i):          # position against the hips, turned with them
    h, p = R[i]['tracks']['hips'], R[i]['tracks'][k]; a = -math.radians(yaw(h[3:7])); x, y = p[0]-h[0], p[1]-h[1]
    return x*math.cos(a)-y*math.sin(a), x*math.sin(a)+y*math.cos(a), p[2]-h[2]
def check(R):
    T = R[0]['tracks']; miss = [k for k in ('hips', 'chest', 'head', 'toe.l', 'toe.r', 'wrist.l', 'wrist.r') if k not in T]
    if miss: return [f"NO DATA for {', '.join(miss)}"]
    out = []; F = falls(R); floor = min(sorted(r['tracks'][k][2] for r in R)[len(R)//5] for k in ('toe.l', 'toe.r')); t = lambda i: R[i].get('tick', i/4); runs = []; cur = F[:1]
    for a, b in zip(F, F[1:]):
        if b[1] != a[1] and 1 < t(b[0])-t(a[0]) < 12: cur.append(b)
        else: runs.append(cur); cur = [b]
    runs.append(cur)
    for run in runs:
        if len(run) < 3: continue
        i, j = run[0][0], run[-1][0]; sec = (t(j)-t(i))/20; H = [R[n]['tracks']['hips'] for n in range(i, j+1)]
        v = math.dist(H[0][:2], H[-1][:2])/sec
        if v < 1.2: continue
        rate = (len(run)-1)/sec; stride = v/rate; hip = (sum(h[2] for h in H)/len(H)-floor)/STAND
        move = max(span([local(R, k, n)[a] for n in range(i, j+1)]) for k in ('chest', 'head', 'wrist.l', 'wrist.r') for a in (0, 1, 2))
        twist = span(unwrap([yaw(R[n]['tracks']['chest'][3:7])-yaw(R[n]['tracks']['hips'][3:7]) for n in range(i, j+1)]))
        f = []
        if rate > 4.6: f.append('PATTER')
        if v > 3.5 and stride < .9: f.append('SHUFFLE')
        if hip < (.78 if v > 3.5 else .68): f.append('SQUAT')
        if move < .07 and twist < 8: f.append('STATUE')
        out.append((' '.join(f) or 'ok', f"ticks {t(i):g}-{t(j):g}: {v:.1f} blocks/s, {rate:.1f} steps/s, stride {stride:.2f}, hips {hip:.0%}, upper body moves {move:.2f} block, chest twists {twist:.0f} deg"))
    for tip in ('tip', 'tip.l'):
        if any('rope' in k or 'dart' in k for k in T): break      # a thrown dart flies without the chest
        if tip not in T: continue
        s = [0]+[math.dist(R[n]['tracks'][tip][:3], R[n-1]['tracks'][tip][:3])*20/max(t(n)-t(n-1), 1e-6) for n in range(1, len(R))]
        for n in range(4, len(R)-4):
            if s[n] < 9 or s[n] < max(s[max(0, n-16):n+17]): continue
            a = max(0, n-36); C = [R[m]['tracks']['chest'] for m in range(a, n+5)]
            turn = span(unwrap([yaw(c[3:7]) for c in C])); go = max(span([c[x] for c in C]) for x in (0, 1, 2))
            if turn < 15 and go < .35: out.append(('ARM ONLY', f"{tip} tick {t(n):g}: blade {s[n]:.0f} blocks/s, chest turns {turn:.0f} deg and travels {go:.2f} block"))
    return out
if __name__ == '__main__':
    paths = [p for p in sys.argv[1:] if os.path.isfile(p)]; bad = 0
    for p in paths:
        r = check(load(p)); f = [x for x in r if isinstance(x, str) or x[0] != 'ok']; bad += bool(f)
        print('/'.join(p.split('/')[-3:-1]), '·', f"{len(f)} findings" if f else 'ok')
        for x in (r if '-v' in sys.argv else f): print('   ', x if isinstance(x, str) else f"{x[0]:10} {x[1]}")
    print(f"{bad} of {len(paths)} takes flagged" if paths else 'NO TAKES'); sys.exit(bool(bad) or not paths)
