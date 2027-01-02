"""Editable Blender 4.3 hammer study. Run from the checkout, see hammer_rig.md."""
import argparse
from hashlib import sha256
import json
from math import atan2, cos, dist, radians, sin
import os
from pathlib import Path
import subprocess
import sys

import bpy
from mathutils import Euler, Matrix, Quaternion, Vector

ART = Path(__file__).resolve().parent
sys.path.insert(0, str(ART))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")
from kit import PIXEL as P
from kit.hammer import ARM, ELBOW, HAMMER, reach
from kit.interchange import hierarchy, mesh
from kit.roll import bent
from kit.spine import down

SCHEMA = "hammer-2"
LEADS = ("Hammer", "Hand.r", "Hand.l", "Pin")
SIDES = {"r": -1, "l": 1}
RIG = hierarchy({(name, "rotation") for name in ("waist", "wrist_r", "wrist_l")})
SECTIONS = HAMMER.calibration["sections"]
BASE = HAMMER.calibration["base"]
CENTER = Vector(SECTIONS["face"][0]).z
RADIUS = (HAMMER.head[1]-HAMMER.head[0])/2
PATCH = {"butt": Vector(SECTIONS["haft"][0]), "shaft": Vector(SECTIONS["haft"][1]),
         "centre": Vector((0, 0, CENTER))}
for label, point in zip(("A", "B"), SECTIONS["face"][::3]):
    PATCH[label] = Vector(point)
    for edge, offset in (("tip", RADIUS), ("near", -RADIUS)):
        PATCH[label+"."+edge] = Vector(point)+Vector((0, 0, offset))
# Keep the original handle rest positions for old location curves.
REST = {"sole": 0, "heel": 2.1, "toe": -2.3}
EDGES = {"sole": 0, "heel": 2, "toe": -2}
# Model coordinates are left, down, back. Blender is left, back, up.
I = Quaternion()
ZERO = Vector()


def pixels(x, y, z):
    return Vector((x, z, -y))*P


def model(v):
    return (v.x/P, -v.z/P, v.y/P)


def turn(q):
    x, y, z, w = q
    return Quaternion((w, x, z, -y))


def file_turn(q):
    return q.x, -q.z, q.y, q.w


def controls():
    return bpy.data.objects["Controls"].pose.bones


def at(b):
    return b.bone.head_local+b.location


def rotation(b):
    return b.rotation_euler.to_quaternion()


def transform(b, point, q=None):
    b.location = point-b.bone.head_local
    if q is not None:
        b.rotation_euler = q.to_euler("XYZ", b.rotation_euler)


def pose():
    """Return world transforms, including actual endpoints even when IK misses."""
    c = controls()
    root = at(c["Travel"])
    hips = root+at(c["Pelvis"])
    belt, waist, chest = (rotation(c[n]) for n in ("Pelvis", "Waist", "Chest"))
    neck = hips-pixels(*down(*map(file_turn, (chest, waist, belt))))
    result = {"root": (root, I), "hips": (hips, belt), "chest": (neck, chest),
              "waist": (hips+belt @ pixels(0, -4, 0), waist),
              "head": (neck, rotation(c["Look"]))}

    prop = c["Hammer"]
    lead = LEADS[prop["lead"]]
    q = rotation(c[lead])
    origin = at(c[lead])
    if lead == "Pin":
        origin -= q @ Vector(prop["patch"])
    elif lead != "Hammer":
        origin -= q @ Vector((0, 0, c[lead]["slide"]))
    # The playable main hand must stay on the shaft. FK drives its translation.
    if c["Arm.r"]["fk"]:
        if lead != "Hammer":
            raise ValueError("Use Hammer rotation with main arm FK")
        start = neck+chest @ pixels(-5, 2, 0)
        fist = limb(c, "Arm.r", start, ZERO, -1)[2]
        origin = fist-q @ Vector((0, 0, c["Hand.r"]["slide"]))
    result["hammer"] = origin, q
    for name, point in PATCH.items():
        result[name] = origin+q @ point, q
    result["patch"] = origin+q @ Vector(prop["patch"]), q

    for side, sign in SIDES.items():
        s = "."+side
        hand = c["Hand"+s]
        socket = origin+q @ Vector((0, 0, hand["slide"]))
        result["socket"+s] = socket, q
        start = neck+chest @ pixels(sign*5, 2, 0)
        target = at(hand) if side == "l" and hand["free"] else socket
        upper, lower, fist = limb(c, "Arm"+s, start, target, sign)
        result["goal"+s] = (fist if c["Arm"+s]["fk"] else target), I
        wrist = lower @ rotation(c["Wrist"+s])
        result["arm"+s] = start, upper
        result["elbow"+s] = fist-lower @ pixels(0, ARM-ELBOW, 0), lower
        result["wrist"+s] = fist, wrist
        sections(result, "sleeve"+s, start, upper, lower, ELBOW, sign)
        cuff = fist-lower @ pixels(0, 3, 0)
        palm = fist-wrist @ pixels(0, 1, 0)
        for i in range(1, 6):
            result[f"sleeve{s}.{5+i}"] = cuff.lerp(palm, i/5), lower.slerp(wrist, i/5)

        start = hips+belt @ pixels(RIG["leg_"+side][1][0], 0, 0)
        edge = tuple(EDGES)[c["Leg"+s]["pivot"]]
        boot = c[edge+s]
        upper, foot, sole = limb(c, "Leg"+s, start, at(boot), 0, EDGES[edge])
        ankle = sole-foot @ pixels(0, 3, 0)
        result["leg"+s] = start, upper
        result["knee"+s] = ankle-foot @ pixels(0, 3, 0), foot
        result["ankle"+s] = ankle, foot
        sections(result, "trouser"+s, start, upper, foot, 6, 0)
        for name, offset in EDGES.items():
            result[name+s] = ankle+foot @ pixels(0, 3, offset), foot
        result["load"+s] = at(boot), I
    return result


