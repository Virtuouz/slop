"""The ultra greatsword's trial table: the stock strokes wrapped, and its movement cells.

The new cells are more tracks in a copy of the stock animation file, in its own words, so the
game's solver gives them the same weight, the same two hands on the shaft and the same drag.
Each starts out of the stock stroke of the row before and ends on the last key of the stock
stroke of its own row: whatever follows joins as it joins today.

    python3 mods/combat/art/trial/ultra/moves.py [--preserve] [--stage] | --probe
"""
import copy
from dataclasses import replace
from math import cos, pi, sin
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
sys.path.insert(0, str(Path(__file__).resolve().parent))

from coulter import ATTACKS, CALIBRATION, COULTER, STOCK, blow, hop, lights, solve  # noqa: E402
from kit import ROOT  # noqa: E402
from kit.drawn import COLUMNS, ground, hot, pack, settle, turn_all  # noqa: E402

FOLDER = ROOT/"build/sketch/ultra/set"
BOTH = [.14, -.13, 1]
TUCK = dict(front_foot=[-3, 8, 3], rear_foot=[3.5, 7, -2])


def key(at, **channels):
    return dict(at=at, **channels)


def last(row):
    """The key a stock light ends on: what the next row's strokes come out of."""
    end = copy.deepcopy(STOCK["light"][row-1][-1])
    if isinstance(end, dict) and "at" not in end:
        end = copy.deepcopy(end["forward"][-1])
    return end | dict(drag=0)


# The hop-in aerial. The point stays planted behind while the fighter rises off it: the body
# goes first and arches, then the blade tears free, comes over the top and pulls the fighter
# down after it. The fall ends on the flat with the blade laid out in front.
VAULT = [
    key(-1, hips=[0, -3, 0], turn=[40, 70], lean=[0, 4], hand=[7.5, 16, -7], blade=[160, -40],
        hold=BOTH, aim=1, walk=0, drag=1, front_foot=[-3, 2, 4], rear_foot=[3.6, 1, -5],
        view_hand=[.52, -.4, .7], view_blade=[120, -30]),
    key(-.5, hips=[0, 1, 1], turn=[46, 82], lean=[-18, 6], hand=[8.5, 12.5, -9.5],
        blade=[170, -58], drag=0, front_foot=[-3, 5, 5], rear_foot=[3.6, 3, -6],
        view_hand=[.55, -.55, .6], view_blade=[150, -50]),
    key(0, hips=[0, 2, 1], turn=[36, 62], lean=[-24, 4], hand=[8, 25, -3], blade=[174, 40],
        front_foot=[-3, 4, 5], rear_foot=[3.6, 3, -7], view_hand=[.5, -.2, .6],
        view_blade=[176, 0]),
    key(.35, hips=[0, 2, 1], turn=[20, 34], lean=[-12, 2], hand=[7, 28, 2], blade=[168, 66],
        view_hand=[.4, .1, .7], view_blade=[150, 62]),
    key(.52, view_hand=[.36, .08, .8], view_blade=[80, 74]),
    key(.7, hips=[0, 1, 2], turn=[6, 8], lean=[18, 0], hand=[5, 28, 8], blade=[12, 70],
        view_hand=[.3, 0, .9], view_blade=[10, 62]),
    key(1, hips=[0, 0, 3], turn=[-2, -6], lean=[46, 0], hand=[1.5, 19, 13.5], blade=[0, -8],
        front_foot=[-3, 2, 5], rear_foot=[3.6, 3, -7], view_hand=[.34, -.42, .94],
        view_blade=[-10, 6]),
    key(1.2, hips=[0, -5, 3.4], lean=[52, 0], hand=[1.5, 15, 13.4], blade=[0, -8], drag=1,
        front_foot=[-3, 0, 8.6], rear_foot=[3.8, 0, -6.4], view_hand=[.34, -.52, .94],
        view_blade=[-14, -4]),
    key(1.3, hips=[0, -7, 3.2], lean=[50, 0], hand=[1.5, 13, 13], blade=[2, -8], drag=1),
    # It ends where it fell: the landing follow-up is asked for three ticks after the feet.
    key(2, hips=[0, -7, 3.2], turn=[-2, -6], lean=[50, 0], hand=[1.5, 13, 13], blade=[2, -8],
        drag=1, hold=BOTH, front_foot=[-3, 0, 8.6], rear_foot=[3.8, 0, -6.4],
        view_hand=[.34, -.5, .94], view_blade=[-14, 0]),
]

