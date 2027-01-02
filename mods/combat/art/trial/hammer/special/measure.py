"""Inspect a sampled take inside Blender. No game files are read or written."""
import csv
import json
import sys
from math import atan2, degrees, cos, dist, radians, sin
from pathlib import Path

from mathutils import Quaternion, Vector

sys.path.insert(0, str(Path(__file__).resolve().parent))
from study import ARREST, CONTACT, CORNERS, TARGET, rig, END, EXIT, LAPS, LEVEL, PLANT, drawing_phase, release
import balance
import angles


def box(track, offset, sizes):
    q = Quaternion(track[3:])
    origin = Vector(track[:3])+q @ Vector(offset)
    return origin, list(q.to_matrix().transposed()), sizes


def overlap(first, second):
    """Separating axes for two oriented boxes."""
    p, a, s = first
    q, b, t = second
    for axis in a+b+[x.cross(y) for x in a for y in b]:
        reach = sum(abs(v.dot(axis))*length/2 for v, length in zip(a+b, s+t))
        if abs((q-p).dot(axis)) > reach+1e-7:
            return False
    return True


def steer(rows, frames):
    """Redirect the drift about each midstance, keeping the loaded toe still."""
    reach = []
    for degrees in range(0, 360, 45):
        angle = radians(degrees)
        change = Vector((sin(angle), 1-cos(angle), 0))*.36
        for side, start in [('r', 81), ('l', 90)]:
            for i in range(LEVEL*4, EXIT*4):
                offset = drawing_phase(frames[i])-start
                if not 0 <= offset <= 11:
                    continue
                r = rows[i]
                hip = Vector(r['leg.'+side][:3])+change*((offset-5.5)/18)
                reach.append(dist(hip, r['toe.'+side][:3]))
    print('Hip to loaded toe over eight headings', min(reach), max(reach))


def turns(rows, speed, folder):
    """Unwrap before subtracting the braking pose. Lead uses absolute facings."""
    samples = []
    previous = (-150, -90, -30)
    for row in rows:
        ray = Vector(row['centre'][:3])-Vector(row['chest'][:3])
        axes = [Quaternion(row[key][3:]) @ Vector((0, -1, 0)) for key in ('chest', 'hips')]
        previous = tuple(last+angles.wrap(angles.bearing(v)-last)
                         for last, v in zip(previous, (ray, *axes)))
        samples.append(previous)
    with (folder/'turns.csv').open('w', newline='') as out:
        writer = csv.writer(out)
        writer.writerow(('tick', 'drum_turn', 'chest_turn', 'hip_turn', 'lead', 'speed'))
        for i, sample in enumerate(samples):
            delta = [value-base for value, base in zip(sample, samples[9*4])]
            writer.writerow((i/4, *delta, angles.wrap(sample[0]-sample[1]), speed[i]))


def inspect(folder):
    rows = [r['tracks'] for r in json.loads((folder/'world.json').read_text())]
    if len(rows) != END*4+1:
        raise ValueError(f'Expected the entire {END}-tick study at 80 Hz')
    hits = []
    target = box((0, -TARGET, 0, 1, 0, 0, 0), (0, 0, .9), [.6, .6, 1.8])
    first = None
    floor = float('inf')
    speed = []
    bearing = 0
    with (folder/'motion.csv').open('w', newline='') as output:
        writer = csv.writer(output)
        writer.writerow(('tick', 'seconds', 'centre_height', 'hip_height', 'world_speed',
                         'hip_ground', 'chest_ground', 'plan_bearing', 'pelvis_yaw',
                         'drum_x', 'drum_forward', 'hip_forward', 'chest_forward', 'acceleration'))
        for i, r in enumerate(rows):
            hammer = r['hammer']
            # Enclose the helmet and visor, then test the individual painted boxes.
            helmet = box(r['head'], (0, 0, .26), [.54, .56, .52])
            for a, b, w, d, _, y in rig.HAMMER.parts:
                part = box(hammer, (0, y*rig.BASE, (a+b)*rig.BASE/2),
                           [x*rig.BASE for x in (d, w, b-a)])
                if first is None and overlap(target, part):
                    first = i
                if overlap(helmet, part):
                    hits.append(i/4)
                    break
            q = Quaternion(hammer[3:])
            floor = min(floor, hammer[2]+min((q @ v).z for v in CORNERS))
            before, after = max(0, i-1), min(i+1, len(rows)-1)
            acceleration = ''
            if 0 < i < len(rows)-1:
                acceleration = 80**2*dist(
                    [rows[after]['centre'][j]+rows[before]['centre'][j] for j in range(3)],
                    [2*x for x in r['centre'][:3]])
            chord = dist(rows[before]['centre'][:3], rows[after]['centre'][:3])
            speed.append(chord*80/(after-before))
            ground = [dist(rows[before][k][:2], rows[after][k][:2])*80/(after-before)
                      for k in ('hips', 'chest')]
            # Zero points down the lane. Unwrap in the direction of the turn.
            ray = Vector(r['centre'][:3])-Vector(r['hips'][:3])
            facing = Quaternion(r['hips'][3:]) @ Vector((0, -1, 0))
            angle = degrees(atan2(ray.x, -ray.y))
            bearing += (angle-bearing+180) % 360-180
            belt = degrees(atan2(facing.x, -facing.y))
            belt += 360*round((bearing-belt)/360)
            writer.writerow((i/4, i/80, r['centre'][2], r['hips'][2], speed[-1],
                             *ground, bearing, belt, r["centre"][0],
                             -r['centre'][1], -r['hips'][1], -r['chest'][1], acceleration))
    steer(rows, [float(t) for t in (folder.parent/"timing.txt").read_text().splitlines()])
    balance.measure(rows, folder)
    angles.write(rows, folder)
    turns(rows, speed, folder)
    def mean_speed(start, end):
        # Trapezoidal mean including both ends of the interval.
        i, j = start*4, end*4
        return (sum(speed[i+1:j])+.5*(speed[i]+speed[j]))/(j-i)

    start = LEVEL
    for duration in LAPS:
        end = start+duration
        mean = mean_speed(start, end)
        print('Lap, mean, release ticks and predicted swing speed', start, end, mean, release(mean))
        start = end
    print('Mean from plant through two ticks past contact', mean_speed(PLANT, CONTACT+2))
    print('Largest fractional loss in a tick before contact',
          max(1-speed[i+4]/speed[i] for i in range((EXIT-4)*4, (CONTACT-1)*4+1)))
    print('Plant to hit speed dips', [i/4 for i in range(PLANT*4+1, CONTACT*4+1)
                                       if speed[i] <= speed[i-1]])
    if first != CONTACT*4:
        raise ValueError(f'Target launch out of sync with contact at frame {first}')
    print('First contact tick and speed', first/4, speed[first])
    print("Largest fractional loss in a tick from follow-through to just before arrest",
          max(1-speed[i+4]/speed[i] for i in range((CONTACT+1)*4, (ARREST-1)*4)))
    for side in 'rl':
        drift = max(dist(a['toe.'+side][:3], b['toe.'+side][:3])
                    for a, b in zip(rows, rows[1:])
                    if max(a['load.'+side][2], b['load.'+side][2]) < 1e-6)
        print('Largest loaded toe step', side, drift)
    print('Helmet overlap ticks', hits)
    print('Lowest hammer corner', floor)
    print('Peak centre speed and tick', max(speed), speed.index(max(speed))/4)


if __name__ == '__main__':
    inspect(Path(sys.argv[-1]))