def sections(result, name, start, top, lower, joint, aside):
    """Cross sections at Bend.cut, spanning the four pixels around the joint."""
    angle = top.rotation_difference(lower).to_euler().x
    for i in range(6):
        y, z = bent(joint-2+4*i/5, joint, angle)
        result[f"{name}.{i}"] = start+top @ pixels(aside, y, z), top.slerp(lower, i/5)


def limb(c, name, start, target, sign, edge=0):
    """Fit the game's four-pixel bend. Never lengthen a bone to hide a miss."""
    bone = c[name]
    pole = at(c["Pole"+name])-start
    line = target-start
    if bone["fk"]:
        top = rotation(bone)
        angle = bone["fold"]
    elif sign:
        a, b, _ = reach((0, 0, 0), model(line), sign, model(pole))
        top = turn(a)
        angle = 2*atan2(b[0], b[3])
    else:
        # Invert the selected edge, including its rotation about the shin.
        # The toe has two solutions near extension. Use the bent branch.
        lo, hi = (.4084 if edge < 0 else .02), 2.6
        for _ in range(26):
            angle = (lo+hi)/2
            y, z = bent(12, 6, angle)
            y, z = y-edge*sin(angle), z+edge*cos(angle)
            if (y*y+z*z)*P*P > line.length_squared:
                lo = angle
            else:
                hi = angle
        # Aim the chord, then turn its forward plane toward the knee pole.
        axis = line.normalized() if line.length else Vector((0, 0, -1))
        right = pole.cross(axis)
        if right.length < 1e-6:
            right = axis.orthogonal()
        right.normalize()
        frame = Matrix((right, right.cross(axis), -axis)).transposed()
        top = frame.to_quaternion() @ Quaternion((1, 0, 0), -atan2(z, y))
    y, z = bent(ARM if sign else 12, ELBOW if sign else 6, angle)
    return top, top @ Quaternion((1, 0, 0), angle), start+top @ pixels(sign, y, z)


def key(b, *fields):
    for field in fields:
        b.keyframe_insert(data_path=field if hasattr(b, field) else f'["{field}"]',
                          group=b.name)
        if field in ("free", "pivot", "lead", "patch", "fk"):
            path = b.path_from_id(f'["{field}"]')
            for curve in b.id_data.animation_data.action.fcurves:
                if curve.data_path == path:
                    for point in curve.keyframe_points:
                        point.interpolation = "CONSTANT"


