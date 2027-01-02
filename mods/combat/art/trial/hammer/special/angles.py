"""Facing and leg-plane measurements from evaluated world transforms."""
import csv
from math import atan2, degrees
from mathutils import Vector, Quaternion


def bearing(v):
    return degrees(atan2(v.x, -v.y))


def wrap(a):
    return (a+180) % 360-180


def write(rows, folder):
    with (folder/'angles.csv').open('w', newline='') as out:
        writer = csv.writer(out)
        writer.writerow(('tick', 'drum', 'chest', 'pelvis', 'lead_chest', 'lead_hips',
                         'turnout', 'hinge_tilt', 'toe_knee', 'left_toe', 'right_toe',
                         'foot_forward', 'foot_out', 'knee_forward', 'right_turnout', 'right_toe_knee', 'abduction'))
        for i, row in enumerate(rows):
            def at(key):
                return Vector(row[key][:3])

            def rot(key):
                return Quaternion(row[key][3:])

            def facing(key):
                return bearing(rot(key) @ Vector((0, -1, 0)))

            drum = bearing(at('centre')-at('hips'))
            chest, belt = facing('chest'), facing('hips')
            # The local X axis is the hinge axis, perpendicular to the knee plane.
            hinge = rot('leg.l') @ Vector((1, 0, 0))
            knee = degrees(atan2(hinge.y, hinge.x))
            side = degrees(atan2(-hinge.z, hinge.to_2d().length))
            other = rot('leg.r') @ Vector((1, 0, 0))
            right = degrees(atan2(other.y, other.x))
            local = rot('hips').inverted()
            foot = local @ (at('toe.l')-at('leg.l'))
            thigh = local @ (at('knee.l')-at('leg.l'))
            writer.writerow((i/4, drum % 360, chest % 360, belt % 360,
                             wrap(drum-chest), wrap(drum-belt), wrap(knee-belt), side,
                             wrap(facing('toe.l')-knee), facing('toe.l') % 360,
                             facing('toe.r') % 360, -foot.y, foot.x, -thigh.y, wrap(right-belt),
                             wrap(facing('toe.r')-right), degrees(atan2(thigh.x, thigh.yz.length))))
