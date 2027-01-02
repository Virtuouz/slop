"""Label the unmodified main take and three 80 fps weight studies."""
import json
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory


def compare(review, view):
    grid = view == 'Over'
    takes = [('now', review/'even', 'main')]
    takes.extend((n, review/'weight', n) for n in 'ABC')
    frames = [len(json.loads((folder/label/'world.json').read_text()))
              for _, folder, label in takes]
    args = ['ffmpeg', '-v', 'error', '-y']
    filters = []
    with TemporaryDirectory() as work:
        for i, (name, folder, label) in enumerate(takes):
            args += ['-i', str(folder/f'{label}-{view}.mp4')]
            title = Path(work)/f'{name}.srt'
            title.write_text(f'1\n00:00:00,000 --> 00:00:12,000\n{name}\n')
            pad = f'tpad=stop_mode=clone:stop={max(frames)+1-frames[i]},' if grid else ''
            filters.append(f"[{i}:v]{pad}subtitles={title.name}:force_style='Fontname=DejaVu Sans,"
                           "Fontsize=17,Bold=1,Alignment=7,MarginL=10,MarginV=9,BorderStyle=3,"
                           f"Outline=2,OutlineColour=&H00261B12,Shadow=0',setsar=1,setpts=PTS-STARTPTS[v{i}]")
        layout = (f'xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0,fps=80,trim=end_frame={max(frames)}'
                  if grid else 'concat=n=4:v=1:a=0,fps=80')
        filters.append('[v0][v1][v2][v3]'+layout)
        out = review/'weight'/('together.mp4' if grid else 'Side-all.mp4')
        subprocess.run(args+['-filter_complex', ';'.join(filters), '-c:v', 'libx264',
                             '-threads', '5', '-crf', '16', '-pix_fmt', 'yuv420p',
                             '-movflags', '+faststart', str(out)], cwd=work, check=True)


if __name__ == '__main__':
    for view in ('Side', 'Over'):
        compare(Path(sys.argv[1]).resolve(), view)
