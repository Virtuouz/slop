"""Input opportunity audit at nominal speed. Does not infer DPS from a button press."""
from pathlib import Path
import argparse
import json
import math
import re

root = Path(__file__).resolve().parents[2]
combat = Path('mods/combat')
graphs = combat/'src/main/resources/data/slop_combat/slop_combat/graph'
parser = argparse.ArgumentParser()
parser.add_argument('mace', type=Path)
parser.add_argument('glaive', type=Path)
args = parser.parse_args()


def read(path):
    return json.loads(path.read_text())


def reach(lo, hi, period):
    return sum(any(lo <= tick <= hi for tick in range(phase, math.ceil(hi)+1, period))
               for phase in range(period))


def window(node, buffer):
    end = node['ticks']
    last = max(b['at'][-1] for b in node['blows'])
    return end - min(4, (end-last)/2) - buffer, end


def emit(name, lo, hi, changed=False):
    new = (hi-1, hi) if changed else (lo, hi)
    print(f'{name:24} {lo:6.2f}..{hi:6.2f}  mash3 {reach(lo,hi,3)}/3 -> {reach(*new,3)}/3'
          f'  timed {math.floor(new[1]) >= new[0]}')


for name, node in read(root/graphs/'sword.json')['nodes'].items():
    emit('sword/'+name, *window(node, 6))
hammer = read(root/combat/'build/hammerFixture/data/sketch/slop_combat/profile/cut.json')
for name in ('main','main_slam'):
    node = hammer['rules']['nodes'][name]
    link = next(e for e in node['exits'] if e['on']=='light')
    emit('hammer/'+name, link['open']-node['buffer'], link['yield_at']+link['late'])
for tree, kind in ((args.mace,'mace'),(args.glaive,'glaive')):
    graph = read(tree/graphs/kind/'main.json')
    for name,node in graph['nodes'].items():
        if name.startswith(('main','follow_', 'relay')) and node.get('links') and node.get('blows'):
            emit(kind+'/'+name, *window(node,graph['buffer']), True)

# Hold actual visited nodes and their clocks fixed. Vary only script times and the opening.
folder = args.glaive/'build/review/game1'
script = (folder/'extended.shots').read_text()
for mode in ('timed','mash'):
    take = 'extended-group-'+mode
    start = int(re.search(r'(\d+) film \S+/'+take+' ',script)[1])
    presses = [int(t)-start for t in re.findall(r'(\d+) press key.attack ',script)
               if start <= int(t) < start+300]
    rows = [r for r in map(json.loads,(folder/'trials'/take/'ticks.jsonl').read_text().splitlines())
            if r['side']=='server']
    visits = {}
    for row in rows:
        if row.get('node') in ('main','main_second','relay','relay_second'):
            visits[row['node'],row['tick']-row['age']] = row['age']
    print(mode, len(presses), 'presses,',len(visits),'first/second cuts,',
          sum('node' in r for r in rows),'active ticks')
    for delay in (1,2):
        windows = [(t+lo,t+hi) for (name,t) in visits
                   for lo,hi in [window(graph['nodes'][name], graph['buffer'])]]
        for policy, taps in [('script',presses),('tracked',[int(hi)-delay-1 for _,hi in windows])]:
            old = sum(any(lo <= tap+delay <= hi for tap in taps) for lo,hi in windows)
            new = sum(any(hi-1 <= tap+delay <= hi for tap in taps) for _,hi in windows)
            print(' delay',delay,policy,'eligible',old,'->',new)