def transfer(leader="Hammer", patch=None):
    """Match the current weapon before switching. Keep the selected point fixed."""
    c = controls()
    prop = c["Hammer"]
    p, q = pose()["hammer"]
    if c["Arm.r"]["fk"] and leader != "Hammer":
        raise ValueError("Switch the main arm to IK before handing off the weapon")
    b = c[leader]
    if leader == "Pin":
        prop["patch"] = list(PATCH[patch])
        key(prop, "patch")
        p += q @ PATCH[patch]
    elif leader != "Hammer":
        if b["free"] or c["Arm."+leader[-1]]["fk"]:
            raise ValueError("Regrip before driving the weapon")
        p += q @ Vector((0, 0, b["slide"]))
    key(c[LEADS[prop["lead"]]], "location", "rotation_euler")
    transform(b, p, q)
    key(b, "location", "rotation_euler")
    prop["lead"] = LEADS.index(leader)
    key(prop, "lead")


def pin(patch):
    transfer("Pin", patch)


def grip(side, free):
    """Release at the socket or key the returning hand to it on this frame."""
    c = controls()
    if side == "r":
        if free:
            raise ValueError("Only the off hand can leave the shaft")
        return
    hand = c["Hand."+side]
    if free and c["Hammer"]["lead"] == LEADS.index("Hand.l"):
        transfer()
    transform(hand, *pose()["socket."+side])
    hand["free"] = int(free)
    key(hand, "location", "rotation_euler", "free")


def pivot(side, edge):
    s = "."+side
    b = controls()[edge+s]
    transform(b, pose()[edge+s][0])
    key(b, "location")
    leg = controls()["Leg"+s]
    leg["pivot"] = tuple(EDGES).index(edge)
    key(leg, "pivot")


def switch(name, fk):
    """Match an arm or leg in both directions. FK releases its support."""
    c, solved = controls(), pose()
    b = c[name]
    s = name[-2:]
    arm = name.startswith("Arm")
    start, top = solved[name.lower()]
    lower = solved[("elbow" if arm else "knee")+s][1]
    if fk:
        if name == "Arm.r":
            transfer()
        elif arm:
            grip(s[-1], True)
        b.rotation_euler = top.to_euler("XYZ", b.rotation_euler)
        b["fold"] = top.rotation_difference(lower).to_euler().x
        key(b, "rotation_euler", "fold")
    else:
        pole = c["Pole"+name]
        transform(pole, start+top @ Vector((0, 1 if arm else -1, 0)))
        key(pole, "location")
        if name == "Arm.r":
            transfer()
        elif arm:
            transform(c["Hand"+s], solved["wrist"+s][0])
            key(c["Hand"+s], "location")
        else:
            pivot(s[-1], "sole")
    b["fk"] = int(fk)
    key(b, "fk")


def armature(scene):
    data = bpy.data.armatures.new("Handles")
    obj = bpy.data.objects.new("Controls", data)
    scene.collection.objects.link(obj)
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    obj.show_in_front = True
    data.display_type = "STICK"
    bpy.ops.object.mode_set(mode="EDIT")

    def handle(name, pos, length=.13):
        b = data.edit_bones.new(name)
        b.head = pos
        b.tail = Vector(pos)+Vector((0, length, 0))
        b.use_deform = False

    for name, z in (("Travel", 0), ("Pelvis", 0), ("Waist", .87),
                    ("Chest", 1.13), ("Look", 1.5), ("Hammer", 0), ("Pin", 0)):
        handle(name, (0, 0, z), .25)
    for side, sign in SIDES.items():
        for name, x, z in (("Arm", .32, 1.2), ("Shoulder", .32, 1.32), ("Wrist", .4, .8),
                           ("Leg", .12, .65), ("Ankle", .15, .18), ("Hand", 0, 0),
                           ("PoleLeg", 0, 0), ("PoleArm", 0, 0)):
            handle(name+"."+side, (sign*x, 0, z))
        for edge in EDGES:
            handle(edge+"."+side, (sign*.2, REST[edge]*P, 0))
    bpy.ops.object.mode_set(mode="OBJECT")
    c = controls()
    for b in c:
        b.rotation_mode = "XYZ"
        b.lock_scale = (True,)*3
        kind = b.name.split(".")[0]
        b.lock_location = (kind in ("Arm", "Leg", "Ankle", "Waist", "Chest", "Wrist", "Look", "Shoulder"),)*3
        b.lock_rotation = (kind in ("Travel", "Shoulder", "PoleArm", "PoleLeg", "Ankle", *EDGES),)*3
        b.bone.hide = kind in ("Shoulder", "Ankle")
        b.bone.color.palette = "THEME04" if b.name.endswith(".l") else "THEME03"
    c["Hammer"]["lead"] = 0
    c["Hammer"]["patch"] = list(PATCH["B.tip"])
    for side, sign in SIDES.items():
        s = "."+side
        c["Hand"+s]["slide"] = -sign*.14
        c["Hand"+s].id_properties_ui("slide").update(min=PATCH["butt"].z, max=PATCH["shaft"].z)
        c["Hand"+s]["free"] = 0
        if side == "r":
            c["Hand.r"].id_properties_ui("free").update(min=0, max=0)
        c["Leg"+s]["pivot"] = 0
        for kind in ("Leg", "Arm"):
            b = c[kind+s]
            b["fk"] = 0
            b["fold"] = .5 if kind == "Leg" else -.5
            low, high = (.02, 2.6) if kind == "Leg" else (radians(-146), radians(-1.5))
            b.id_properties_ui("fold").update(min=low, max=high)
    return obj


