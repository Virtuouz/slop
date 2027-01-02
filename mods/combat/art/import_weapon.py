"""Convert quarter-tick game exports to SLCP v2 clips and server tracks."""
import argparse
import json
import math
from pathlib import Path
import re
import struct
import sys
import tarfile

JOINTS = ['hips', 'waist', 'chest', 'head'] + [
    f'{joint}.{side}' for side in 'rl'
    for joint in ('arm', 'elbow', 'wrist', 'leg', 'knee', 'ankle', 'toe')]
BODY = [key for key in JOINTS if not key.startswith(('ankle', 'toe'))]


def pose(row, key, origin, weapon=False):
    x, y, z, w, i, j, k = row['tracks'][key]
    if not all(map(math.isfinite, (x, y, z, w, i, j, k))) or abs(math.hypot(w,i,j,k)-1) > .001:
        raise ValueError(f'invalid {key} transform at {row["tick"]}')
    q = (i, -k, j, w)
    if weapon:
        # Rotate the local shaft from Blender +Z to game +Z.
        q = tuple(v / math.sqrt(2) for v in (w+i, j-k, k+j, w-i))
    return (x-origin[0], z, origin[1]-y, *q)


def track(row, key, pivot):
    # The world-space sweep uses left/up/forward. JointTake uses model space,
    # where the two vertical model axes are reversed (see dense.py).
    x, y, z, i, j, k, w = pose(row, key, row['tracks']['hips'], key == pivot)
    return [row['tick'], x, y, z, i, -j, -k, w]


def clip(rows, pivot):
    names = JOINTS + [pivot]
    origin = rows[0]['tracks']['hips']
    frames = []
    for index, row in enumerate(rows):
        if row['tick'] != index/4:
            raise ValueError(f'expected sample at tick {index/4}, got {row["tick"]}')
        hips = row['tracks']['hips']
        travel = (hips[0]-origin[0] or 0., 0, origin[1]-hips[1] or 0.)
        frames.append(([pose(row, key, hips, key == pivot) for key in names], travel))

    # Clip.read expects the conventional body channels followed by JointTake.
    out = bytearray(b'SLCP\x02')
    out.append(len(BODY))
    for key in sorted(BODY):
        name = key.replace('.', '_').encode()
        out.extend(struct.pack('>H', len(name)) + name + struct.pack('>H', len(rows)))
        for index, (frame, _) in enumerate(frames):
            p = frame[names.index(key)]
            out.extend(struct.pack('>f7h', index/4,
                                   *(round(x*1024/.9375) for x in p[:3]),
                                   *(round(x*32767) for x in p[3:])))
    out.append(0)  # Use the standard first-person view.
    for frame, travel in frames:
        for key, p in zip(names, frame):
            if key in ('hips', 'wrist.r', 'wrist.l'):
                out.extend(struct.pack('>3f', *p[:3]))
            else:
                out.extend(struct.pack('>3h', *(round(x*1000) for x in p[:3])))
            out.extend(struct.pack('>4h', *(round(x*32767) for x in p[3:])))
        out.extend(struct.pack('>3h', *(round(x*1000) for x in travel)))
    return out, [[i/4, *travel] for i, (_, travel) in enumerate(frames)]


def face_origin(rows):
    # The authored pivot is (0,0). Put the initial radius on +Y so the pivot
    # lies straight ahead along -Y. Rotate the entire take once, preserving travel.
    x, y = rows[0]['tracks']['hips'][:2]
    if math.hypot(x, y) < 1e-6:
        raise ValueError('orbit needs a nonzero starting radius')
    angle = math.atan2(x, y)
    c, s = math.cos(angle), math.sin(angle)
    a, b = math.cos(angle/2), math.sin(angle/2)
    for row in rows:
        for v in row['tracks'].values():
            x, y, z, w, i, j, k = v
            v[:] = [c*x-s*y, s*x+c*y, z, a*w-b*k, a*i-b*j, a*j+b*i, a*k+b*w]


