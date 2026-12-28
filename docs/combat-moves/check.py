"""Checks the moves in data/ against today's movesets: python3 docs/combat-moves/check.py

Totals of time and damage, heavy attacks, ways in, whether the paths are ones a body can swing, and
whether the tables and pictures are up to date.
Ends with 1 if anything is wrong. Proposed kinds have no numbers of today; for them only the rule of
all movesets is checked, that a phrase does as much damage as single swings in the same time.
"""
import json
import math
import sys

from body import ARM, end as flown, feet, pose
from draw import everything, ring
from path import HERE, gaps, load, place, tip

REPO = HERE.parents[1]
COMBAT = "mods/combat/src/main/resources/data/slop_combat/slop_combat/moveset/"
PAIR_BONUS = 1.15
wrong = []


def check(ok, kind, text):
    if not ok:
        wrong.append(f"{kind}: {text}")


def near(a, b, by=0.011):
    return abs(a - b) <= by


def moveset(file):
    return json.loads((REPO / file).read_text())


def speeds():
    """What a weapon type says, where there is one. A diamond axe has 1.0."""
    folder = REPO / "mods/weapons/src/main/resources/data/slop_weapons/slop_weapons/weapon_type"
    return {f.stem: json.loads(f.read_text())["attack_speed"] for f in folder.glob("*.json")} | {"axe": 1.0}


def today(key, kind):
    """Time in ticks, damage, the damage of each hand and the heavy attack, from the shipped files."""
    speed = speeds()
    if "pair" not in kind:
        if not kind["today"]:
            return None
        m = moveset(kind["today"])
        name = kind["today"].split("/")[-1][:-5]
        own = speed[name]
        swings = sum(a["duration"] for a in m["light"])
        damage = sum(a["damage"] for a in m["light"])
        return own, swings, damage, None, m["heavy"], m["heavy"]["damage"]
    # DualStyle.guess and Dual.lightFactor: main, off, main, off, both.
    main, off = (moveset(COMBAT + p + ".json") for p in kind["pair"])
    a, b = (speed[p] for p in kind["pair"])
    own = (a + b) / 2
    lights = [m["light"][i % len(m["light"])]["duration"]
              for m, i in ((main, 0), (off, 0), (main, 1), (off, 1), (main, 2))]
    shared = lights[4] / 2
    hands = {"main": PAIR_BONUS * a / own * (lights[0] + lights[2] + shared),
             "off": PAIR_BONUS * b / own * (lights[1] + lights[3] + shared)}
    return own, sum(lights), sum(hands.values()), hands, main["heavy"], main["heavy"]["damage"] * PAIR_BONUS


def totals(key, k):
    blows = k["phrase"]
    check(near(sum(b["damage"] for b in blows), k["damage"]), key, "the blows' damage isn't the phrase's")
    check(near(k["swings"] * 20 / k["speed"], k["ticks"]), key, "swings and ticks don't agree")
    check(blows[0]["start"] == 0 and near(blows[-1]["end"], k["ticks"]), key, "blows don't fill the phrase")
    for a, b in zip(blows, blows[1:]):
        check(a["end"] == b["start"], key, f"a hole before {b['name']}")
    old = today(key, k)
    if old:
        speed, swings, damage, hands, heavy, heavy_damage = old
        check(near(speed, k["speed"]), key, f"speed {k['speed']}, today {speed}")
        check(near(swings, k["swings"]), key, f"{k['swings']} swings, today {swings}")
        check(near(swings * 20 / speed, k["ticks"]), key, f"{k['ticks']} ticks, today {swings * 20 / speed}")
        check(near(damage, k["damage"]), key, f"damage {k['damage']}, today {damage}")
        for hand in hands or ():
            own = sum(b["damage"] for b in blows if b["hand"] == hand)
            check(near(own, hands[hand]), key, f"{hand} hand {own}, today {hands[hand]}")
        h = k["heavy"]
        check(near(h["ticks"], heavy["duration"] * 20 / speed), key, "heavy time")
        check(near(h["damage"], heavy_damage), key, "heavy damage")
        check(h["stagger"] == heavy["stagger"], key, "heavy stagger")
        # One that leaves the ground takes as long as a leap does.
        check("flight" in h or h["hit"] <= heavy["hit_ticks"], key, "the heavy blow lands later than today")
    else:
        check(0.98 <= k["damage"] / k["swings"] <= 1.02, key, "damage over time")
        check(near(k["heavy"]["swings"] * 20 / k["speed"], k["heavy"]["ticks"]), key, "heavy time")
    return old


