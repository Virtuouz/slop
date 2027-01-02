"""World-space diagnostics for the last turn, balance and strike."""
import csv
from math import atan2, degrees
from pathlib import Path

from mathutils import Quaternion, Vector


def measure(rows, folder):
    def point(i, key):
        return Vector(rows[i][key][:3])

    with (Path(folder)/'balance.csv').open('w', newline='') as out:
        writer = csv.writer(out)
        writer.writerow(('tick', 'hip_speed', 'drum_speed', 'left_toe_height', 'left_toe_speed',
                         'right_elbow', 'left_elbow', 'reach', 'lean', 'x12', 'forward12',
                         'x6', 'forward6', 'hip_height', 'helmet_forward', 'heel_height'))
        for i in range(46*4, 115*4+1):
            def at(key):
                return point(i, key)

            def speed(key, plane=False):
                delta = point(i+1, key)-point(i-1, key)
                if plane:
                    delta.z = 0
                return 40*delta.length

            hip, chest, drum = map(at, ('hips', 'chest', 'centre'))
            helmet = chest+Quaternion(rows[i]['head'][3:]) @ Vector((0, 0, .26))
            # 80 kg fighter. Segment masses act at their midpoints.
            body = 36*hip.lerp(chest, .45)+12*helmet
            angles = []
            for side in ('.r', '.l'):
                elbow = at('elbow'+side)
                arm, wrist = at('arm'+side), at('wrist'+side)
                angles.append(degrees((arm-elbow).angle(wrist-elbow)))
                body += 2*(arm.lerp(elbow, .5)+elbow.lerp(wrist, .5))
                knee = at('knee'+side)
                body += 7*at('leg'+side).lerp(knee, .5)+5*knee.lerp(at('sole'+side), .5)
            # Put 85 percent of the tool mass in the drum.
            tool = drum.lerp(at('butt'), .075)
            offsets = []
            for mass in (12, 6):
                delta = (body+mass*tool)/(80+mass)-at('toe.r')
                offsets.extend((delta.x, -delta.y))
            axis = (drum-hip).to_2d().normalized()
            trunk = chest-hip
            lean = degrees(atan2(trunk.to_2d().dot(axis), trunk.z))
            writer.writerow((i/4, speed('hips', True), speed('centre'), at('toe.l').z,
                             speed('toe.l'), *angles, (drum-chest).length, lean, *offsets,
                             hip.z, at('toe.r').y-helmet.y, at('heel.l').z))