def convert(folder, move, orbit=False, drawings=None):
    name = move['name']
    if not re.fullmatch('[a-zA-Z0-9_-]+', name):
        raise ValueError('invalid move name')
    src = move.get('file', move.get('world', name+'.world.json'))
    if Path(src).name != src:
        raise ValueError('world file must be in game/')
    rows = json.loads(drawings[src] if drawings is not None else (folder/src).read_bytes())
    ticks = move.get('ticks') or {k: move[k] for k in ('load','firstHit','lastHit','end') if k in move}
    if 'freeToCancel' not in ticks:
        ticks['freeToCancel'] = move.get('freeToCancel', move.get('cancel', ticks['end']))
    end = ticks['end']
    if not rows or len(rows) != end*4+1:
        raise ValueError(f'{src}: expected {end*4+1} samples, got {len(rows)}')
    if orbit:
        face_origin(rows)
    pivot = 'hammer' if 'hammer' in rows[0]['tracks'] else 'butt'
    data, step = clip(rows, pivot)
    windows, events = [], []
    channels = {pivot}
    for hit in move.get('windows', move.get('hitWindows', move.get('hits', []))):
        start, stop = hit['window'] if 'window' in hit else (hit.get('start', hit.get('open')), hit.get('end', hit.get('close')))
        contact = hit.get('contact', hit.get('tick',hit.get('hit')))
        if contact is None and hit.get('shape') in ('orbit', 'flight'):
            # A continuous sweep has no singled-out frame. Use the end as the cue.
            contact = stop
        if start == stop and hit.get('requires') and start is not None and 0 <= start <= end:
            events.append(dict(tick=start,requires=hit['requires'],damage=hit['damage'],stagger=hit['stagger']))
            continue
        if contact is None or not 0 <= start <= contact <= stop <= end:
            raise ValueError(f'bad hit interval {start}, {contact}, {stop}')
        if start == stop:
            # A point contact occupies one sample in the server's half-open sweep.
            start = min(start, end - .25)
            stop = start + .25
        track_name = hit.get('track',hit.get('socket'))
        line = hit.get('line', hit.get('axis'))
        radius = hit.get('radius', .09)
        if isinstance(line, dict):
            radius = line.get('radius', radius)
            line = [line['from'],line['to']]
        if line == 'links':
            line = ['chain_start','chain_end']
        if isinstance(line, str):
            line = line.split('-')
        if line is None:
            start_key = next((k for k in ('blade','joint','eye',pivot) if k in rows[0]['tracks']))
            line = [track_name]*2 if track_name else [start_key,'tip']
        if 'segment' in hit and isinstance(hit['segment'][0],str):
            line = hit['segment']
        if len(line) != 2:
            raise ValueError('hit line requires two endpoints')
        channels.update(k for k in line if k not in ('chain_start','chain_end'))
        windows.append(dict(start=start, end=stop, contact=contact, line=line,
                            radius=radius, damage=hit['damage'],
                            stagger=hit['stagger'], limit=hit.get('hitsPerEnemy', 1)))
    channels.update({'muzzle', 'ring'} & rows[0]['tracks'].keys())
    channels.update(move.get('sockets', []))
    paths = {key: [track(r, key, pivot)
                   for r in rows] for key in sorted(channels)}
    paths['main'] = paths.pop(pivot)
    for w in windows:
        w['line'] = ['main' if k == pivot else k for k in w['line']]
    result = dict(ticks=ticks, input=move['input'], windows=windows, events=events,
                  sounds=move.get('sounds', move.get('sound',move.get('soundCues', []))), step=step)
    for field in ('chain', 'cable', 'links'):
        if field in rows[0]:
            for name in ('chain_start', 'chain_guide', 'chain_end', 'chain_length'):
                paths[name] = []
            for r in rows:
                span_data = r[field]
                inner, outer = (span_data['inner'], span_data['outer']) if isinstance(span_data, dict) else (span_data, [])
                if inner and isinstance(inner[0][0], list):
                    inner, outer = inner[0], inner[-1] if len(inner)>1 else []
                inner, outer = ([v[:3] for v in points] for points in (inner,outer))
                x, y = r['tracks']['hips'][:2]
                def point(p):
                    return [p[0]-x, p[2], y-p[1]]
                def length(span):
                    return sum(math.dist(a,b) for a,b in zip(span,span[1:]))
                start = point(inner[0]) if inner else [0,0,0]
                guide = point(inner[-1]) if inner else start
                head = point(outer[-1]) if outer else guide
                for key, value in [('start',start), ('guide',guide), ('end',head),
                                   ('length',[length(inner),length(outer),0])]:
                    paths['chain_'+key].append([r['tick'], *value, 0,0,0,1])
    throw = move.get('ring') or move.get('thrown')
    if isinstance(throw, dict) and throw.get('track') == 'gear' and throw.get('source') == 'ground':
        # Historical floor pickups may be viewed but can no longer start a throw.
        throw = None
        result['referenceOnly'] = True
    # Equipment is a visual copy with a one-way trajectory. Keep the weapon in hand.
    if isinstance(throw, dict) and throw.get('source') == 'contacted slot':
        result['equipment'] = {key: throw[key] for key in ('track', 'detach', 'catch', 'release', 'impact') if key in throw}
        throw = None
    if move.get('projectileTrack') and ticks.get('release') is not None:
        caught = next((s['tick'] for s in result['sounds'] if s.get('cue') == 'seat'), end)
        throw = dict(track=move['projectileTrack'], release=ticks['release'], catch=caught)
    if isinstance(throw,dict) and throw.get('release') is not None:
        back = throw.get('catch',throw.get('regrip'))
        if back is None or not 0 <= throw['release'] < back <= end:
            raise ValueError('throw requires release and catch/regrip in the clip')
        grip = throw.get('grip', throw['track'])
        paths['flying'] = [track(r,grip,grip) for r in rows]
        result['throw'] = dict(track='flying', hand='main', leave=throw['release'], back=back)
    for window in windows:
        for k in window['line']:
            if k not in paths:
                raise ValueError(f'missing track {k}')
        window['line'] = [k.lower().replace('.', '_') for k in window['line']]
    normalized = {k.lower().replace('.', '_'):v for k,v in paths.items()}
    if len(normalized) != len(paths) or len(paths)>16:
        raise ValueError(f'incompatible path names {list(paths)}')
    return data, dict(tracks=normalized), result


