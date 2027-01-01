#!/usr/bin/env python3
"""Stop and go: does the body keep stopping at every drawn pose?

shake.py finds jumps and reversals, tremble.py finds a weapon turning to and fro. Neither sees a body that
glides to a near halt at each key and starts again. The owner saw it in the dagger (2027-01-01): chest turn
speed 29 > 4 > 28 > 3 > 25 > 4 > 28 > 2 > 44 degrees per tick, a stop every four ticks, smooth in between.

A stop is a valley in speed below 45 % of the lower of its two neighbouring peaks, where both peaks matter
(chest turn 6 deg/tick, moves 1 block/s, blade tip 4 blocks/s). Hips, chest and weapon stopping within
half a tick of each other count as one whole-body stop. Blows may stop; the rest should flow through.

usage: pulse.py world.json... [-v]
"""
import json, math, sys

def turn(a, b):
    if len(a) < 7: return 0
    return math.degrees(2 * math.acos(min(1, abs(sum(x * y for x, y in zip(a[3:7], b[3:7])))))) * 4

def stops(s, floor):
    peaks = []; valleys = []; i = 0; up = True; best = (s[0], 0)
    for i, x in enumerate(s):
        if up:
            if x >= best[0]: best = (x, i)
            elif x < best[0] * .6: peaks.append(best); up = False; best = (x, i)
        else:
            if x <= best[0]: best = (x, i)
            elif x > max(best[0] / .6, best[0] + floor * .3): valleys.append(best); up = True; best = (x, i)
    if up: peaks.append(best)
    out = []
    for n, v in enumerate(valleys):
        if n + 1 >= len(peaks): break
        low = min(peaks[n][0], peaks[n + 1][0])
        if low >= floor and v[0] < .45 * low: out.append(v[1] / 4)
    return out

def main():
    verbose = '-v' in sys.argv
    for path in [a for a in sys.argv[1:] if a != '-v']:
        T = [x['tracks'] for x in json.load(open(path))]; sec = len(T) / 80
        mv = lambda k: [math.dist(a[k][:3], b[k][:3]) * 80 for a, b in zip(T, T[1:])]
        tr = lambda k: [turn(a[k], b[k]) for a, b in zip(T, T[1:])]
        tip = next((k for k in ('tip', 'centre', 'A.tip', 'dart') if k in T[0]), None)
        found = {'hips': stops(mv('hips'), 1.), 'chest': stops(mv('chest'), 1.), 'chest turn': stops(tr('chest'), 6.)}
        if tip: found['weapon'] = stops(mv(tip), 4.)
        body = [t for t in found['chest turn'] if sum(any(abs(t - u) <= .75 for u in v) for k, v in found.items() if k != 'chest turn') >= 1]
        rate = lambda v: len(v) / sec
        print('%-48s %s  whole body %.1f/s %s' % ('/'.join(path.split('/')[-3:-1]), ' '.join('%s %.1f/s' % (k, rate(v)) for k, v in found.items()), rate(body), 'STUTTER' if rate(body) > 1.5 else ''))
        if verbose:
            for k, v in found.items(): print('    ', k, v)
if __name__ == '__main__': main()