def initial_keys(c):
    for b in c:
        if not all(b.lock_location):
            key(b, "location")
        if not all(b.lock_rotation):
            key(b, "rotation_euler")
        key(b, *b.keys())


def demo(scene, use_sweep):
    c = controls()
    for side, sign in SIDES.items():
        s = "."+side
        transform(c["toe"+s], Vector((sign*.21, -sign*.085-.215, 0)))
        c["Leg"+s]["pivot"] = 2
        transform(c["PoleArm"+s], Vector((sign*.94, .32, .46)))
        transform(c["PoleLeg"+s], Vector((sign*.48, -1, .35)))
    if use_sweep:
        low_sweep(scene, c)
        return
    # Frame, hip xyz, pelvis yaw, waist pitch, chest pitch/yaw, grip xyz, shaft pitch/yaw.
    for f, hip, yaw, bend, lean, twist, grip_at, pitch, sweep in (
        (1, (-.05, .04, .55), -18, 9, 17, -8, (-.24, -.38, 1.01), 88, -44),
        (19, (-.09, .07, .49), -29, 19, 31, -22, (-.34, -.40, .98), 89, -51),
        (37, (-.05, .03, .52), -12, 8, 14, -8, (-.29, -.44, 1.22), 57, -41),
        (54, (0, 0, .62), 4, -9, -16, -10, (-.136, -.288, 1.47), 8, -12),
        (64, (.03, -.04, .60), 11, -6, -13, 4, (-.053, -.344, 1.48), -9, 0),
        (74, (.05, -.06, .53), 16, 11, 18, 13, (.02, -.56, 1.25), 38, 5),
        (82, (.05, -.08, .49), 21, 24, 40, 19, (.075, -.69, -PATCH["B"].y), 90, 12),
        (90, (.04, -.09, .47), 16, 30, 48, 23, (.075, -.69, -PATCH["B"].y), 90, 12),
        (112, (.02, -.06, .51), 12, 22, 36, 21, (.075, -.69, -PATCH["B"].y), 90, 12),
    ):
        scene.frame_set(f)
        for name, x, z in (("Pelvis", 0, yaw), ("Waist", bend, yaw),
                           ("Chest", lean, twist), ("Look", lean*.32, twist*.2)):
            c[name].rotation_euler = (radians(x), 0, radians(z))
            key(c[name], "rotation_euler")
        c["Pelvis"].location = Vector(hip)+rotation(c["Chest"]) @ Vector((-.0125, -.095, 0))
        key(c["Pelvis"], "location")
        q = Euler((radians(pitch), 0, radians(sweep))).to_quaternion()
        c["Hammer"].location = Vector(grip_at)+q @ Vector((0, 0, .455))
        c["Hammer"].rotation_euler = (radians(pitch), 0, radians(sweep))
        c["Hand.r"]["slide"] = -.33 if f < 54 else -.36
        c["Hand.l"]["slide"] = -.58
        if f == 1:
            initial_keys(c)
        key(c["Hammer"], "location", "rotation_euler")
        key(c["Hand.r"], "slide")
        if f in (37, 64, 82):
            c["PoleLeg.r"].location.x = {37: -.48, 64: -.80, 82: -.31}[f]
            key(c["PoleLeg.r"], "location")
        if f == 82:
            pin("B.tip")
    finish_demo(scene, "Lift • Strike • Plant",
                ((19, "Load"), (64, "Catch"), (82, "Plant B.tip"), (90, "Sink")))