def taps(key, k):
    """Stopping after any tap must not pay much more or less than the whole phrase."""
    blows = k["phrase"]
    for tap in sorted({b["tap"] for b in blows}):
        own = [b for b in blows if b["tap"] == tap]
        ticks = own[-1]["end"] - own[0]["start"]
        pays = sum(b["damage"] for b in own) / ticks / (k["damage"] / k["ticks"])
        check(0.75 <= pays <= 1.26, key, f"tap {tap} pays {pays:.2f} of its time")
        check(ticks >= 8, key, f"tap {tap} is only {ticks} ticks long")
    for name, way in k["ways_in"].items():
        own = [b for b in blows if b["tap"] == way["instead_of_tap"]]
        check(near(way["ticks"], own[-1]["end"] - own[0]["start"]), key, f"{name}: other time than its tap")
        check(near(way["damage"], sum(b["damage"] for b in own)), key, f"{name}: other damage than its tap")
    check(set(k["ways_in"]) == {"sprint", "jump", "roll", "perfect_block"}, key, "a way in is missing")


def step(key, name, blow):
    s = blow["step"]
    if s["distance"]:
        check(s["to"] <= blow["hit"], key, f"{name}: the foot lands after the hit")
        check(s["distance"] / (s["to"] - s["from"]) <= 0.5, key, f"{name}: a step faster than the engine allows")


def swing(key, name, keys, blow, start, whole=None):
    """The end of the weapon is in front at the hit, at its reach, and the strike is short and fast."""
    hit = blow["hit"]
    x, y, z = tip(keys, hit)
    ahead = math.degrees(math.atan2(x, z))
    if blow.get("edge") == "butt":
        check(abs(ahead) > 170, key, f"{name}: the head isn't behind while the butt hits")
        return
    check(abs(ahead) < 12, key, f"{name}: passes the front at another time ({ahead:.0f} degrees)")
    check(near(math.dist((0, 0, 0), (x, y, z)), blow["tip"], 0.06), key, f"{name}: other reach than its path")
    if blow.get("edge") == "hook" and blow.get("hold_before"):
        return
    if blow.get("step_after") and key == "scythe":
        # The pull home: it comes toward the body, hard, and floats before it instead of standing.
        fast = max(math.dist(tip(keys, hit - i / 10), tip(keys, hit - i / 10 - 0.1)) * 10 for i in range(20))
        check(fast >= 1, key, f"{name}: a weak pull, {fast:.1f} blocks in a tick")
        check(tip(keys, hit - 1)[2] - tip(keys, hit + 1)[2] > 1, key, f"{name}: doesn't come toward the body")
        slow = min(math.dist(tip(keys, blow["start"] + i / 10), tip(keys, blow["start"] + i / 10 + 0.1)) * 10 for i in range(30))
        check(slow >= 0.1, key, f"{name}: stands still before the pull")
    before = tip(keys, max(start, hit - 3))
    check(math.dist(before, (x, y, z)) > 0.35 * blow["tip"], key, f"{name}: nothing to see before the hit")


