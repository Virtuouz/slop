"""Encode the 60 fps client frames and measure the actual item and toe transforms."""
import json
from math import dist
from pathlib import Path
from statistics import median
import subprocess
import sys

OFFSET = dict(reap=0, wheel=16, plant=35.25)


def centre(body):
    # Measured depth-weighted centroid in the Blender prop's local YZ plane.
    return [g+(.315206*(a-g)+2.167081*(t-g))/2.5 for g, a, t in
            zip(body['right_grip'], body['right_across'], body['right_tip'])]


def toe(body, side):
    return [(a+b)/2 for a, b in zip(body[side+'_sole0'], body[side+'_sole1'])]


def sample(series, t):
    for (a, p), (b, q) in zip(series, series[1:]):
        if a <= t <= b and a < b:
            return [x+(y-x)*(t-a)/(b-a) for x, y in zip(p, q)]
    raise ValueError(t)


def measure(frames, take):
    rows = [(OFFSET[r['node']]+r['clipTick'], r['body']) for r in frames
            if r.get('node') in OFFSET and 'right_across' in r.get('body', {})]
    game = [(t, centre(body)) for t, body in rows]
    pictured = [(OFFSET[r['pictureNode']]+r['pictureTick'], centre(r['body'])) for r in frames
                if r.get('pictureNode') in OFFSET and 'right_across' in r.get('body', {})]
    if game[0][0] > 0:
        game.insert(0, (0, game[0][1]))
    for name, offset in OFFSET.items():
        # Compare the picture clock to the server's authored timeline.
        delay = median(r['t']-r['clipTick']-offset for r in frames
                       if 'clipTick' in r and r.get('node') == name)
        print(name, 'picture origin', round(delay, 3))
    world = json.loads((take/'world.json').read_text())
    for swing in json.loads((take/'marks.json').read_text())['swings']:
        first, last = (round(swing[k]*4) for k in ('start', 'end'))
        def speed(point):
            speeds = [80*dist(point(i+2), point(max(0, i-2)))/min(i+2, 4)
                      for i in range(first, last+1)]
            return round(sum(speeds)/len(speeds), 2)
        print(swing['name'], speed(lambda i:world[i]['tracks']['centre'][:3]),
              speed(lambda i:sample(game, i/4)))
        if swing['name'] == 'Butt' and pictured:
            print('Butt by rendered pose time', speed(lambda i: sample(pictured, i/4)))
    # This recording starts and ends on the same level. Player Y rises in flight.
    floor = next(r['at'][1] for r in frames if 'at' in r)
    # Logical ticks continue during hit stop. Only sample a planted foot
    # while the renderer actually shows its contact interval.
    shown = [(OFFSET[r['pictureNode']]+r['pictureTick'], r['body']) for r in frames
             if r.get('pictureNode') in OFFSET] or rows
    maximum = 0
    for name, offset in OFFSET.items():
        source = Path(__file__).with_name(name+'.gltf')
        for span in json.loads(source.read_text())['extras']['slop_support']['spans']:
            if span['mode'] != 'pivot':
                continue
            foot = span['point'].split('_')[0]
            points = [toe(body, foot) for t, body in shown
                      if span['from'] <= t-offset < span['to']]
            def drift(path):
                return round(max((dist(p, path[0]) for p in path), default=0), 3)
            grounded = drift([p[::2] for p in points if abs(p[1]-floor) < .02])
            maximum = max(maximum, grounded)
            print(foot, offset+span['from'], offset+span['to'],
                  'pivot', drift([p[::2] for p in points]),
                  'grounded', grounded)
    return maximum


def movie(folder, take, out):
    out.mkdir(exist_ok=True, parents=True)

    def encode(name, *args):
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', *map(str, args), '-r', '60',
                        '-c:v', 'libx264', '-crf', '15', '-pix_fmt', 'yuv420p', out/(name+'.mp4')], check=True)

    for key, name in [('shoulder', 'main-Shoulder'), ('side', 'main-Side'),
                     ('one', 'one-press-Side'), ('two', 'two-press-Side')]:
        encode(name, '-framerate', 60, '-i', folder/key/'%05d.png')
    encode('main-Side-quarter', '-framerate', 15, '-i', folder/'side/%05d.png')
    frames = [json.loads(s) for s in (folder/'side/trace.jsonl').read_text().splitlines()]
    start = median(r['t']-r['clipTick'] for r in frames if 'clipTick' in r and r.get('node') == 'reap')
    encode('blender-beside-game', '-framerate', 80, '-i', take/'Side/%04d.png',
           '-ss', start/20, '-i', out/'main-Side.mp4', '-filter_complex',
           '[0:v]fps=60,scale=854:480,setsar=1[b];[1:v]scale=854:480,setsar=1[g];'
           '[b][g]hstack=shortest=1')
    measure(frames, take)


if __name__ == '__main__':
    movie(*map(Path, sys.argv[1:]))
