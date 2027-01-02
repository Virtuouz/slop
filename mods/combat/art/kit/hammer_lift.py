"""Adapter for the hammer rig's cached demonstrations."""
import json

from bake import apply, files_axes, mul
from kit import PIXEL
from kit.anchors import _leg
from kit.hammer import reach, shoulders
from kit.hammer_exchange import add, sub


def setup(scene):
    controls = scene.objects["Controls"]
    names = {"travel": "root", "main": "wrist.r", "off": "wrist.l"}
    names.update(butt="butt", face_a="A", face_b="B", b_tip="B.tip")
    for side, label in (("r", "right"), ("l", "left")):
        for bone in ("arm", "leg", "elbow", "knee", "wrist"):
            names[bone+"_"+side] = bone+"."+side
        for edge in ("toe", "heel"):
            names[label+"_"+edge] = edge+"."+side
    if "slop_frames" in scene:
        return names, json.loads(scene["slop_frames"])
    action = controls.animation_data.action.name
    if (scene.frame_start, scene.frame_end) != (1, 112):
        raise ValueError("use a cached demo or provide your own frame marks")
    if action == "Low sweep • Regrip":
        return names, {
            "supports": [["right_toe", 1, 112, "pivot"], ["left_toe", 1, 112, "pivot"]],
            "markers": {"main_half_turn": 1, "release_left": 14, "regrip_left": 36},
            "entries": {"catch": 1}, "yield": 90, "danger": [49, 68, 58], "patches": {}}
    if action != "Lift • Strike • Plant":
        raise ValueError("provide frame marks for this Action")
    return names, {
        "supports": [["right_toe", 1, 37, "plant"], ["right_toe", 37, 112, "pivot"],
                     ["left_toe", 1, 112, "plant"]],
        "markers": {"main_half_turn": 1, "load": 19, "high": 64, "sink": 90},
        "entries": {"catch": 1}, "yield": 90, "danger": [74, 83, 82],
        "patches": {"drum": ["b_tip", 82, 112]}}


def fit(row, tick):
    """Trade pelvis position for the missing shoulder offsets, retaining both toe targets."""
    def model(p):
        x, y, z = p
        return x/PIXEL, -y/PIXEL, -z/PIXEL

    def turn(name):
        return files_axes(row[name][3:])

    def place(name):
        return model(row[name][:3])

    pelvis, chest, waist = map(turn, ("hips", "chest", "waist"))
    x, y, z = place("hips")
    _, pivots = shoulders((x, 24-y, z), pelvis, chest, waist)
    shifts = [sub(place("arm_"+side), pivots[sign]) for side, sign in (("r", -1), ("l", 1))]
    shift = tuple((a+b)/2 for a, b in zip(*shifts))
    x, y, z = add((x, y, z), shift)
    result = dict(row, hips=[x*PIXEL, -y*PIXEL, -z*PIXEL, *row["hips"][3:]])
    for side, sign, foot, hand in (("_r", -1, "right_toe", "main"), ("_l", 1, "left_toe", "off")):
        pole = apply(turn("arm"+side), (0, 0, 1))
        arm, elbow, _ = reach(add(pivots[sign], shift), place(hand), sign, pole)
        target = sub(place(foot), (x, y, z))
        leg, knee = _leg({"hips": (pelvis,)}, side, -2, target, tick)
        for name, q in (("arm", arm), ("elbow", mul(arm, elbow)),
                        ("leg", leg), ("knee", mul(leg, knee))):
            result[name+side] = [*row[name+side][:3], *files_axes(q)]
    return result