def paths(key, k):
    for hand, keys in k["path"].items():
        times = [p[0] for p in keys]
        check(times == sorted(set(times)) and times[0] == 0 and near(times[-1], k["ticks"]), key, f"{hand} times")
        check(math.dist(place(keys[0][1:]), place(keys[-1][1:])) < 0.12, key, f"{hand} path doesn't close")
        for b in k["phrase"]:
            if b["hand"] == hand:
                swing(key, b["name"], keys, b, 0)
        # It never stands still, except where it is stuck in something.
        stuck = [(b["hit"], b["hit"] + b["hold_after"]) for b in k["phrase"] if "hold_after" in b]
        stuck += [(b["hit"] - b["hold_before"] - 2, b["hit"]) for b in k["phrase"] if "hold_before" in b]
        n = int(k["ticks"] * 4)
        way = [math.dist(tip(keys, i / 4), tip(keys, (i + 1) / 4)) * 4 for i in range(n)]
        slow = longest = 0
        for i, v in enumerate(way):
            free = not any(a - 0.5 <= i / 4 <= b + 0.5 for a, b in stuck)
            slow = slow + 1 if free and v < 0.04 * max(way) and v < 0.03 else 0
            longest = max(longest, slow / 4)
        check(longest <= (4 if "pair" in k else 1.5), key, f"{hand} weapon stands still for {longest} ticks")
        check(max(way) < 2.9, key, f"{hand} weapon moves {max(way):.1f} blocks in a tick")
    for name, move in [("heavy", k["heavy"]), *k["ways_in"].items()]:
        step(key, name, move)
        swing(key, name, move["path"], move, 0)
        check(near(move["path"][-1][0], move["ticks"]), key, f"{name}: path and time")
        hand = move.get("hand", "main")
        end = k["ticks"] if name == "heavy" else [
            b for b in k["phrase"] if b["tap"] == move["instead_of_tap"]][-1]["end"]
        if "flight" in move:
            leap(key, move)
        gap = math.dist(place(move["path"][-1][1:]), tip(k["path"][hand], end))
        check(gap < 0.25, key, f"{name}: ends {gap:.2f} blocks from where the phrase goes on")
    for b in k["phrase"]:
        step(key, b["name"], b)
        check("loose" not in b, key, f"{b['name']}: leaves the hands, that is kept for combat abilities")


def kept(key, k):
    """What is kept for combat abilities: it adds up, and stays near while it is loose."""
    keys = k["path"]["main"]
    check(near(sum(b["damage"] for b in k["phrase"]), k["damage"]), key, "the blows' damage isn't the move's")
    check(k["phrase"][0]["start"] == 0 and k["phrase"][-1]["end"] == k["ticks"] == keys[-1][0], key, "times")
    for b in k["phrase"]:
        step(key, b["name"], b)
        swing(key, b["name"], keys, b, 0)
        if "loose" in b:
            free = b["loose"]
            check(free["ahead"] <= 1 and free["to"] - free["from"] <= 12, key, "too far or too long out of the hands")
            check(all(math.dist((0, 0, 0), tip(keys, t)) < 3 for t in range(free["from"], free["to"])), key, "flies away")


def leap(key, h):
    """A heavy attack through the air: in order, a leap a body can do, and a blade that two arms can hold."""
    f, blows = h["flight"], h["blows"]
    order = [0, f["roll_until"], f["launch"], blows[0]["at"][0], blows[0]["at"][1], f["top"], f["land"], h["hit"]]
    check(order == sorted(order) and h["hit"] + h["hold_after"] < h["ticks"], key, "leap: moments out of order")
    check(blows[0]["at"][0] - f["roll_until"] >= 2, key, "leap: the engine makes a roll wait for the first pass")
    check(blows[1]["at"][0] >= f["land"] and blows[1]["at"][1] - blows[1]["at"][0] <= 3, key, "leap: slam cuts in the air")
    check(near(sum(b["damage"] for b in blows), h["damage"]), key, "leap: the blows' damage isn't the attack's")
    check(near(feet(h, f["land"])[0], h["step"]["distance"]) and near(feet(h, f["top"])[1], f["up"]), key, "leap: way and step")
    check(near(feet(h, f["launch"])[1], 0) and near(feet(h, f["land"])[1], 0), key, "leap: feet aren't on the ground")
    check(f["land_window"][0] <= f["land"] <= f["land_window"][1], key, "leap: lands outside its window")
    lean = [k[1] for k in h["body"] if k[0] <= h["hit"]]
    check(330 <= max(lean) - min(lean) <= 420, key, "leap: not one whole flip")
    air = [k[1] for k in h["body"] if f["launch"] <= k[0] <= h["hit"]]
    check(air == sorted(air), key, "leap: the body turns back in the air")
    ticks = [i / 10 for i in range(h["ticks"] * 10)]
    check(min(flown(h, t)[1] for t in ticks) > -0.02, key, "leap: the blade goes through the ground")
    # Later it comes round the side, which a view from the side can't tell.
    check(max(pose(h, t)["arm"] for t in ticks if t <= h["hit"] + h["hold_after"]) <= ARM + 0.05, key, "leap: the arms are too short for the path")
    check(max(math.dist(flown(h, t), flown(h, t + 0.1)) * 10 for t in ticks) < 3.2, key, "leap: too fast to see")
    for t in ticks:
        if any(b["at"][0] <= t <= b["at"][1] for b in blows):
            z, y, _ = (flown(h, t)[0] - feet(h, t)[0], *flown(h, t))
            check(z > 0, key, f"leap: cuts behind the body at {t}")