# The landing follow-up. Out of the crouch of the landing the blade is hauled forward along
# the floor on the weapon's side, leaves it in front, cuts upward through the target, goes
# over the top and falls behind: one wheel. The fighter is pulled onto the toes, then back.
HAUL = [
    key(-1, hips=[0, -6, 0], turn=[42, 78], lean=[16, 5], hand=[7.4, 15, -7], blade=[152, 0],
        hold=BOTH, aim=1, walk=0, drag=1, front_foot=[-2.6, 0, 3], rear_foot=[3.6, 0, -3.6],
        view_hand=[.52, -.4, .72], view_blade=[110, -20]),
    key(-.45, hips=[.3, -7, .5], turn=[38, 64], lean=[20, 6], hand=[8.5, 12, -3],
        blade=[128, 0], drag=1, view_hand=[.55, -.5, .8], view_blade=[80, -20]),
    key(0, hips=[.2, -7, 1.5], turn=[24, 40], lean=[26, 4], hand=[9.5, 10.5, 2], blade=[88, 0],
        drag=1, front_foot=[-3, 0, 6.4], rear_foot=[3.8, 0, -5], view_hand=[.5, -.55, .9],
        view_blade=[36, -16]),
    key(.4, hips=[.1, -6, 2], turn=[14, 22], lean=[22, 2], hand=[9.5, 11, 6], blade=[62, -4],
        drag=0, view_hand=[.4, -.5, .95], view_blade=[10, -8]),
    key(1, hips=[0, -1.5, 2.6], turn=[-4, -10], lean=[2, 0], hand=[3.5, 23, 12], blade=[8, 50],
        front_foot=[-3, 0, 8], rear_foot=[3.8, 0, -6], view_hand=[.3, -.1, .92],
        view_blade=[-4, 56]),
    key(1.15, hips=[0, .5, 1.6], lean=[-8, 0], hand=[2, 29.5, 7], blade=[10, 82],
        rear_foot=[3.8, 1.5, -5], view_hand=[.3, .1, .8], view_blade=[20, 74]),
    key(1.22, view_hand=[.32, .16, .74], view_blade=[90, 76]),
    key(1.3, hips=[0, 0, 0], turn=[6, 10], lean=[-14, 2], hand=[3.5, 30, 0], blade=[170, 60],
        view_hand=[.34, .2, .7], view_blade=[156, 66]),
    key(1.55, hips=[.2, -3.4, -1.6], turn=[30, 56], lean=[-4, 4], hand=[6.5, 21, -6.5],
        blade=[168, 4], rear_foot=[3.8, 0, -5.4], view_hand=[.45, -.2, .66],
        view_blade=[150, 20]),
    key(1.75, hips=[.2, -5.2, -.6], turn=[42, 78], lean=[12, 5], hand=[7.4, 16.5, -7.5],
        blade=[156, -10], drag=1, view_hand=[.52, -.38, .72], view_blade=[120, -10]),
]

# The crouch move. From the drag the blade is whipped round at ankle height, scraping until it
# has passed the weapon's side, and the fighter, knees deep, is turned after it.
SKIM = [
    key(-1, hips=[0, -7, 0], turn=[44, 80], lean=[16, 6], hand=[7.4, 12, -7], blade=[152, 0],
        hold=BOTH, aim=1, walk=0, drag=1, front_foot=[-3, 0, 4], rear_foot=[4, 0, -4],
        view_hand=[.52, -.45, .72], view_blade=[110, -20]),
    key(-.35, hips=[.5, -9, -1], turn=[52, 94], lean=[20, 8], hand=[8, 9, -8.5],
        blade=[164, 0], drag=1, view_hand=[.56, -.5, .66], view_blade=[130, -16]),
    key(0, hips=[.3, -9.4, 0], turn=[42, 74], lean=[22, 6], hand=[9.5, 8, -5], blade=[138, -4],
        drag=1, front_foot=[-3.4, 0, 5], rear_foot=[4.4, 0, -5], view_hand=[.56, -.52, .7],
        view_blade=[100, -14]),
    key(.5, hips=[0, -9.4, 1], turn=[12, 22], lean=[24, 3], hand=[10, 7.6, 4], blade=[80, -5],
        drag=.4, view_hand=[.5, -.56, .86], view_blade=[50, -10]),
    key(1, hips=[-.5, -9, 2.2], turn=[-18, -40], lean=[24, -3], hand=[4.5, 7.6, 11.5],
        blade=[8, -6], drag=0, front_foot=[-4, 0, 7.4], rear_foot=[4.4, 0, -6.4],
        view_hand=[.2, -.6, .94], view_blade=[0, -6]),
    key(1.15, turn=[-30, -62], hand=[-2.5, 8, 11], blade=[-44, -5],
        view_hand=[-.1, -.6, .92], view_blade=[-44, -4]),
    key(1.3, hips=[-.6, -8.4, 2], turn=[-36, -76], lean=[20, -7], hand=[-7, 9, 8],
        blade=[-96, -2], view_hand=[-.22, -.56, .84], view_blade=[-80, 0]),
    key(1.6, hips=[-.4, -6, 1.6], turn=[-34, -72], lean=[14, -7], hand=[-7, 14, 8],
        blade=[-140, 14], view_hand=[-.28, -.44, .8], view_blade=[-120, 30]),
]

