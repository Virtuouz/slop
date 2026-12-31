"""Run in Blender against a fresh hammer demo, writing to a new test directory."""
from pathlib import Path
import sys

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import hammer_rig as rig


def match(change, *args):
    before = rig.pose()
    change(*args)
    after = rig.pose()
    for joint, (p, q) in before.items():
        if joint.startswith(("patch", "load")):
            continue
        point, turn = after[joint]
        assert (p-point).length < 1e-5, (change, args, joint, p, point)
        assert abs(q.dot(turn)) > .99999, (change, args, joint, q, turn)


def curves():
    return {(c.data_path, c.array_index): [tuple(p.co) for p in c.keyframe_points]
            for c in bpy.data.objects["Controls"].animation_data.action.fcurves}


def test(folder):
    scene = bpy.context.scene
    for f in range(1, 113):
        scene.frame_set(f)
        state = rig.pose()
        for name, (p, q) in state.items():
            cached = bpy.data.objects[name].matrix_world
            assert (p-cached.translation).length < 1e-5, (f, name)
            assert abs(q.dot(cached.to_quaternion())) > .99999, (f, name)
        for side in (".r", ".l"):
            edge = tuple(rig.EDGES)[rig.controls()["Leg"+side]["pivot"]]
            for a, b in (("wrist", "socket"), (edge, "load")):
                assert (state[a+side][0]-state[b+side][0]).length < 1e-5, (f, a, side)
        if f == 82:
            plant = state["B.tip"][0]
            assert abs(plant.z) < 1e-5
        if f > 82:
            assert (plant-state["B.tip"][0]).length < 1e-5
        for side in (".r", ".l"):
            assert state["ankle"+side][1] == state["knee"+side][1]
            assert abs((state["toe"+side][0]-state["heel"+side][0]).length-4*rig.P) < 1e-6
    source = bpy.data.filepath
    rig.attach()
    scene.frame_set(37)
    # Legacy translation and boot rotation curves must never move the solved rig.
    for name in ("Shoulder.r", "Shoulder.l", "Look"):
        bone = rig.controls()[name]
        assert all(bone.lock_location)
        match(setattr, bone, "location", (.1, .1, .1))
    for name in ("Ankle.r", "toe.r", "heel.l", "sole.l"):
        bone = rig.controls()[name]
        assert all(bone.lock_rotation)
        match(setattr, bone, "rotation_euler", (.1, .1, .1))
    for leader in ("Hand.r", "Hand.l", "Hammer"):
        match(rig.transfer, leader)
    for side in ("r", "l"):
        for kind in ("Arm.", "Leg."):
            match(rig.switch, kind+side, True)
            match(rig.switch, kind+side, False)
        match(rig.grip, side, False)
        match(rig.pivot, side, "heel")
        match(rig.pivot, side, "toe")
        foot = rig.controls()["toe."+side]
        p = rig.pose()[foot.name][0]
        before = rig.pose()["heel."+side][0]
        rig.controls()["PoleLeg."+side].location.x += .3
        assert (before-rig.pose()["heel."+side][0]).length > .001
        foot.rotation_euler.x = .15
        assert (p-rig.pose()[foot.name][0]).length < 1e-5
    match(rig.switch, "Arm.r", True)
    rig.controls()["Arm.r"].rotation_euler.x += .1
    assert (rig.pose()["wrist.r"][0]-rig.pose()["socket.r"][0]).length < 1e-5
    match(rig.switch, "Arm.r", False)
    match(rig.pin, "A.near")
    p = rig.pose()["A.near"][0]
    rig.controls()["Pin"].rotation_euler.z += .4
    assert (p-rig.pose()["A.near"][0]).length < 1e-5
    rig.controls()["Travel"].location.x += 1
    miss = rig.pose()
    assert (miss["socket.r"][0]-miss["wrist.r"][0]).length > .1
    assert (miss["A.near"][0]-p).length < 1e-5

    # Reload the untouched demo. Edit one key, then compare every channel on disk.
    bpy.ops.wm.open_mainfile(filepath=source)
    folder.mkdir(parents=True)
    bpy.context.scene.frame_set(37)
    bone = rig.controls()["Chest"]
    before = curves()
    bone.rotation_euler.z += .125
    rig.key(bone, "rotation_euler")
    expected = curves()
    assert sum(before[k] != v for k, v in expected.items()) == 1
    edit = folder/"edited.blend"
    bpy.ops.wm.save_as_mainfile(filepath=str(edit))
    rig.build(folder/"rebuilt", edit)
    bpy.ops.wm.open_mainfile(filepath=str(folder/"rebuilt/hammer.blend"))
    assert curves() == expected
    rig.build(folder/"sweep", sweep=True)
    scene = bpy.context.scene
    for f in range(1, 113):
        scene.frame_set(f)
        state = rig.pose()
        for side in (".r", ".l"):
            assert (state["toe"+side][0]-state["load"+side][0]).length < 1e-5
            assert (state["wrist"+side][0]-state["goal"+side][0]).length < 1e-5
        gap = (state["wrist.l"][0]-state["socket.l"][0]).length
        if f == 25:
            assert gap > .05
        if f <= 14 or f >= 36:
            assert gap < 1e-5
    print("Hammer demos, switches, reach, pin and edited Action passed")


test(Path(sys.argv[sys.argv.index("--")+1]).resolve())
