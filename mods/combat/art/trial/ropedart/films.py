"""Encode Blender frames and lay out the pose sheets with FFmpeg."""
from pathlib import Path
from subprocess import run
import os
import sys
import tempfile

ROOT = Path('build/review/polish')
FF = os.environ.get('FFMPEG','ffmpeg')
# Start frame, caption, local pose ticks.
CUTS = {
    'Short':(0,'SHORT   /   Five blows',[0,10,13,16,18,22,25,27,29,34,37,40]),
    'Long':(123,'LONG   /   Four shots',[1,5,12,15,19,21,24,27,30,33,37,42]),
    'SwitchOut':(264,'SWITCH   /   Short to long',[0,2,4,5,6,8,10,12,14,15,17,19]),
    'SwitchIn':(324,'SWITCH   /   Long to short',[0,3,5,6,8,10,12,14,15,16,19,21]),
    'Ledge':(390,'HOOK   /   Seven across, four up',[0,4,7,10,13,17,21,25,28,31,37,43]),
    'Stab':(522,'CLOSING LINE   /   Stab',[0,3,6,9,11,13,16,19,22,24,27,31]),
    'Behind':(636,'CLOSING LINE   /   Around the back',[0,4,6,9,11,13,16,19,22,25,30,35]),
    'Vault':(744,'CLOSING LINE   /   Over the head',[0,4,6,9,13,16,18,22,25,27,29,36]),
    'Pull':(861,'BACK + HOOK   /   Pull him in',[0,4,7,10,13,15,17,18,20,23,26,29]),
    'Manual':(951,'LONG   /   Stab',[0,6,9,16,22,27,30,32,34,36,40,42]),
    'chain':(1083,'CHAIN',[0,15,24,34,42,45,50,55,62,70,75,82,86,94,106,125,135,141,155,167,171,176,181,188,201,206,215,225,231,237])
}


def stamp(seconds):
    centis = round(seconds*100)
    return f'0:00:{centis//100:02}.{centis%100:02}'


def label(path,lines):
    header = """[Script Info]
ScriptType: v4.00+
PlayResX: 960
PlayResY: 540
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Cue,DejaVu Sans,30,&H00F0F4FA,&H00000000,&H002C211D,&H002C211D,-1,0,0,0,100,100,0,0,3,8,0,7,32,32,30,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    path.write_text(header+''.join(f'Dialogue: 0,{stamp(a)},{stamp(b)},Cue,,0,0,0,,{s}\n'
                                  for a,b,s in lines))


def encode(*args):
    run([FF,'-v','error','-y','-threads','4',*map(str,args)],check=True)


def films(temp):
    cuts = list(CUTS.values())
    labels = temp/'titles.ass'
    label(labels,[(a[0]/60,min(b[0]/60,17.35),a[1]) for a,b in zip(cuts,cuts[1:])])
    with labels.open('a') as file:
        file.write('Dialogue: 0,0:00:17.35,0:00:18.05,Cue,,0,0,0,,1   /   Manual switch to Short\n')
    for view in ('Over','Side'):
        for name,start,n,rate in [('Overview',0,1083,60),('chain',1083,714,60),
                                  ('chain',1083,714,15)]:
            if rate==15 and view=='Side':
                continue
            path = ROOT/(f'{name}-{view}'+('-quarter' if rate==15 else '')+'.mp4')
            filters = f'ass={labels}' if not start else 'fps=60'
            encode('-framerate',rate,'-start_number',start,'-i',ROOT/'frames'/view/'%04d.png',
                   '-vf',filters,'-frames:v',n*60//rate,'-c:v','libx264','-threads',5,
                   '-pix_fmt','yuv420p','-preset','veryfast','-crf',15,'-movflags','+faststart',path)

    # Identical order and playback clock, including the same chain of targets.
    versions = temp/'versions.ass'
    label(versions,[(0,30,r'{\an9\pos(930,30)}Round two'),
                    (0,30,r'{\an9\pos(1890,30)}Polish')])
    versions.write_text(versions.read_text().replace('PlayResX: 960','PlayResX: 1920'))
    old = ROOT.parent/'round2'
    encode('-i',old/'Overview-Over.mp4','-i',ROOT/'Overview-Over.mp4',
           '-i',old/'chain-Over.mp4','-i',ROOT/'chain-Over.mp4','-filter_complex',
           f'[0:v][1:v]hstack[a];[2:v][3:v]hstack[b];[a][b]concat=n=2:v=1:a=0,ass={versions}',
           '-r',60,'-threads',5,'-pix_fmt','yuv420p','-preset','veryfast','-crf',15,ROOT/'round2-beside-polish-Over.mp4')


def sheet(temp,name,mode,view):
    start,title,ticks = CUTS[name]
    if name=='Manual':
        title = 'Stab and manual switch'
    labels = temp/'pose.ass'
    label(labels,[(i,i+1,f'{title}    ·    {t:g} t') for i,t in enumerate(ticks)])
    for i,t in enumerate(ticks):
        path = temp/f'{i:02}.png'
        path.unlink(missing_ok=True)
        path.symlink_to((ROOT/mode/view/f'{start+round(t*3):04}.png').resolve())
    height = len(ticks)//3
    size = '640:360' if mode=='frames' else '480:270'
    filters = f'ass={labels},scale={size},tile=3x{height}:padding=3:color=0x17212a'
    if mode=='Body':
        filters = f'crop=560:315:80:201,scale=960:540,{filters}'
    encode('-framerate',1,'-i',temp/'%02d.png','-vf',filters,'-frames:v',1,'-q:v',2,
           ROOT/name/('Body.jpg' if mode=='Body' else f'Poses-{view}.jpg'))


if __name__=='__main__':
    if 'indices' in sys.argv:
        print(*(a+round(t*3) for a,_,ticks in CUTS.values() for t in ticks))
    else:
        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            for name in CUTS:
                for mode,view in [('frames','Over'),('frames','Side'),('Body','Over')]:
                    sheet(temp,name,mode,view)
            films(temp)