# The jump attack out of a ground step. The blade is thrown up and over ahead of the fighter
# and hauls the body over the hilt (the turn itself is laid on in wheel() below); as the feet
# come round it is still falling, and lands with them.
FLIP = [
    key(-1, hips=[0, -1, 0], turn=[10, 16], lean=[10, 0], hand=[3, 21, 7], blade=[0, 56],
        hold=BOTH, aim=1, walk=0, drag=0, view_hand=[.34, -.1, .8], view_blade=[0, 60], **TUCK),
    key(-.6, hips=[0, -1, 0], turn=[4, 6], lean=[24, 0], hand=[2, 21, 8], blade=[0, 50],
        view_hand=[.34, -.3, .8], view_blade=[0, 30], **TUCK),
    key(-.25, hips=[0, -1, 0], turn=[0, 0], lean=[28, 0], hand=[2, 21, 8], blade=[0, 50],
        view_hand=[.34, 0, .7], view_blade=[0, 70], **TUCK),
    key(0, hips=[0, -1, .5], turn=[0, 0], lean=[22, 0], hand=[2, 22, 8], blade=[0, 58],
        view_hand=[.3, .05, .8], view_blade=[-4, 72], **TUCK),
    key(.5, hips=[0, -2, 2], lean=[30, 0], hand=[1.6, 22, 11], blade=[0, 30],
        front_foot=[-3, 5, 6], rear_foot=[3.8, 4, -4], view_hand=[.32, -.2, .92],
        view_blade=[-8, 40]),
    key(1, hips=[0, -5.4, 3.2], turn=[0, -4], lean=[38, 0], hand=[1.3, 15, 13.5],
        blade=[0, -5], drag=1, front_foot=[-2.8, 0, 9], rear_foot=[4.4, 0, -6.6],
        view_hand=[.34, -.5, .94], view_blade=[-14, 0]),
    key(1.15, hips=[0, -7, 3.4], lean=[44, 0], hand=[1.3, 13, 13.3], blade=[0, -6], drag=1),
    key(1.4, hips=[0, -6.4, 3.2], lean=[40, 0], hand=[1.5, 13, 13], blade=[4, -6], drag=1,
        view_hand=[.34, -.48, .94], view_blade=[-14, 4]),
]
# What the trial adds to the stock file's lights: index, keys, hit, length, step.
ADDED = dict(vault=(5, VAULT, 8, 19, None), haul=(6, HAUL, 7, 28, dict(distance=.5, **{
    "from": .3, "to": 1.1})), skim=(7, SKIM, 7, 29, dict(distance=.6, **{"from": .3, "to": 1.1})),
    flip=(8, FLIP, 10, 31, None))
# A hop pressed two ticks after the feet left: down again ten ticks later.
BEFORE, DOWN = 2, 10
LIVE = dict(vault=(6, 8.75), haul=(5.75, 7.75), skim=(5, 7.25), flip=(8.5, 10.75))


