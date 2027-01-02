"""Encode normal-speed gameplay, label the scripted presses and align the Side takes."""
import json
from pathlib import Path
from statistics import median
import subprocess
import sys
from tempfile import TemporaryDirectory

from sequence import MOVES
from films import measure

ROOT = Path('testbed/run/shots/film/directions')
OUT = Path('build/review/directions')
BLENDER = dict(rising='sprintjump-low', apex='sprintjump', falling='sprintjump-falling')


def rows(name):
    return [json.loads(s) for s in (ROOT/name/'trace.jsonl').read_text().splitlines()]


def visits(name):
    result = []
    for row in rows(name):
        if 'clipTick' in row and (not result or result[-1] != row['node']):
            result.append(row['node'])
    return result


def verify():
    """Check both the owner's clip choices and server hit accounting."""
    from reach import NODES
    for view in ('side_', 'own_'):
        for move in MOVES:
            name = view+move
            events = (json.loads(s) for s in (ROOT/name/'events.jsonl').read_text().splitlines())
            server = [e for e in events if e['sample']['view'] == 'server']
            entries = [e['detail']['node'] for e in server if e['id']['kind'] == 'entry']
            assert entries == [move] == visits(name), (name, entries, visits(name))
            blows = [e['id']['blow'] for e in server if e['id']['kind'] == 'active']
            assert blows == [b['id'] for b in NODES[move]['blows']], (name, blows)
            paid = [(e['id']['blow'], e['id']['victim']['uuid']) for e in server
                    if e['id']['kind'] == 'result']
            assert len(paid) == len(set(paid)), (name, paid)
            if move in ('rising', 'apex', 'falling', 'jump'):
                assert abs(next(r['at'][1] for r in reversed(rows(name)) if 'at' in r)+60) < .01
    assert visits('main') == ['reap', 'wheel', 'plant']
    assert visits('mace') == ['main', 'main_slam']
    assert sum('hurt' in r for r in rows('mace')) == 3
    # Left is already released by the time the first cut reaches its exit.
    assert visits('mix')[:3] == ['reap', 'left', 'reap']
    assert visits('held')[:2] == ['forward', 'reap']
    for name in ('wall', 'edge'):
        positions = [r['at'] for r in rows(name) if 'at' in r]
        assert min(y for x,y,z in positions) >= -60, name
        assert max(z for x,y,z in positions) <= (0.701 if name == 'wall' else 1.31), name
    assert visits('slope') == ['jump']
    assert any(r.get('at', [0,0])[1] == -59.5 for r in rows('slope'))


def check():
    for d in sorted(ROOT.iterdir()):
        name = d.name
        damage = [round(r['damage'], 2) for r in rows(name) if 'hurt' in r]
        print(name, visits(name), damage)
    from reach import thrust
    if visits('main') == ['reap', 'wheel', 'plant']:
        drift = measure(rows('main'), Path('build/take'))
        if '--verify' in sys.argv:
            assert drift <= .03, drift
        thrust(rows('main'))


def ff(out, *args):
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', *map(str, args),
                    '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '16', '-r', '60', out], check=True)


def join(tmp, name, parts):
    table = tmp/'parts.txt'
    table.write_text(''.join(f"file '{p.resolve()}'\n" for p in parts))
    ff(OUT/(name+'.mp4'), '-f', 'concat', '-safe', 0, '-i', table)


def movie(tmp):
    OUT.mkdir(exist_ok=True, parents=True)
    side, shoulder, comparison = [], [], []
    for name, (keys, _) in MOVES.items():
        for folder, parts in [('side_', side), ('own_', shoulder)]:
            shot = folder+name
            path = tmp/(shot+'.mp4')
            parts.append(path)
            sub = tmp/'key.srt'
            sub.write_text(f'1\n00:00:00,000 --> 00:00:04,000\n{keys}  +  Attack     /     {name.upper()}\n')
            ff(path, '-framerate', 60, '-i', ROOT/shot/'%05d.png', '-vf',
               f"subtitles={sub}:force_style='FontName=DejaVu Sans,Fontsize=13,BorderStyle=3,Outline=2,MarginV=12'")
        scene = Path('build/dirs')/name
        if not scene.exists():
            scene = Path('build/review/final')/BLENDER.get(name, name)
        origin = median(r['t']-r['clipTick'] for r in rows('side_'+name) if 'clipTick' in r)
        comparison.append(tmp/(name+'.mp4'))
        ff(comparison[-1], '-framerate', 80, '-i', scene/'Side/%04d.png',
           '-ss', origin/20, '-i', side[-1], '-filter_complex',
           '[0:v]fps=60,scale=854:480,setsar=1[b];[1:v]setsar=1[g];[b][g]hstack=shortest=1')
    join(tmp, 'all-Shoulder', shoulder)
    join(tmp, 'all-Side', side)
    join(tmp, 'blender-beside-game', comparison)
    ff(OUT/'mix-Shoulder.mp4', '-framerate', 60, '-i', ROOT/'mix/%05d.png')


if __name__ == '__main__':
    check()
    if '--verify' in sys.argv:
        verify()
    if '--film' in sys.argv:
        with TemporaryDirectory() as temp:
            movie(Path(temp))
