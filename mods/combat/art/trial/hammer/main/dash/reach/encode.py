"""Burn route, initial range and simulated contacts into both reviews."""
import json
from pathlib import Path
import subprocess
import sys

out = Path('build/review/reach')
takes = json.loads((out/'takes.json').read_text())


def stamp(f):
    return f'0:00:{f//40:02}.{(f%40)*100//40:02}'


for view, width in [('Over', 800), ('Side', 1080)]:
    labels = f"""[Script Info]
PlayResX: {width}
PlayResY: 600
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Key,DejaVu Sans,23,&H00FFFFFF,&H00FFFFFF,&H001E1711,&H001E1711,-1,0,0,0,100,100,0,0,1,0,0,7,24,16,21,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    for i, take in enumerate(takes):
        name = take['route']
        for j, (a, b) in enumerate([(0, 26), (26, 58), (58, 112)]):
            route = ('A  D  W' if name == 'mixed' else name.upper())
            result = {'H':'HEAD', 'S':'SHAFT', '-':'MISS'}[take['hits'][j]]
            text = f"{route}     {take['distance']:.1f} blocks     {j+1} / 3     "+r'{\c&H79E6FF&}'+result
            labels += f'Dialogue: 0,{stamp(i*112+a)},{stamp(i*112+b)},Key,,0,0,0,,{text}\n'
    (out/f'{view}.ass').write_text(labels)
    assert len(list((out/view).glob('*.png'))) == len(takes)*112
    subprocess.run([str(Path(sys.argv[1]).resolve()), '-v','error','-y','-framerate','40',
                    '-i',f'{view}/%04d.png','-vf',
                    f'drawbox=12:12:468:44:0x101c29@0.86:fill,ass={view}.ass',
                    '-c:v','libx264','-crf','15','-preset','veryfast','-pix_fmt','yuv420p',
                    f'Overview-{view}.mp4'],cwd=out,check=True)
