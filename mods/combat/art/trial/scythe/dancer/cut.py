"""Assemble review cuts from Blender Workbench renders. Requires ffmpeg with libass."""
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path('build/review/final')
MOVES = ['left','right','sprintjump-low','sprintjump','sprintjump-falling']
CODEC = ['-c:v','libx264','-threads','4','-crf','15','-pix_fmt','yuv420p','-movflags','+faststart']


def encode(*args):
    subprocess.run(['ffmpeg','-v','error','-y',*args],cwd=ROOT,check=True)


def timecode(frame):
    seconds,ms = divmod(frame*25,1000)
    return f'00:00:{seconds:02},{ms:03}'


def labels(name,cues):
    path = f'{name}/titles.srt'
    (ROOT/path).write_text(''.join(
        f'{i+1}\n{timecode(a)} --> {timecode(b)}\n{text}\n\n'
        for i,(a,b,text) in enumerate(cues)))
    style = ('Fontname=DejaVu Sans,Fontsize=17,Bold=1,Alignment=7,MarginL=16,MarginV=14,'
             'BorderStyle=3,Outline=3,OutlineColour=&H00261B12,Shadow=0')
    return f"subtitles={path}:force_style='{style}'"


def sheet(name,ticks,view):
    suffix = "Body" if view=="Body" else "Poses"
    layout = '4x3'
    title = labels(name,[(i*4,i*4+4,str(tick) if view=='Body' else f'{name.upper()}   /   {tick}') for i,tick in enumerate(ticks)])
    # Feed just the selected drawings at ten frames per second.
    files = [ROOT/name/view/f'{int(tick*4):04}.png' for tick in ticks]
    crop = 'crop=456:380:110:160,' if view=='Body' else ''
    filters = f'{crop}{title},scale=540:-2,tile={layout}:padding=4:color=0x121b26'
    subprocess.run(['ffmpeg','-v','error','-y','-framerate','10','-f','image2pipe','-c:v','png',
                    '-i','-','-vf',filters,'-frames:v','1','-q:v','2',f'{name}-{suffix}.jpg'],
                   input=b''.join(p.read_bytes() for p in files),cwd=ROOT,check=True)


def films(name):
    ticks = json.loads((ROOT/name/'ticks.json').read_text())
    sheet(name,ticks,"Over")
    sheet(name,ticks,"Body")
    for view in ('Over','Side'):
        # The last sample is the end boundary. Include it only on the sheet.
        for rate in ([80,20] if view=='Over' else [80]):
            suffix = '-quarter' if rate==20 else ''
            encode('-framerate',str(rate),'-i',f'{name}/{view}/%04d.png',
                   '-frames:v',str(ticks[-1]*4),*CODEC,f'{name}-{view}{suffix}.mp4')


def overview():
    cues = []
    files = []
    start = 0
    for name in MOVES:
        end = start+2*json.loads((ROOT/name/'ticks.json').read_text())[-1]
        label = {'sprintjump-low':'RISING','sprintjump':'APEX','sprintjump-falling':'FALLING'}.get(name)
        key = 'SPRINT + JUMP + ATTACK   /   '+label if label else name.upper()+' + ATTACK'
        cues.append((start,end,key))
        files.append(f"file '{name}-Over.mp4'\n")
        start = end
    (ROOT/'cuts.txt').write_text(''.join(files))
    encode('-f','concat','-i','cuts.txt','-vf',labels('.',cues),*CODEC,'Overview.mp4')


def comparison():
    # Identical lengths and order. Preserve all 540 samples on both sides.
    filters = []
    for i,title in enumerate(('B   /   ea61325b9','FINAL')):
        caption = labels(MOVES[i],[(0,300,title)]).replace('Alignment=7','Alignment=2').replace('MarginV=14','MarginV=4')
        filters.append(f'[{i}:v]pad=iw:ih+56:0:0:0x121b26,{caption}[v{i}]')
    encode('-i','../weight/B-Overview.mp4','-i','Overview.mp4','-filter_complex',
           ';'.join(filters+['[v0][v1]hstack']),*CODEC,'B-beside-final.mp4')


def hands():
    files = []
    cues = []
    for name in ['left','right','sprintjump','sprintjump-low','sprintjump-falling']:
        for p in sorted((ROOT/name/'Hands').glob('*.png')):
            if name.startswith('sprintjump-') and int(p.stem) not in (14,24):
                continue
            start = len(files)*4
            cues.append((start,start+4,f'{name.upper()}   /   {int(p.stem)/4:g}'))
            files.append(p)
    title = labels('.',cues)
    subprocess.run(['ffmpeg','-v','error','-y','-framerate','10','-f','image2pipe','-c:v','png',
                    '-i','-','-vf',f'{title},tile=4x7:padding=6:color=0x121b26',
                    '-frames:v','1','-q:v','2','hands.jpg'],
                   input=b''.join(p.read_bytes() for p in files),cwd=ROOT,check=True)


for clip in sys.argv[1:] or [*MOVES,'overview','comparison','hands']:
    if clip=='overview':
        overview()
    elif clip=='comparison':
        comparison()
    elif clip=='hands':
        hands()
    else:
        films(clip)
