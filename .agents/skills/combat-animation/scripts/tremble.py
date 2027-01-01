"""tremble.py world.json... · finds a weapon or hand that nods to and fro "as if with fear" (owner, 2027-01-01, knight's sword).
shake.py sees single-frame jumps; this sees a smooth but quick rocking written into the keys: four or more turns in a row,
each at most 4 ticks after the last and 1.5 to 14 degrees (hand: .02 to .15 block) large. A real blow is larger, a breath slower."""
import json, math, sys

def unit(v):
    l = math.hypot(*v) or 1; return [x/l for x in v]

def turns(v, rate, low, high):
    """runs of to and fro in one channel: [(first tick, last tick, count, mean size)]"""
    ext = [0]; up = None; best = 0
    for i, x in enumerate(v):                      # extremes with hysteresis of `low`
        if up is None:
            if abs(x-v[0]) >= low: up = x > v[0]; best = i
        elif (x > v[best]) == up and x != v[best]: best = i
        elif abs(x-v[best]) >= low: ext.append(best); up = not up; best = i
    if up is not None: ext.append(best)
    runs, run = [], []
    for a, b in zip(ext, ext[1:]):
        ok = (b-a)/rate <= 4 and low <= abs(v[b]-v[a]) <= high
        if ok: run.append((a, b, abs(v[b]-v[a])))
        if (not ok or b == ext[-1]) and run:
            if len(run) >= 4: runs.append((run[0][0]/rate, run[-1][1]/rate, len(run), sum(r[2] for r in run)/len(run)))
            run = []
    return runs

def check(R):
    T = [r['tracks'] for r in R]; rate = 4; out = []
    if len(R) > 1 and 'tick' in R[0]: rate = round(1/(R[1]['tick']-R[0]['tick'])) or 4
    hand = next((k for k in ('wrist.r', 'palm.r') if k in T[0]), None)
    if 'tip' in T[0]:
        b = next((k for k in ('blade', 'butt', 'wrist.r', 'palm.r') if k in T[0]), None)
        if b:
            D = [unit([x-y for x, y in zip(t['tip'][:3], t[b][:3])]) for t in T]
            for j, n in enumerate(('side', 'forward', 'up')):
                out += [('weapon '+n, *r, 'deg') for r in turns([math.degrees(math.asin(max(-1, min(1, d[j])))) for d in D], rate, 1.5, 14)]
    for k in filter(None, (hand, 'wrist.l' if 'wrist.l' in T[0] else None)):
        for j, n in enumerate('xyz'):
            out += [(k+' '+n, *r, 'block') for r in turns([t[k][j]-t['hips'][j] for t in T], rate, .02, .15)]
    return out

if __name__ == '__main__':
    bad = 0
    for f in sys.argv[1:]:
        r = check(json.load(open(f)))
        for n, a, b, c, s, u in r: print('%-34s TREMBLE %-14s ticks %.0f to %.0f, %d turns of %.2f %s' % ('/'.join(f.split('/')[-4:-1]), n, a, b, c, s, u))
        bad += bool(r)
    print(bad, 'of', len(sys.argv)-1, 'takes tremble'); sys.exit(bool(bad))