def low_sweep(scene, c):
    # Lead with the hips. The left hand lets go on the draw and catches closer to the head.
    for f, shift, height, hips, bend, chest, yaw, pitch in (
        (1, 0, .57, -12, 12, -17, -32, 74),
        (14, -.045, .53, -27, 19, -35, -49, 83),
        (25, -.075, .49, -42, 25, -55, -71, 91),
        (36, -.075, .46, -32, 32, -63, -84, 98),
        (47, -.025, .45, -4, 37, -36, -57, 101),
        (58, .045, .48, 27, 32, 8, -5, 102),
        (68, .08, .52, 43, 22, 54, 43, 98),
        (80, .095, .49, 40, 29, 71, 73, 89),
        (95, .05, .53, 20, 19, 45, 55, 79),
        (112, 0, .57, 5, 12, 12, 18, 73),
    ):
        scene.frame_set(f)
        c["Pelvis"].location = (shift, -.035, height)
        for name, x, z in (("Pelvis", 0, hips), ("Waist", bend*.58, (hips+chest)/2),
                           ("Chest", bend, chest), ("Look", 6, chest*.3)):
            c[name].rotation_euler = (radians(x), 0, radians(z))
            key(c[name], "rotation_euler")
        key(c["Pelvis"], "location")
        for side, sign in SIDES.items():
            guide = c["PoleLeg."+side]
            guide.location = Euler((0, 0, radians(hips))).to_quaternion() @ Vector((sign*.48, -1, .35))
            key(guide, "location")
        facing = Euler((0, 0, radians(chest))).to_quaternion()
        centre = pose()["chest"][0]+facing @ Vector((.05, -.24, -.242))
        q = Euler((radians(pitch), 0, radians(yaw))).to_quaternion() @ Quaternion((0, 0, 1), radians(90))
        transform(c["Hammer"], centre+q @ Vector((0, 0, .48)), q)
        key(c["Hammer"], "location", "rotation_euler")
        c["Hand.r"]["slide"] = -.57
        c["Hand.l"]["slide"] = -.44 if f < 25 else -.385
        if f == 1:
            initial_keys(c)
        key(c["Hand.l"], "slide")
        if f == 14:
            grip("l", True)
        elif f == 25:
            transform(c["Hand.l"], centre+Vector((.035, .085, .12)))
            key(c["Hand.l"], "location")
        elif f == 36:
            grip("l", False)
    finish_demo(scene, "Low sweep • Regrip",
                ((14, "Release"), (36, "Regrip"), (58, "Cross"), (80, "Brake")))


def finish_demo(scene, name, markers):
    action = bpy.data.objects["Controls"].animation_data.action
    action.name = name
    for curve in action.fcurves:
        for point in curve.keyframe_points:
            point.handle_left_type = point.handle_right_type = "AUTO_CLAMPED"
        curve.update()
    for frame, label in markers:
        scene.timeline_markers.new(label, frame=frame)


IRON = (.105, .155, .215)
STEEL = (.28, .40, .50)
TRIM = (.91, .47, .115)
DARK = (.045, .055, .079)
CLOTH = (.46, .075, .046)
MINT = (.10, .83, .69)


def node(name, collection=None, data=None):
    obj = bpy.data.objects.new(name, data)
    (collection or bpy.context.scene.collection).objects.link(obj)
    obj.rotation_mode = "QUATERNION"
    return obj


def box(parent, pos, size, color, collection=None):
    mesh = bpy.data.meshes.new("Block")
    x, y, z = size
    corners = [(i*x/2, j*y/2, k*z/2) for i in (-1, 1) for j in (-1, 1) for k in (-1, 1)]
    mesh.from_pydata(corners, [], [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1),
                                   (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)])
    obj = node("Plate", collection, mesh)
    obj.parent = parent
    obj.location = pos
    obj.color = (*color, 1)
    obj.hide_select = True
    return obj


def sleeve(name, count, color):
    """Each ring follows one sampled cross section in both live and cached poses."""
    data = bpy.data.meshes.new(name)
    ring = [(x*P, y*P, 0) for x, y in ((-2, -2), (2, -2), (2, 2), (-2, 2))]
    faces = [(i+j, i+4+j, i+4+(j+1)%4, i+(j+1)%4)
             for i in range(0, 4*(count-1), 4) for j in range(4)]
    data.from_pydata(ring*count, [], faces)
    obj = node(name, data=data)
    obj.color = (*color, 1)
    obj.hide_select = True
    for i in range(count):
        hook = obj.modifiers.new("Section", "HOOK")
        hook.object = bpy.data.objects[f"{name}.{i}"]
        hook.matrix_inverse = Matrix.Identity(4)
        hook.vertex_indices_set(list(range(4*i, 4*i+4)))