def package(folder, out):
    if not (folder/'kit.md').is_file():
        raise ValueError(f'{folder}: missing kit.md')
    drawings = None
    archive = folder/'drawings.tar.xz'
    if archive.is_file():
        # Read the flat drawing set in one pass without extracting paths to disk.
        with tarfile.open(archive, 'r|xz') as bundle:
            drawings = {entry.name: bundle.extractfile(entry).read() for entry in bundle
                        if entry.isfile() and entry.name.endswith('.json')}
    source = json.loads(drawings['moves.json'] if drawings is not None else (folder/'moves.json').read_bytes())
    if isinstance(source,list):
        source = dict(moves=source)
    if isinstance(source['moves'],dict):
        source['moves'] = list(source['moves'].values())
    if source.get('ticksPerSecond',20) != 20 or source.get('samplesPerTick',4) != 4:
        raise ValueError('expected 20 ticks per second and 4 samples per tick')
    if source.get('quaternion',source.get('rotation','wxyz')) != 'wxyz':
        raise ValueError('expected WXYZ rotations')
    config = folder.parent/'weapon.json'
    orbits = set(json.loads(config.read_text()).get('face_origin', [])) if config.exists() else set()
    moves = {}
    for move in source['moves']:
        name = move['name']
        if name.lower() in moves:
            raise ValueError(f'duplicate {name}')
        try:
            moves[name.lower()] = convert(folder, move, name in orbits, drawings)
        except (KeyError, TypeError, ValueError, struct.error) as error:
            raise ValueError(f'{folder}/{name}: {error}') from error
    if not moves:
        raise ValueError('empty moves')
    out.mkdir(parents=True, exist_ok=True)
    for name, (data, path, definition) in moves.items():
        (out/(name+'.clip')).write_bytes(data)
        for suffix, value in [('.path.json',path),('.move.json',definition)]:
            (out/(name+suffix)).write_text(json.dumps(value, allow_nan=False, separators=(',',':'))+'\n')
    return len(moves)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('game',type=Path)
    parser.add_argument('out',type=Path)
    args = parser.parse_args()
    try:
        print(package(args.game,args.out), 'moves')
    except (OSError, ValueError, KeyError, TypeError) as error:
        sys.exit(f'{args.game}: {error}')
