"""Live AI review and captions counted from the server damage records."""
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import rehearse
import review_moves as review
from sequence import SIDE, direction

ROOT = Path('testbed/run/shots/film/reach')
OUT = Path('build/review/reach')
WALK = dict(main=2.9,forward=3,back=2.3,left=2.7,right=2.7,crouch=2.85,jump=3.1,
            sprint=5,rising=6,apex=7.2,falling=8.1)
PROFILE = dict(main=3.25,left=3.25,right=3.25,crouch=1.5,forward=1.5,sprint=5.3,apex=7)


def setup(put, name, gap, t):
    put(t+5, 'let go')
    still = name.startswith('side') or name=='mace'
    at = t+11 if still else t+29
    if not still:
        gap += 1.15
    attrs = 'NoAI:1b,' if still else 'Tags:["reach_foe","walker"],'
    put(at, 'summon zombie 0.0 -60 '+f'{gap:.2f}'+' {'+attrs+'Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:1000f,attributes:[{id:"minecraft:generic.max_health",base:1000d},{id:"minecraft:generic.attack_damage",base:0d}],ArmorItems:[{},{},{},{id:"minecraft:stone_button",count:1}]}')
    if not still:
        put(t+30, 'tag @a add target')
        put(t+31, 'walk 0 -60 0 1')
        put(t+36, 'look reach_foe 1.62 close')
        put(t+44, 'hunt')


def take(put,name,t):
    original=name
    if name=='mix':
        put(t-12,'press key.togglePerspective 0')
        for tick,key in [(6,''),(9,'left'),(22,'back'),(39,'right'),(62,'sneak'),
                         (87,'forward'),(113,''),(121,''),(139,''),(165,'left'),(185,'back')]:
            if key:
                put(t+tick-1,'press key.'+key+' 3')
            put(t+tick,'press key.attack 0')
        put(t,'film reach/mix 200 clip')
        return 200
    if name.endswith('_main'):
        if name.startswith('own'):
            put(t-12,'press key.togglePerspective 0')
        for tick in (6, 9, 37 if name.startswith("own") else 23):
            put(t+tick, 'press key.attack 0')
        put(t, f'film reach/{name} 72 clip')
        return 72
    def write(at,cmd):
        put(at,cmd.replace('film directions/'+name+' ', 'film reach/'+original+' '))
    duration = direction(write,name,t)
    if name == 'mace':
        put(t+duration+1, 'tick rate 20')
        put(t+duration+2, 'kill @e[type=!player]')
        put(t+duration+3, 'tp @a 0 -60 0 0 0')
        put(t+duration+26, 'tag @a add reach_study')
        return duration+42
    return duration


def script():
    rehearse.TAKES.clear()
    for name, gap in WALK.items():
        rehearse.TAKES['own_'+name]=('view own',(),gap)
    rehearse.TAKES['mix']=('view own',(),2.75)
    for name, gap in PROFILE.items():
        rehearse.TAKES['side_'+name]=(SIDE if gap<5 else 'view -8 -58 4 0 -58.6 4',(),gap)
    rehearse.TAKES['mace']=(SIDE,(),2.99)
    rehearse.script(take,setup)


def stamp(ticks):
    ms = round(ticks*50)
    return f'00:00:{ms//1000:02},{ms%1000:03}'


LABELS = dict(reap='Main', wheel='Main', plant='Main', left='Left orbit',
              right='Right orbit', jump='Guillotine', crouch='Grass cut + lift',
              back='Hook', forward='Forward reap', sprint='Drag + tear',
              rising='Shaft swing  /  rising', apex='Shaft swing  /  apex',
              falling='Shaft swing  /  falling')


def captions(shot, move, sub):
    rows = review.rows(shot)
    hits = [r for r in rows if 'hurt' in r]
    nodes = review.visits(shot)
    print(shot, nodes, [round(r['damage'], 2) for r in hits])
    if move == "main":
        drift = review.measure(rows, Path('build/take'))
        print('Maximum planted drift', drift)
        assert drift <= .03, drift
    changes = {0: LABELS.get(move, move)}
    if move == 'mix':
        label = 'Mix'
        for row in rows:
            if 'clipTick' in row and LABELS[row['node']] != label:
                label = LABELS[row['node']]
                changes[row['t']] = label
        assert len(set(changes.values()) - {'Mix'}) >= 6
        assert len({r['hurt'] for r in hits}) == 1
    # A counter changes on recorded damage, including half-strength hits.
    boundaries = sorted(set(changes) | {r['t'] for r in hits}) + [220]
    cues = []
    for i, (a, b) in enumerate(zip(boundaries, boundaries[1:])):
        if a in changes:
            label = changes[a]
        count = sum(r['t'] <= a for r in hits)
        cues.append(f'{i+1}\n{stamp(a)} --> {stamp(b)}\n{label.upper()}     /     Hits  {count} of {len(hits)}\n\n')
    sub.write_text(''.join(cues))


def films(tmp):
    OUT.mkdir(parents=True, exist_ok=True)
    review.OUT = OUT
    review.ROOT = ROOT
    for prefix, moves, movie in [('own_', WALK, 'walking-zombie-Shoulder'),
                                 ('side_', PROFILE, 'reach-Side'),
                                 ('', ['mix'], 'mix-Shoulder')]:
        parts = []
        for move in moves:
            shot = prefix+move
            sub = tmp/'hits.srt'
            captions(shot, move, sub)
            parts.append(tmp/(shot+'.mp4'))
            review.ff(parts[-1], '-framerate', 60, '-i', ROOT/shot/'%05d.png', '-vf',
                      f"subtitles={sub}:force_style='FontName=DejaVu Sans,Fontsize=14,BorderStyle=3,Outline=2,MarginV=12'")
        review.join(tmp, movie, parts)
    mace = [round(r['damage'], 2) for r in review.rows('mace') if 'hurt' in r]
    print('mace', mace)
    assert mace == [7.32, 14.64, 21.96]


if __name__ == '__main__':
    if '--film' in sys.argv:
        with TemporaryDirectory() as temp:
            films(Path(temp))
    else:
        script()