def geometry(scene):
    for name in ("Contacts", "Paths", "Trails"):
        collection = bpy.data.collections.new(name)
        scene.collection.children.link(collection)
        collection.hide_render = collection.hide_viewport = True
    for name in pose():
        obj = node(name)
        obj.empty_display_size = .025
        obj.hide_select = True
        if name in PATCH or name.startswith(("socket", "goal", "load", "toe", "heel", "patch")):
            box(obj, (0, 0, 0), (.055,)*3, TRIM if name.startswith(("goal", "load", "patch"))
                else MINT, bpy.data.collections["Contacts"])

    def plate(joint, z, size, color, x=0, y=0):
        box(bpy.data.objects[joint], Vector((x, y, z))*P, Vector(size)*P, color)

    # Read the rigid player's bounds from the same mesh builder as exchange.py.
    # End rigid plates where the first bend section starts.
    for joint in RIG:
        if joint == "blade_r" or joint.startswith(("knee", "elbow")):
            continue
        doc = dict(bufferViews=[], accessors=[], meshes=[])
        mesh(doc, bytearray(), joint, RIG)
        bounds, = doc["accessors"]
        low, high = Vector(bounds["min"]), Vector(bounds["max"])
        if joint.startswith("arm"):
            low.y = -2*P
        if joint.startswith("leg"):
            low.y = -4*P
        if joint == "chest":
            low.y, high.y = low.y-high.y, 0
        centre = (low+high)/2
        size = high-low
        part = joint.split("_")[0]
        extra, paint = {
            "hips": ((.7, 1, .6), IRON), "waist": ((.5, .9, 1), DARK),
            "chest": ((1, 1.5, 1.4), STEEL), "head": ((0, 0, 0), IRON),
            "leg": ((0, 0, 0), IRON),
            "arm": ((0, 0, 0), DARK),
            "wrist": ((0, 0, .5), DARK),
        }[part]
        box(bpy.data.objects[joint.replace("_", ".")], (centre.x, -centre.z, centre.y),
            Vector((size.x, size.z, size.y))+Vector(extra)*P, paint)

    plate("hips", 1, (9, 5.2, 1.2), TRIM)
    plate("chest", -.5, (9.3, 5.8, 1.5), CLOTH)
    plate("head", 5.8, (8.6, 8.6, 4.4), STEEL)
    plate("head", 3, (7, .5, 1.4), DARK, y=-4)
    plate("head", 5.8, (.9, 8.9, 5), TRIM)
    for side, sign in SIDES.items():
        s = "."+side
        plate("arm"+s, 0, (5.2, 5.2, 4.2), CLOTH if sign < 0 else IRON, sign)
        plate("arm"+s, -1.6, (5.3, 5.3, .65), TRIM, sign)
        sleeve("sleeve"+s, 11, STEEL)
        sleeve("trouser"+s, 6, IRON)
        plate("ankle"+s, .5, (4, 4, 1), STEEL)
        plate("ankle"+s, -1.5, (4, 4, 3), DARK)
    for a, b, w, d, paint, offset in HAMMER.parts:
        box(bpy.data.objects["hammer"], (0, offset*BASE, (a+b)*BASE/2),
            (d*BASE, w*BASE, (b-a)*BASE), (DARK, TRIM, STEEL)[paint])

    box(None, (0, 0, -.06), (30, 30, .12), (.16, .20, .24))
    for i in range(-8, 9):
        box(None, (i, 0, .001), (.012, 16, .002), IRON)
        box(None, (0, i, .001), (16, .012, .002), IRON)
    for i in range(8):
        box(None, (1.45, 2-i, .004), (.1, 1, .008), TRIM if i%2 else DARK)
    target = node("Target")
    target.location = (-1.5, -3.25, 0)
    box(target, (0, 0, .9), (.60, .60, 1.8), (.32, .16, .115))
    box(target, (0, 0, 1.32), (.61, .61, .14), TRIM)
    for name, eye in (("Rear", (-2.65, 3.60, 2.24)), ("Side", (-5, -.8, 1.45)),
                      ("Front", (0, -5, 1.7)), ("Ground", (-3, -2, .15)),
                      ("Free", (4, 4, 4))):
        camera = node(name, data=bpy.data.cameras.new(name))
        camera.location = eye
        camera.rotation_quaternion = (Vector((0, -.55, 1.88))-camera.location).to_track_quat("-Z", "Y")
        camera.data.lens = 19
        if name == "Rear":
            scene.camera = camera
            camera.parent = bpy.data.objects["root"]


