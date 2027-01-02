"""Encode the Workbench frames, with the current input burnt into every view."""
from pathlib import Path
import subprocess
import sys

out = Path(sys.argv[1]).resolve()
ffmpeg = str(Path(sys.argv[2]).resolve())
names = ['none', 'forward', 'back', 'left', 'right', 'mixed']
keys = dict(none='–', forward='W', back='S', left='A', right='D')


def run(*args):
    subprocess.run([ffmpeg, '-v', 'error', '-y', *args], cwd=out, check=True)


def time(frame):
    return f'0:00:{frame//40:02}.{(frame%40)*100//40:02}'


polish = '--polish' in sys.argv
for view in (['Over', 'Side'] if polish else ['Over', 'Side', 'Top']):
    width = 1080 if view == 'Side' else 800
    labels = f"""[Script Info]
PlayResX: {width}
PlayResY: 600
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Key,DejaVu Sans,25,&H00FFFFFF,&H00FFFFFF,&H001E1711,&H001E1711,-1,0,0,0,100,100,0,0,1,0,0,7,24,16,21,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    for i, name in enumerate(names):
        route = ['left', 'right', 'forward'] if name == 'mixed' else [name]*3
        for j, (a, b) in enumerate([(0, 26), (26, 58), (58, 112)]):
            key = route[j]
            label = r'{\c&H79E6FF&}'+keys[key]+r'{\c&HFFFFFF&}   '+key.upper()
            label += r'    {\fs20\c&HCDD4BF&}'+('MIX   ' if name == 'mixed' else '')+f'{j+1} / 3'
            labels += f'Dialogue: 0,{time(i*112+a)},{time(i*112+b)},Key,,0,0,0,,{label}\n'
    (out/f'{view}.ass').write_text(labels)
    film = 'Top.mp4' if view == 'Top' else f'Overview-{view}.mp4'
    assert len(list((out/'frames'/view).glob('*.png'))) == 672
    run('-framerate', '40', '-pattern_type', 'glob', '-i', f'frames/{view}/*.png',
        '-vf', f'drawbox=12:12:280:44:0x101c29@0.86:fill,ass={view}.ass',
        '-c:v', 'libx264', '-crf', '15', '-preset', 'veryfast', '-pix_fmt', 'yuv420p',
        '-g', '112', '-keyint_min', '112', '-sc_threshold', '0', '-bf', '0', film)
    if view == 'Top':
        continue
    for i, name in enumerate(names):
        run('-ss', str(2.8*i), '-i', film, '-frames:v', '112', '-c', 'copy', f'{name}/{view}.mp4')

if polish:
    def titles(file, width, height, labels, size):
        header = (out/'Side.ass').read_text().split('Dialogue:')[0]
        header = header.replace('1080', str(width)).replace('600', str(height)).replace('Sans,25', f'Sans,{size}')
        for x, y, text in labels:
            header += rf'Dialogue: 0,0:00:00.00,0:00:20.00,Key,,0,0,0,,{{\an8\pos({x},{y})}}{text}'+'\n'
        (out/file).write_text(header)

    titles('compare.ass', 1600, 648, [(400, 9, 'ROUGH'), (1200, 9, 'POLISH')], 26)
    run('-i', '../rough/Overview-Over.mp4', '-i', 'Overview-Over.mp4',
        '-filter_complex', 'hstack,pad=1600:648:0:48:0x101c29,ass=compare.ass',
        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '15', 'rough-beside-polish.mp4')
    labels = [(100+340*i+170, 12, name.upper()) for i, name in enumerate(names[:5])]
    labels += [(50, 195+310*i, t) for i, t in enumerate(('5', '18.5', '36.5'))]
    titles('poses.ass', 1800, 990, labels, 30)
    run('-i', 'frames/Body/%04d.png', '-vf',
        'alphaextract,negate,crop=340:310:120:210,tile=5x3,format=yuv444p,'
        'pad=1800:990:100:60:0x101c29,ass=poses.ass',
        '-frames:v', '1', '-q:v', '2', 'silhouettes.jpg')
else:
    run('-i', 'none/Side.mp4', '-i', 'forward/Side.mp4', '-filter_complex', 'hstack',
        '-c:v', 'libx264', '-crf', '15', 'beside.mp4')
    for i, name in enumerate(names):
        run('-start_number', str(i*16), '-i', 'frames/Body/%04d.png', '-vf',
            'alphaextract,negate,crop=450:420:70:160,scale=450:420,tile=4x4', '-frames:v', '1', '-q:v', '2', f'{name}-Body.jpg')
