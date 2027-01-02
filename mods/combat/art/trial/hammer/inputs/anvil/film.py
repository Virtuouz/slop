"""Package the Blender frames, with input labels outside the shoulder line."""
import json
from pathlib import Path
import shutil
import subprocess
import sys

out = Path(sys.argv[1]).resolve()
ffmpeg = str(Path(sys.argv[2]).resolve())
index = json.loads((out / 'index.json').read_text())
chain = index.pop('chain')[1]
titles = ['FORWARD', 'BACK', 'LEFT', 'RIGHT', 'CROUCH', 'JUMP', 'SPRINT + JUMP']
names = ['Battering ram', 'Fall-back drop', 'Left stake', 'Right stake', 'Quake', 'Pile driver', 'Gate crasher']
polished = '--polish' in sys.argv
if polished:
    titles = ['FORWARD', 'LEFT', 'RIGHT', 'CROUCH', 'SPRINT', 'MAIN']
    names = ['Battering ram', 'Left stake', 'Right stake', 'Quake', 'Gate crusher', 'Sweep']
codec = ['-c:v', 'libx264', '-threads', '4', '-preset', 'veryfast',
         '-crf', '15', '-pix_fmt', 'yuv420p', '-movflags', '+faststart']
temp = out / 'frames'


def run(*args):
    subprocess.run([ffmpeg, '-v', 'error', '-y', '-filter_threads', '3', *args], cwd=out, check=True)


def clock(frame):
    cs = round(100 * frame / 60)
    return f'0:00:{cs//100:02}.{cs%100:02}'


def label(width, ranges):
    header = f"""[Script Info]
PlayResX: {width}
PlayResY: 600
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Key,DejaVu Sans,26,&H00ACE4FF,&H00FFFFFF,&H00182026,&H00182026,-1,0,0,0,100,100,1,0,1,0,0,9,20,32,20,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    for a, b, i in ranges:
        text = titles[i] + r'\N{\fs22\b0\c&HFFFFFF&}' + names[i]
        header += f'Dialogue: 0,{clock(a)},{clock(b)},Key,,0,0,0,,{text}\n'
    (temp / 'key.ass').write_text(header)
    return f'drawbox={width-264}:12:248:66:0x101c29@0.9:fill,ass=frames/key.ass'


def frames(name, view, count):
    path = temp / name / view
    assert len(list(path.glob('*.png'))) == count, path
    return str(path / '%04d.png')


def overview(inputs, filename):
    count = len(index)
    parts = [f'[{i}:v]tpad=stop=30:stop_mode=clone[v{i}];' for i in range(count - 1)]
    graph = ''.join(parts) + ''.join(f'[v{i}]' for i in range(count - 1))
    run(*inputs, '-filter_complex', graph + f'[{count-1}:v]concat=n={count}:v=1:a=0', *codec, filename)


def compare():
    inputs = []
    for name in index:
        old = 'sprintjump' if name == 'sprint' else name
        if '--second' in sys.argv:
            path = f'{name}/rough-beside-new-Over.mp4'
            run('-framerate', '60', '-i', f'../rough/frames/{old}/Over/%04d.png',
                '-framerate', '240', '-i', f'frames/{name}/Over/%04d.png', '-filter_complex',
                r'[1:v]select=not(mod(n\,4)),setpts=N/(60*TB)[new];[0:v][new]hstack=shortest=1',
                '-r', '60', *codec, path)
            inputs.extend(['-i', path])
            continue
        path = f'frames/{name}.mp4'
        run('-i', f'../rough/{old}/Over.mp4', '-i', f'{name}/Over.mp4',
            '-filter_complex', 'hstack=inputs=2:shortest=1', *codec, path)
        inputs.extend(['-i', path])
    overview(inputs, 'rough-beside-polish-Over.mp4')


def singles():
    for i, name in enumerate(index):
        for view, filters in [('Poses', 'scale=480:360'), ('Body', 'alphaextract,negate,crop=420:600:94:0')]:
            if polished and view == 'Poses':
                continue
            run('-i', frames(name, view, len(index[name][1])), '-vf',
                filters + ',tile=7x2:padding=4:color=0x16212b', '-frames:v', '1', '-q:v', '2', f'{name}/{view}.jpg')
    for view, width in [('Over', 800), ('Side', 1080)]:
        inputs = []
        for i, (name, (_, keys)) in enumerate(index.items()):
            count = keys[-1] * 3 // 4
            path = f'{name}/{view}.mp4'
            if polished and view == 'Over':
                source = frames(name, view, count * 4)
                run('-framerate', '60', '-i', source, '-vf', label(width, [(0, count * 4, i)]),
                    *codec, f'{name}/Over-quarter.mp4')
                run('-framerate', '240', '-i', source, '-vf',
                    r'select=not(mod(n\,4)),setpts=N/(60*TB),' + label(width, [(0, count, i)]),
                    '-r', '60', *codec, path)
            else:
                run('-framerate', '60', '-i', frames(name, view, count),
                    '-vf', label(width, [(0, count, i)]), *codec, path)
            inputs.extend(['-i', path])
        overview(inputs, f'Overview-{view}.mp4')
    if polished:
        compare()
    guide = 'POLISH2.md' if '--second' in sys.argv else ('POLISH.md' if polished else 'README.md')
    shutil.copyfile(Path(__file__).with_name(guide), out / 'README.md')


def sequence():
    if polished:
        ranges = [(a * 3 // 4, b * 3 // 4, i) for a, b, i in zip(chain, chain[1:], (4, 0, 1, 2, 3, 5))]
        run('-framerate', '60', '-i', frames('chain', 'Chain', chain[-1] * 3 // 4),
            '-vf', label(800, ranges), *codec, 'chain-Over.mp4')
        return
    for scale, suffix in [(1, ''), (4, '-quarter')]:
        ranges = [(a * 3 * scale // 4, b * 3 * scale // 4, i) for a, b, i in zip(chain, chain[1:], (0, 5, 4, 1))]
        filters = 'select=not(mod(n\\,4)),setpts=N/(60*TB),' if scale == 1 else ''
        run('-framerate', str(240 // scale), '-i', frames('chain', 'Chain', chain[-1] * 3),
            '-vf', filters + label(800, ranges), '-r', '60', *codec, f'chain-Over{suffix}.mp4')


if '--chain' not in sys.argv:
    singles()
if '--singles' not in sys.argv:
    sequence()
