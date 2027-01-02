"""Assemble Workbench frames and add input captions at the real cut times."""
import json
from pathlib import Path
import subprocess
import sys

root = Path(sys.argv[1]).resolve()
order = ['forward', 'back', 'crouch', 'jump', 'sprint']
encode = ['-c:v', 'libx264', '-crf', '15', '-pix_fmt', 'yuv420p', '-movflags', '+faststart']


def ffmpeg(*args):
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', *args], cwd=root, check=True)


def stamp(t):
    return f'00:00:{t//20:02d},{t%20*50:03d}'


captions = []
start = 0
for i, name in enumerate(order):
    ticks = json.loads((root/name/'ticks.json').read_text())
    end = start+ticks[-1]
    captions.append(f'{i+1}\n{stamp(start)} --> {stamp(end)}\n{name.upper()}\n\n')
    start = end
    for view in ['Over', 'Side', 'Over-quarter']:
        rate = '20' if view.endswith('quarter') else '80'
        ffmpeg('-framerate', rate, '-i', f"{name}/{view.split('-')[0]}/%04d.png",
               '-frames:v', str(4*ticks[-1]), *encode, f'{name}-{view}.mp4')
    cols = 5 if len(ticks) == 10 else 4 if len(ticks) % 4 == 0 else 3
    tile = f'tile={cols}x{len(ticks)//cols}:padding=4:color=white'
    ffmpeg("-i", f"{name}/Body/%04d.png", "-vf", "crop=480:374:50:130,"+tile,
           "-frames:v", "1", "-q:v", "2", f"{name}-Body.jpg")
    ffmpeg('-i', f'{name}/poses/%04d.png', '-vf', tile, '-frames:v', '1',
           '-q:v', '2', f'{name}-Poses.jpg')

(root/'keys.srt').write_text(''.join(captions))
(root/'order.txt').write_text(''.join(f"file '{n}-Over.mp4'\n" for n in order))
style = 'FontName=DejaVu Sans,FontSize=17,Bold=1,Alignment=7,MarginL=13,MarginV=12,Outline=1,Shadow=0'
ffmpeg('-f', 'concat', '-safe', '0', '-i', 'order.txt', '-vf',
       f"subtitles=keys.srt:force_style='{style}'", *encode, 'Overview.mp4')

# Match presses across versions. Only the comparison holds the final frame
# of a shorter take. Keep the attacks at their native 80 fps on both sides.
if len(sys.argv) > 2:
    rough = Path(sys.argv[2]).resolve()
    inputs = []
    filters = []
    for i, (name, length) in enumerate(zip(order, [24, 25, 26, 26, 23])):
        inputs.extend(['-i', f'{name}-Over.mp4'])
        filters.append(f'[{i+1}:v]tpad=stop_mode=clone:stop={4*length},'
                       f'trim=end_frame={4*length},setpts=PTS-STARTPTS[v{i}]')
    streams = ''.join(f'[v{i}]' for i in range(len(order)))
    filters.append(f'{streams}concat=n={len(order)}:v=1:a=0[now]')
    filters.append('[0:v][now]hstack=shortest=1')
    ffmpeg('-i', str(rough), *inputs, '-filter_complex', ';'.join(filters),
           '-r', '80', *encode, 'Rough-vs-Now.mp4')