def display(solved):
    for name, (point, q) in solved.items():
        obj = bpy.data.objects[name]
        obj.location, obj.rotation_quaternion = point, q


def refresh(scene, graph):
    display(pose())


def live(scene, graph):
    if graph.id_type_updated("ARMATURE") or any(
            u.id.name == "Controls" for u in graph.updates):
        display(pose())


def attach():
    """Drop generated playback curves in memory. The animator owns Controls."""
    for name in pose():
        bpy.data.objects[name].animation_data_clear()
    display(pose())
    for handlers, fn in ((bpy.app.handlers.frame_change_post, refresh),
                         (bpy.app.handlers.depsgraph_update_post, live)):
        handlers[:] = [h for h in handlers if (h.__module__, h.__name__) != (__name__, fn.__name__)]
        handlers.append(fn)


def path(name, points, group, width, color):
    curve = bpy.data.curves.new(name, "CURVE")
    curve.dimensions = "3D"
    curve.bevel_depth = width
    spline = curve.splines.new("POLY")
    spline.points.add(len(points)-1)
    for p, point in zip(spline.points, points):
        p.co = (*point, 1)
    node(name, bpy.data.collections[group], curve).color = (*color, 1)


def identity():
    def git(*args):
        return subprocess.check_output(["git", *args], cwd=ART, text=True).strip()

    return dict(item=HAMMER.item+" study proxy", rig=SCHEMA, model="great_hammer C (kit boxes)",
                calibration=HAMMER.calibration, calibration_sha256=sha256(json.dumps(HAMMER.calibration, sort_keys=True).encode()).hexdigest(),
                hand="right", carry="A configured", grip=0,
                inputs=[], packs=[], nodes=[], revision=git("rev-parse", "HEAD"),
                local_changes=git("status", "--short"), blender=bpy.app.version_string,
                exporter="world samples 2", script_sha256=sha256(Path(__file__).read_bytes()).hexdigest())


def bake(folder, first, last, cache=False, scene_file=None):
    """Inclusive. World xyz and wxyz in blocks, one row per Blender frame."""
    if last < first:
        raise ValueError("Bake needs an increasing range")
    scene = bpy.context.scene
    action = bpy.data.objects["Controls"].animation_data.action
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=False)
    rows, misses = [], {}
    current = scene.frame_current
    for f in range(first, last+1):
        scene.frame_set(f)
        solved = pose()
        if cache:
            display(solved)
            for name in solved:
                obj = bpy.data.objects[name]
                for field in ("location", "rotation_quaternion"):
                    obj.keyframe_insert(data_path=field, frame=f)
        tracks = {n: [*p, *q] for n, (p, q) in solved.items()}
        modes = {}
        for b in controls():
            for k, v in b.items():
                modes[b.name+"."+k] = list(v) if k == "patch" else v
        rows.append(dict(frame=f, tracks=tracks, modes=modes))
        for side in SIDES:
            s = "."+side
            edge = tuple(EDGES)[modes["Leg"+s+".pivot"]]
            for kind, end, target in (("Arm", "wrist", "goal"), ("Leg", edge, "load")):
                if not modes[kind+s+".fk"]:
                    error = (solved[end+s][0]-solved[target+s][0]).length
                    misses[kind+s] = max(misses.get(kind+s, (0, f)), (error, f))
    scene.frame_set(current)
    (folder/"world.json").write_text(json.dumps(rows, allow_nan=False))
    manifest = identity() | dict(scene=Path(scene_file or bpy.data.filepath).name, action=action.name,
                                 frames=[first, last], fps=scene.render.fps/scene.render.fps_base,
                                 peak_miss_block_frame=misses, cache=cache)
    (folder/"manifest.json").write_text(json.dumps(manifest, indent=2)+"\n")
    print("Peak IK misses", misses)
    if cache and first < last:
        for name in ("hips", "centre", "sole.r", "sole.l"):
            path(name+" path", [r["tracks"][name][:3] for r in rows], "Paths", .009, MINT)
        for name in ("A.tip", "B.tip"):
            path(name+" trail", [r["tracks"][name][:3] for r in rows], "Trails", .014, TRIM)