def animation(rows):
    """The stock file with one more light per (cell, row): the cell's keys and the row's end."""
    made, index = copy.deepcopy(STOCK), {}
    for name, row in rows:
        _, keys, *_ = ADDED[name]
        index[name, row] = len(made["light"])
        own = keys[-1]["at"] == 2
        track = copy.deepcopy(keys)+([] if own else [last(row) | dict(at=2)])
        if (name, row) == ("haul", 2):
            # Out of the aerial the blade already lies in front: nothing to haul forward.
            lying = copy.deepcopy(VAULT[-1]) | dict(walk=0, aim=1)
            track = [lying | dict(at=-.9), lying | dict(at=-.45),
                     lying | dict(at=0, hips=[.1, -7, 2.4], hand=[4, 12, 12], blade=[16, -6])
                     ]+track[3:]
        elif row > 1:
            # Out of a stock stroke the cell is not announced, and the solver would lead the
            # body through the rest stance on its way in. Two keys of the pose that stroke
            # ends on keep it where it is until the cell's own gather takes it.
            before = {k: v for k, v in last(row-1).items() if k != "spin"} | dict(walk=0, aim=1)
            if name == "flip":
                # The blade comes over on the side it was left on, never straight over the
                # top, where the weapon's turn has no one way to go.
                side = 1 if before["blade"][0] > 0 else -1
                over = dict(at=-.74 if row == 3 else -.66, blade=[side*90, 72], hand=[side*3, 21, 8])
                # Row 3 leaves at once: held a tick longer, its hand passes the shoulder too
                # fast for the bake to follow between two quarter ticks.
                held = [] if row == 3 else [before | dict(at=-.86)]
                track = [before | dict(at=-.95), *held, over if held else before | over | dict(
                    front_foot=[-3, 4, 4], rear_foot=[3.6, 3.5, -3])]+track[1:]
                at = len(held)+2
                track[at] = track[at] | dict(blade=[side*16, 58])
            else:
                track = [before | dict(at=-.95), before | dict(at=-.7)]+track[1:]
        made["light"].append(track)
    return made, index


# How far a strike is drawn in: pixels the hand may be ahead of the hips, the part kept of what
# it had past that, and the pixels the hips give. Flat sweeps come in most; the overheads and
# the aerials, which have only their arms for reach, least; the whirlwind and the landing
# follow-up cross the near space as they are.
STRONG, MILD = (4, .15, 2), (6.5, .22, 1.2)
CLOSE = {0: STRONG, 1: STRONG, 3: MILD, 4: STRONG, "skim": STRONG, "vault": MILD, "flip": MILD}


def near(made, index=None):
    """The same file with every light's strike drawn in to the body. Stock throws the hands a
    block ahead, and the cutting edge, which begins a quarter block past the fist, then goes
    round an enemy who stands against the fighter. Between the first strike key and the catch
    the hand stays close and the hips give a little ground: the edge crosses the space right
    in front of the chest and still ends at full reach farther out."""
    out = copy.deepcopy(made)

    how = dict(CLOSE)
    for (name, _), at in (index or {}).items():
        if name in CLOSE:
            how[at] = CLOSE[name]

    def pull(keys, reach, give, back):
        for k in keys:
            if -.01 <= k["at"] <= 1.16 and "hand" in k and k["hand"][2] > reach:
                x, y, z = k["hand"]
                k["hand"] = [x, y, round(reach+give*(z-reach), 2)]
                if "hips" in k:
                    k["hips"] = [k["hips"][0], k["hips"][1], round(k["hips"][2]-back, 2)]

    for at, track in enumerate(out["light"]):
        for keys in (track.values() if isinstance(track, dict) else [track]):
            if isinstance(keys, list) and at in how:
                pull(keys, *how[at])
    return out


def stroke(name, at, after=None):
    _, _, hit, length, step = ADDED[name]
    made = dict(blow=dict(step=at, hit=hit, length=length, heavy=False), step=step, hit=hit,
                after=after or blow(0), live=LIVE[name])
    if step is None:
        made["air"] = hop(BEFORE, length+20, 0)
    if name == "vault":
        # Asked for the next move while the landing still counts: it lies as it will lie.
        made["leave"] = DOWN+2
    return made


def wheel(clip, start=1.5, end=8.25):
    """The flip: everything the solver made is carried once round forward about the fist, the
    blade with it. It gathers speed as a falling weight does and is round before the cut."""
    from kit.drawn import RATE
    for i, row in enumerate(clip.rows):
        u = min(1, max(0, (i/RATE-start)/(end-start)))
        angle = 2*pi*u*u*(3-2*u)
        if 0 < u < 1:
            clip.rows[i] = turn_all(row, (sin(angle/2), 0, 0, cos(angle/2)), row["fist"])


