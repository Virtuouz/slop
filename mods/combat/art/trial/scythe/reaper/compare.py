"""Assemble the two native-speed films and a press-aligned comparison."""
import json
from pathlib import Path
import subprocess
import sys
import tempfile

root, even = (Path(p).resolve() for p in sys.argv[1:])
order = ['forward','back','crouch','jump','sprint']
style = 'FontName=DejaVu Sans,FontSize=17,Bold=1,Alignment=7,MarginL=13,MarginV=12,Outline=1,Shadow=0'
encode = ['-c:v','libx264','-threads','6','-crf','15','-pix_fmt','yuv420p','-movflags','+faststart']


def run(*args):
    subprocess.run(['ffmpeg','-loglevel','error','-y',*args],cwd=folder,check=True)


def stamp(t):
    return f'00:00:{t//20:02d},{t%20*50:03d}'


with tempfile.TemporaryDirectory(dir=root) as tmp:
    folder = Path(tmp)
    panels = []
    lengths = {s:[json.loads((p/m/'ticks.json').read_text())[-1] for m in order]
               for s,p in [('Now',even),('A',root/'A'),('B',root/'B')]}
    longest = list(map(max,zip(*lengths.values())))
    for s, durations in lengths.items():
        for aligned in ([True] if s == 'Now' else [False,True]):
            start = 0
            titles = []
            for i,(m,n) in enumerate(zip(order,durations)):
                end = start+(longest[i] if aligned else n)
                title = (s+'   ' if aligned else '')+m.upper()
                titles.append(f'{i+1}\n{stamp(start)} --> {stamp(end)}\n{title}\n\n')
                if s == 'Now':
                    run('-i',even/(m+'-Over.mp4'),'-start_number','0',m+'%04d.png')
                for k in range(4*(end-start)):
                    frame = min(k,4*n-1)
                    src = folder/f'{m}{frame:04d}.png' if s=='Now' else root/s/m/'Over'/f'{frame:04d}.png'
                    if not src.is_file():
                        raise FileNotFoundError(src)
                    (folder/f'f{start*4+k:04d}.png').symlink_to(src)
                start = end
            (folder/'titles.srt').write_text(''.join(titles))
            movie = folder/(s+'.mp4') if aligned else root/(s+'-Overview.mp4')
            run('-framerate','80','-i','f%04d.png','-vf',
                f"subtitles=titles.srt:force_style='{style}'",*encode,movie)
            if aligned:
                panels.extend(['-i',movie])
            for frame in folder.glob('f[0-9]*.png'):
                frame.unlink()
    run(*panels,'-filter_complex','hstack=inputs=3',*encode,root/'compare.mp4')
