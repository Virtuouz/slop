"""Assemble Workbench frames. FFmpeg with libass and libx264."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

out = Path(sys.argv[1]).resolve()
starts = json.loads((out/'starts.json').read_text())
names = [n for n in starts if n != 'chain']
backs = names == ['A', 'B']
polish = "rough-back" in names
if polish:
    names = [n for n in names if not n.startswith("rough-")]
ffmpeg = os.environ.get('FFMPEG', 'ffmpeg')


def run(*args):
    subprocess.run([ffmpeg, '-loglevel', 'error', '-y', '-filter_threads', '3', *args],
                   check=True, cwd=out/'frames')


def labels(file, lines, w, h):
    def stamp(frame):
        t = round(frame*100/60)
        return f'0:00:{t//100:02}.{t%100:02}'

    ass = f"""[Script Info]
ScriptType: v4.00+
PlayResX: {w}
PlayResY: {h}
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Key,DejaVu Sans,32,&H00F6FAFF,&H00FFFFFF,&H00241C16,&H00241C16,-1,0,0,0,100,100,1,0,3,6,0,7,24,24,22,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    for a, b, label in lines:
        ass += f'Dialogue: 0,{stamp(a)},{stamp(b)},Key,,0,0,0,,{label}\n'
    (out/'frames'/file).write_text(ass)
    return 'ass='+file


def sheet(name, view):
    ticks = json.loads((out/name/'marks.json').read_text())['poses']
    body = view == 'Body'
    base = 'crop=336:452:182:88,' if body else ''
    width, height = (336, 452) if body else (960, 600)
    if polish and body:
        base = "crop=504:600:100:0,"
        width, height = 504, 600
    text = labels('poses.ass', [(i*60, (i+1)*60, f'{t:g}') for i, t in enumerate(ticks)], width, height)
    layout = f'tile=4x{(len(ticks)+3)//4}:padding=4:color=0x26313B'
    run('-framerate', '1', '-i', f'{name}/{view}/%03d.png', '-vf', base+text+','+layout,
        '-frames:v', '1', '-q:v', '2', out/name/(view+'.jpg'))


def movie(source, dest, filters='null', fps=60):
    run('-framerate', str(fps), '-pattern_type', 'glob', '-i', str(source/'*.png'),
        '-vf', filters, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '16', '-threads', '4',
        '-movflags', '+faststart', dest)


def reel(view):
    folder = out/'frames'/('overview'+view)
    folder.mkdir(exist_ok=True)
    for old in folder.glob('*.png'):
        old.unlink()
    lines = []
    index = 0
    for name in names:
        source = out/'frames'/name/view
        files = sorted(source.glob('*.png'))
        length = json.loads((out/name/'marks.json').read_text())['poses'][-1]
        assert len(files) == 3*length, (source, len(files))
        if backs and view == 'Over':
            movie(source, out/f'{name}-Over-quarter.mp4', 'fps=60', 15)
        elif not backs:
            movie(source, out/name/(view+'.mp4'))
        label = 'SPRINT + JUMP' if name == 'sprintjump' else name.upper()
        if backs:
            label = {'A': 'A   BACK-DRAG', 'B': 'B   BACK-SHOVE'}[name]
        lines.append((index, index+len(files), label))
        if name != names[-1]:
            files.extend([files[-1]]*30)
        for f in files:
            (folder/f'{index:04}.png').symlink_to(f)
            index += 1
    prefix = 'both' if backs else 'Overview'
    movie(folder, out/f'{prefix}-{view}.mp4',
          labels(view+'.ass', lines, 960 if view == 'Over' else 1000, 600))


def compare():
    columns = ['rough-', '']
    frames = out/'frames'
    index = 0
    lines = []
    for col in columns:
        folder = frames/(col+'pair')
        folder.mkdir(exist_ok=True)
        for f in folder.glob('*.png'):
            f.unlink()
    for name in names:
        files = [sorted((frames/(col+name)/'Over').glob('*.png')) for col in columns]
        duration = max(map(len, files))
        label = 'SPRINT + JUMP' if name == 'sprintjump' else name.upper()
        lines.append((index, index+duration, 'ROUGH    /    '+label))
        lines.append((index, index+duration, r'{\pos(984,22)}POLISH    /    '+label))
        count = duration+(0 if name == names[-1] else 30)
        for col, seq in zip(columns, files):
            for i in range(count):
                (frames/(col+'pair')/f'{index+i:04}.png').symlink_to(seq[min(i, len(seq)-1)])
        index += count
        movie(frames/name/'Over', out/name/'Over-quarter.mp4', 'fps=60', 15)
    text = labels('pair.ass', lines, 1920, 600)
    run('-framerate', '60', '-i', 'rough-pair/%04d.png', '-framerate', '60', '-i', 'pair/%04d.png',
        '-filter_complex', 'hstack,'+text, '-c:v', 'libx264', '-pix_fmt', 'yuv420p',
        '-crf', '16', '-threads', '4', '-movflags', '+faststart', out/'rough-beside-polish-Over.mp4')


for task in sys.argv[2:] or ['sheets', 'Over', 'Side']:
    if task == 'sheets':
        for name in names:
            for view in ('Poses', 'Body'):
                sheet(name, view)
        shutil.copyfile(Path(__file__).with_name('POLISH.md' if polish else 'BACK.md' if backs else 'README.md'), out/'README.md')
    else:
        reel(task)
        if task == 'Over' and polish:
            compare()
        elif task == 'Over' and not backs:
            source = out/'frames/chain/Over'
            movie(source, out/'chain-Over.mp4')
            movie(source, out/'chain-Over-quarter.mp4', 'fps=60', 15)