def cells(close=True):
    """Every clip of the table by name. close draws the strikes in to the body, see near();
    without it the stock strokes are the stock ones to the pixel, for the blind comparison."""
    carried = [(row, way) for row in range(1, 5) for way in ("back", "left", "right")]
    wanted = [("vault", 1), ("skim", 1)]+[("haul", r) for r in range(1, 5)]
    wanted += [("flip", r) for r in range(2, 5)]
    made, index = animation(wanted)
    made = near(made, index) if close else made
    chains = {}
    for name, row in wanted:
        # The strokes before are the stock ones and expect a stock stroke after them, as the
        # clips of the table do: the cell takes over where the clip of the row before ends.
        before = lights(row-2)[:row-1] if row > 1 else []
        chains[f"{name}{row}"] = before+[stroke(name, index[name, row]) | dict(sudden=True)]
    # The landing follow-up of the second row comes out of the aerial, where it fell.
    follow = stroke("haul", index["haul", 2])
    chains["haul2"] = [stroke("vault", index["vault", 1]), follow | dict(sudden=True)]
    # The side finishes strike four ticks sooner, while the dash has hardly begun and the
    # target is still ahead. The dash itself is the stock one.
    for way in ("left", "right"):
        chains["s5_"+way+"_fix"] = lights(4, way, hit=5)
    clips = solve(chains, made)
    for name in chains:
        if name.startswith("flip"):
            wheel(clips[name])
        if name.startswith("s5_"):
            clips[name].check = 5
        else:
            ground(clips[name], COULTER)
    stock = __import__("coulter").preserved(carried, near(STOCK) if close else STOCK)
    for clip in [*stock.values(), clips["s5_left_fix"], clips["s5_right_fix"]]:
        clip.live = hot(clip, COULTER)
    if close:
        # No dead time: what is left of a stroke after its step is spread evenly, so the blade
        # keeps moving into the next load and never waits for the press.
        for clip in (stock | clips).values():
            settle(clip, COULTER)
    # A check on tick n must not sweep a target on tick n-1.
    for clip in stock.values():
        clip.live = (clip.check-.75, clip.live[1])
    # SwingTimer keeps the fractional deadline, but dispatches on whole
    # ticks. Carry the fourth stroke's half tick into the fifth recovery.
    for name, clip in (stock | clips).items():
        if name.startswith("s4_"):
            clip.leave += .5
        elif name.startswith("s5_"):
            clip.leave -= .5
    return stock | clips


def table(preserve=False):
    """Which clip each cell plays: steps by row, then the held press."""
    steps = {}
    for row in range(1, 5):
        cellar = dict.fromkeys(COLUMNS, f"s{row}_still")
        cellar |= {way: f"s{row}_{way}" for way in ("back", "left", "right")}
        cellar["landed"] = f"haul{row}"
        cellar["rising"] = cellar["falling"] = "vault1" if row == 1 else f"flip{row}"
        steps[f"s{row}"] = cellar
    steps["s1"]["crouch"] = "skim1"
    steps["s5"] = dict.fromkeys(COLUMNS, "s5_forward") | dict(
        back="s5_back", left="s5_left_fix", right="s5_right_fix")
    if preserve:
        steps["s5"].update(left="s5_left", right="s5_right")
    return steps, dict.fromkeys(COLUMNS, "heavy_still")


def power(clips):
    """Damage and stagger: the stock numbers of the row a cell stands in."""
    out = {}
    for name in clips:
        if name.startswith("heavy"):
            out[name] = ATTACKS["heavy"]["damage"], ATTACKS["heavy"]["stagger"]
        else:
            row = int(next(c for c in name if c.isdigit()))
            out[name] = ATTACKS["light"][row-1]["damage"], 0
    return out


def build(preserve=False):
    """Fail the trial if any required clip cannot be baked."""
    clips = cells(close=not preserve)
    steps, held = table(preserve)
    motion = {name: dict(carry=2) for name, clip in clips.items() if clip.air}
    weapon = replace(COULTER, calibration=CALIBRATION) if preserve else COULTER
    revision = pack(FOLDER, weapon, clips, steps, held, power(clips), motion=motion)
    return clips, revision


def probe():
    """Check both drawn hands before the compiler can drop an off-hand socket."""
    from bake import write
    from kit.drawn import drawing, java
    files = []
    for name, clip in cells().items():
        file = FOLDER/"probe"/(name+".gltf")
        write(file, drawing(clip, COULTER))
        files.append(file)
    print(java("GripProbe", *files), end="")


if __name__ == "__main__":
    if "--probe" in sys.argv:
        probe()
        sys.exit()
    _, revision = build("--preserve" in sys.argv)
    print("revision", revision)
    if "--stage" in sys.argv:
        sys.path.insert(0, str(ROOT/"mods/combat/art"))
        from sketch import stage
        stage(FOLDER)