def compare(folder, source, samples):
    """Measure a rebind against the previous world bake, without modifying either Action."""
    before = json.loads((samples/"manifest.json").read_text())
    after = json.loads((folder/"bake/manifest.json").read_text())
    for key in ("action", "frames", "fps", "calibration_sha256"):
        if before[key] != after[key]:
            raise ValueError(f"Different {key} in reference bake")
    old = json.loads((samples/"world.json").read_text())
    new = json.loads((folder/"bake/world.json").read_text())
    peaks = {}
    for a, b in zip(old, new, strict=True):
        if a["frame"] != b["frame"]:
            raise ValueError("Unmatched sample clocks")
        for name, track in a["tracks"].items():
            error = dist(track[:3], b["tracks"][name][:3])
            if name not in peaks or error > peaks[name]["blocks"]:
                peaks[name] = dict(blocks=error, frame=a["frame"])
    report = dict(source=source.name, sha256=sha256(source.read_bytes()).hexdigest(),
                  previous=before, current=after, peaks=peaks)
    (folder/"rebind.json").write_text(json.dumps(report, indent=2)+"\n")


def build(folder, source=None, sweep=False):
    folder = Path(folder).resolve()
    scene_file = folder/"hammer.blend"
    if folder.exists():
        raise FileExistsError(f"Choose a new take directory: {folder}")
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = 80
    scene.frame_end = 112
    scene.render.engine = "BLENDER_WORKBENCH"
    for area in bpy.context.screen.areas:
        if area.type == "VIEW_3D":
            area.spaces.active.shading.color_type = "OBJECT"
            area.spaces.active.region_3d.view_perspective = "CAMERA"
    scene.display.shading.color_type = "OBJECT"
    scene.display.shading.show_cavity = True
    scene.display.render_aa = "FXAA"
    scene.world = bpy.data.worlds.new("Studio")
    scene.world.color = (.085, .11, .15)
    scene.render.resolution_x, scene.render.resolution_y = 1280, 720
    scene.render.resolution_percentage = 100
    scene["slop_rig"] = SCHEMA
    obj = armature(scene)
    if source:
        with bpy.data.libraries.load(str(Path(source).resolve())) as (src, dest):
            dest.scenes = list(src.scenes)
            dest.actions = list(src.actions)
        old, = dest.scenes
        original, = (o for o in old.objects if o.type == "ARMATURE")
        obj.animation_data_create().action = original.animation_data.action
        for action in dest.actions:
            if any(f.data_path.startswith("pose.bones") for f in action.fcurves):
                action.use_fake_user = True
        scene.frame_start, scene.frame_end = old.frame_start, old.frame_end
        scene.render.fps, scene.render.fps_base = old.render.fps, old.render.fps_base
        for marker in old.timeline_markers:
            scene.timeline_markers.new(marker.name, frame=marker.frame)
        if "slop_frames" in old:
            scene["slop_frames"] = old["slop_frames"]
        bpy.data.scenes.remove(old)
        bpy.ops.outliner.orphans_purge(do_recursive=True)
    else:
        demo(scene, sweep)
    scene.frame_set(scene.frame_start)
    geometry(scene)
    folder.mkdir(parents=True)
    bake(folder/"bake", scene.frame_start, scene.frame_end, cache=True, scene_file=scene_file)
    bpy.ops.wm.save_as_mainfile(filepath=str(scene_file))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", nargs="?", type=Path)
    take = parser.add_mutually_exclusive_group()
    take.add_argument("--from-scene", type=Path)
    take.add_argument("--sweep", action="store_true")
    parser.add_argument("--compare", type=Path, help="previous world bake directory")
    parser.add_argument("--live", action="store_true")
    args = parser.parse_args(sys.argv[sys.argv.index("--")+1:] if "--" in sys.argv else [])
    if args.compare and (not args.from_scene or args.live):
        parser.error("--compare requires a rebuild with --from-scene")
    if args.live:
        attach()
    else:
        base = Path("build/review")
        previous = sorted(base.glob("rig-[0-9][0-9][0-9]/hammer.blend"))
        source = args.from_scene
        if args.output is None and previous and not args.sweep:
            source = source or previous[-1]
        number = int(previous[-1].parent.name[4:])+1 if previous else 1
        folder = args.output or base/f"rig-{number:03}"
        build(folder, source, args.sweep)
        if args.compare:
            compare(folder, source, args.compare)
