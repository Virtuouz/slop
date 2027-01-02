"""Compare uncompressed 960x540 captures of the same fixed-camera script."""
import json
import os
from pathlib import Path
import subprocess
import sys

# First and last frames inclusive. Each crop stays in one camera take.
AREAS = {
    "palm": ("blasts", (546, 202, 210, 158), [(24+i, 54+i) for i in (0,60,120)]),
    "blast": ("blasts", (210, 84, 552, 324), [(55+i, 78+i) for i in (0,60,120)]),
    "beam": ("beam", (112, 120, 548, 260), [(25, 87)]),
    "doom": ("doom", (140, 76, 588, 350), [(24, 395)]),
    "bubble": ("rest", (328, 152, 248, 246), [(18, 166)]),
    "prison": ("rest", (484, 126, 124, 184), [(216, 262)]),
    "teleport": ("rest", (72, 106, 810, 306), [(291, 311)]),
}


def measure(root, name, crop, spans):
    x,y,w,h = crop
    folder = root / name
    times = [v['t'] for line in (folder/'trace.jsonl').open()
             if (v := json.loads(line)).get('pictures',0) > 0
             for _ in range(v['pictures'])]
    cmd = [os.getenv('FFMPEG','ffmpeg'), '-v','error','-i',str(folder/'%05d.png'),
           '-vf',f'crop={w}:{h}:{x}:{y},format=gbrp,tblend=all_mode=difference',
           '-pix_fmt','gbrp','-f','rawvideo','-']
    changed = [0]
    threshold = bytes(int(i >= 10) for i in range(256))
    with subprocess.Popen(cmd, stdout=subprocess.PIPE) as proc:
        while frame := proc.stdout.read(3*w*h):
            assert len(frame)==3*w*h
            changed.append(frame.translate(threshold).count(1))
    if proc.returncode: raise RuntimeError(name)
    total = moving = longest = uneven = 0
    for a,b in spans:
        still = 0
        for i in range(a+1,b+1):
            total += 1
            uneven += abs(times[i]-times[i-1]-1/3) > .001
            if changed[i] >= 24:
                moving += 1
                still = 0
            else:
                still += 1
                longest = max(longest,still)
    return moving,total,round(100*moving/total,2),longest,uneven


if __name__ == "__main__":
    print("take","effect","changed","pairs","percent","longest","uneven",sep="\t")
    for folder in sys.argv[1:]:
        for effect,args in AREAS.items():
            print(Path(folder).name,effect,*measure(Path(folder),*args),sep="\t",flush=True)