def alike(kinds):
    """How far apart two rhythms are, 0 being the same: the gaps as parts of the phrase, and the pace."""
    found = []
    names = list(kinds)
    for i, a in enumerate(names):
        for b in names[i + 1:]:
            x, y = gaps(kinds[a]), gaps(kinds[b])
            if len(x) == len(y):
                p, q = ([g / sum(v) for g in v] for v in (x, y))
                pace = abs(math.log2(sum(x) / sum(y))) / 4
                found.append((sum(abs(m - n) for m, n in zip(p, q)) + pace, a, b))
    return sorted(found)


def overlap(a, b):
    """How much of the beat of two kinds falls together from the first hit on, in seconds and with
    the weight of the blows: 1 is all of it. For kinds with another number of hits too."""
    def pulse(k):
        first = k["phrase"][0]["hit"]
        return [(b["hit"] - first, math.sqrt(b["damage"] / k["damage"])) for b in k["phrase"]] + [(k["ticks"], .5)]

    def product(p, q):
        return sum(v * w * math.exp(-((s - t) / 3) ** 2) for s, v in p for t, w in q)

    p, q = pulse(a), pulse(b)
    return product(p, q) / math.sqrt(product(p, p) * product(q, q))


def main():
    kinds = load()
    print(f"{'kind':18} {'ticks':>6} {'today':>6} {'damage':>7} {'today':>6}   gaps between hits")
    for key, k in kinds.items():
        old = totals(key, k)
        taps(key, k)
        paths(key, k)
        g = gaps(k)
        check(max(g) >= 1.25 * min(g), key, "the beat is even")
        t = (f"{old[1] * 20 / old[0]:.4g}", f"{old[2]:.4g}") if old else ("-", "-")
        print(f"{key:18} {k['ticks']:6} {t[0]:>6} {k['damage']:7} {t[1]:>6}   {' '.join(f'{x:g}' for x in g)}")
    kept("loosed_ring", ring())
    print("\nclosest rhythms (0 = the same)")
    for far, a, b in alike(kinds)[:6]:
        print(f"  {far:.2f}  {a} / {b}")
        check(far >= 0.25, a, f"feels like {b}")
    print("\nmost of the beat in common (1 = all)")
    names = list(kinds)
    common = sorted(((overlap(kinds[a], kinds[b]), a, b) for i, a in enumerate(names) for b in names[i + 1:]), reverse=True)
    for much, a, b in common[:6]:
        print(f"  {much:.2f}  {a} / {b}")
    print("  scythe: " + ", ".join(f"{overlap(kinds['scythe'], kinds[b]):.2f} {b}" for b in names if b != "scythe"))
    for file, content in everything().items():
        check(file.exists() and file.read_text() == content, file.name, "is out of date, run draw.py")
    print("\n" + ("\n".join(wrong) if wrong else "all right"))
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
