"""Pair B with final at real speed. Run after review.py."""
from pathlib import Path
import json
import subprocess
import sys
import tempfile

root, previous = (Path(p).resolve() for p in sys.argv[1:])
order = ['forward','back','crouch','jump','sprint']


def run(*args):
    subprocess.run(['ffmpeg','-loglevel','error','-y',*args],cwd=work,check=True)


with tempfile.TemporaryDirectory(dir=root) as folder:
    work = Path(folder)
    captions = []
    for name in order:
        src = root/name/'Hands'
        for i,t in enumerate((src/'ticks.txt').read_text().split()):
            n = len(captions)
            (work/f'{n:02d}.png').symlink_to((src/f'{i:04d}.png').resolve(strict=True))
            captions.append(f'{n+1}\n00:00:{n:02d},000 --> 00:00:{n+1:02d},000\n{name.upper()}   {t}\n\n')
    (work/'hands.srt').write_text(''.join(captions))
    style = 'FontName=DejaVu Sans,FontSize=15,Bold=1,Alignment=7,MarginL=8,MarginV=6,Outline=1,Shadow=0'
    run('-framerate','1','-i','%02d.png','-vf',
        f"subtitles=hands.srt:force_style='{style}',tile=5x5:padding=5:color=white",
        '-frames:v','1','-q:v','2',root/'hands.jpg')

    # Pad only after Jump in this comparison. Sprint starts together.
    (work/'b.srt').write_text('1\n00:00:00,000 --> 00:00:07,000\nB\n')
    (work/'final.srt').write_text('1\n00:00:00,000 --> 00:00:07,000\nFINAL\n')
    style = style.replace('Alignment=7','Alignment=9')
    boundary = 4*sum(json.loads((root/m/'ticks.json').read_text())[-1] for m in order[:-1])
    run('-i',previous,'-i',root/'Overview.mp4','-filter_complex',
        f"[0:v]subtitles=b.srt:force_style='{style}'[b];"
        f"[1:v]trim=end_frame={boundary},tpad=stop_mode=clone:stop=16[head];"
        f"[1:v]trim=start_frame={boundary},setpts=PTS-STARTPTS[tail];"
        f"[head][tail]concat=n=2:v=1:a=0,subtitles=final.srt:force_style='{style}'[f];"
        "[b][f]hstack=shortest=1",'-r','80','-c:v','libx264','-threads','5','-crf','15',
        '-pix_fmt','yuv420p','-movflags','+faststart',root/'B-beside-final.mp4')
