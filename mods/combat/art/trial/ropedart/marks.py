"""Film annotations in ticks, separate from the drawing."""
import json
from pathlib import Path
from subprocess import run
import sys

ROOT = Path('build/review/polish')
SHORT = [('Across',11,13,15),('Diagonal',16,18,20),('Low',22,25,26),
         ('Overhead',27,29,30),('Kneel',35,37,37)]
LONG = [(k,t-3,t,t) for k,t in zip(('Hip','Elbow shot','Kick','High to low'),(15,24,33,42))]
HOOK = [('Hook',4,7,7)]
CLOSE = [('Catch',6,9,9)]
STAB = [('Thrust',15,18,20)]


def offset(seq,t):
    return [(k,a+t,b+t,c+t) for k,a,b,c in seq]


CUES = {
    'Short':(SHORT,[]),
    'Long':(LONG,[]),
    'SwitchOut':([('Retreat',5,8,8)],[]),
    'SwitchIn':([('Shot',0,3,3),('Turn',11,15,18)],[]),
    'Ledge':(HOOK,[[7,27]]),
    'Stab':(CLOSE+offset(STAB,9),[[9,22]]),
    'Behind':(CLOSE,[[9,25]]),
    'Vault':(CLOSE,[[9,23]]),
    'Pull':([('Anchor',4,7,7)],[[7,21]]),
    'Manual':(CLOSE+offset(STAB,9)+[('Switch',36,40,42)],[[9,22]]),
    'chain':(LONG[:2]+offset(STAB,24)+[('Switch',51,55,57)]+offset(SHORT,57)+
             [('Retreat',103,106,106),('Yank',122,125,125),('Ride',152,155,155)]+offset(HOOK,194),
             [[24,37],[125,139],[155,171],[201,221]])
}


if __name__=='__main__':
    for name,(seq,pins) in CUES.items():
        folder = ROOT/name
        marks = dict(tool='tip',mass='Dart',tool_share=.005,pins=pins,
                     swings=[dict(name=k,start=a,contact=b,end=c,
                                  grip='long' if c==b or k=='Thrust' else 'short') for k,a,b,c in seq])
        path = folder/'marks.json'
        path.write_text(json.dumps(marks,indent=2)+'\n')
        result = run([sys.executable,'-I',sys.argv[1],folder/'world.json',path],
                     capture_output=True,text=True)
        if result.returncode not in (0,1) or result.stderr:
            raise RuntimeError(result.stderr)
        (folder/'motion.txt').write_text(result.stdout)
        print(name,result.stdout)

    # Times are local gameplay ticks. End is the exclusive playback boundary.
    follow = dict(Short=38,Long=42,SwitchOut=13,SwitchIn=18,Ledge=39,
                  Stab=30,Behind=30,Vault=35,Pull=21,Manual=42,chain=233)
    links = {}
    for name,(swings,pins) in CUES.items():
        folder = ROOT/name
        end = len(json.loads((folder/'ticks.json').read_text()))-1
        links[name] = dict(start=0,end=end,follow_up=follow[name],
                           contacts=[b for _,_,b,_ in swings],pins=pins,
                           entry='Short' if name in ('Short','SwitchOut') else 'Long',
                           exit='Short' if name in ('Short','Manual','SwitchIn') else 'Long')
        (folder/'links.json').write_text(json.dumps(links[name],indent=2)+'\n')
    (ROOT/'links.json').write_text(json.dumps(links,indent=2)+'\n')
