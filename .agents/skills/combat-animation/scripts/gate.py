#!/usr/bin/env python3
"""gate.py <review folder> [--rope] · ALL checks on ALL takes below the folder, one command, so that none is forgotten.
Writes <folder>/GATE.txt. Nothing goes to the owner without a fresh GATE.txt; each finding in it is fixed or answered
in the README by tick and reason. No takes, no data or a crashed check count as FAILED.
Also cuts opening-<film>.png: the first 1.2 seconds of each film at 30 pictures a second, to be LOOKED AT."""
import os, shutil, subprocess, sys, concurrent.futures as cf
FF = os.environ.get('FFMPEG') or shutil.which('ffmpeg')
G = os.path.dirname(os.path.realpath(__file__)); D = os.path.realpath(sys.argv[1])
W = sorted(os.path.join(a, 'world.json') for a, _, f in os.walk(D) if 'world.json' in f and os.path.isfile(os.path.join(a, 'world.json')))
V = sorted(os.path.join(D, f) for f in os.listdir(D) if f.endswith('.mp4') and not f.startswith('camera'))
def run(n):
    r = subprocess.run([sys.executable, f'{G}/{n}.py', *W], capture_output=True, text=True); o = r.stdout
    crash = bool(r.returncode and 'Traceback' in r.stderr)
    bad = crash or r.returncode != 0 or ('STUTTER' in o if n == 'pulse' else False)
    return n, bad, (r.stderr[-400:] if crash else '\n'.join(l for l in o.splitlines() if not l.rstrip().endswith('· ok') and 'JUMP    0 on   0 ticks, SHAKE in  0' not in l))
def cut(v):
    o = os.path.join(D, 'opening-'+os.path.basename(v)[:-4]+'.png')
    return subprocess.run([FF, '-v', 'error', '-y', '-t', '1.2', '-i', v, '-vf', 'fps=30,scale=480:-2,tile=6x6', '-frames:v', '1', o]).returncode
with cf.ThreadPoolExecutor(4) as x:
    res = list(x.map(run, ('body', 'shake', 'tremble', 'pulse'))) if W else []; list(x.map(cut, V)) if FF else print('No ffmpeg: set FFMPEG for the opening pictures')
bad = [n for n, b, _ in res if b] + ([] if W else ['NO TAKES'])
txt = f"{'FAILED: '+', '.join(bad) if bad else 'PASSED'} · {len(W)} takes, {len(V)} films\n\n" + '\n\n'.join(f"== {n} {'FAILED' if b else 'passed'}\n{o}" for n, b, o in res)
open(os.path.join(D, 'GATE.txt'), 'w').write(txt+'\n'); print(txt[:int(os.environ.get('CUT', 3500))]); sys.exit(bool(bad))
