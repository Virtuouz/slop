#!/usr/bin/env python3
"""Ideas for new places: draws what an author hasn't decided, keeps what the engine can't do out, and says why.

python3 tools/poi/atlas.py new --seed 41 --lock purpose=tollhouse --want site=roadside --not activity=storm --count 3
python3 tools/poi/atlas.py new --seed 41 --again emotion          the same idea with another emotion; the rest stays
python3 tools/poi/atlas.py brief <id> --seed 41 [the same words]  writes a brief.json to start from
python3 tools/poi/atlas.py axes                                   what can be locked, wanted or ruled out
python3 tools/poi/atlas.py selftest

An idea isn't a family. Somebody still has to say what one does there, draw the room people remember, and look at it.
"""

import argparse
import functools
import hashlib
import json
import random
import sys
from collections import Counter
from pathlib import Path

import catalog

WORDS = json.loads((Path(__file__).parent / "ideas.json").read_text())
AXES, ROOMS, RULES = WORDS["axes"], WORDS["rooms"], WORDS["rules"]
# The axes that decide most come first, so that the rest is drawn to fit them.
ORDER = ["purpose", "scale", "site", "activity", "occupants", "history", "civilization", "architecture", "emotion", "rarity", "freedom"]
WANTED = 6
# What the briefs call the places of an idea, and the land the kit knows.
SITES = {"below a ruin": "surface", "in the rock": "underground"}
LAND = {"roadside": "dry_land", "farmland": "open_land", "hilltop": "high_land", "woodland": "woodland", "dark woods": "dark_woods", "snow": "cold_land", "waste": "waste_land",
        "below a ruin": "dry_land", "in the rock": "dry_land"}


class Conflict(Exception):
    def __init__(self, text, ways):
        super().__init__(text)
        self.ways = ways


def holds(when, idea):
    return all(idea.get(axis) in values for axis, values in when.items())


def broken(idea):
    """The rules that what is known of an idea already breaks. What isn't known yet breaks none."""
    for rule in RULES:
        if not holds(rule["when"], idea):
            continue
        rooms = ROOMS.get(idea.get("purpose"))
        least, most = rule.get("rooms", {}).get("min", 0), rule.get("rooms", {}).get("max", 99)
        if "rooms" in rule and rooms is not None and not least <= rooms <= most:
            yield rule, "purpose"
        for axis, allowed in rule.get("only", {}).items():
            if axis in idea and idea[axis] not in allowed:
                yield rule, axis


TIED = [a for a in ORDER if any(a in r["when"] or a in r.get("only", {}) or a == "purpose" and "rooms" in r for r in RULES)]


def solvable(idea, excluded):
    """Whether the rest can be filled at all. Only the axes that a rule names can be in each other's way."""
    return _solvable(frozenset((a, v) for a, v in idea.items() if a in TIED), frozenset((a, v) for a, vs in excluded.items() for v in vs))


@functools.lru_cache(maxsize=None)
def _solvable(known, excluded):
    idea = dict(known)
    left = next((a for a in TIED if a not in idea), None)
    if left is None:
        return True
    return any(_solvable(known | {(left, v)}, excluded) for v in AXES[left] if (left, v) not in excluded and not any(True for _ in broken({**idea, left: v})))


def draw(seed, locked=None, wanted=None, excluded=None, again=None):
    """One idea and how each axis came about. Every axis has its own source of chance, so another draw of one leaves the others alone."""
    locked, wanted, excluded, again = locked or {}, wanted or {}, excluded or {}, Counter(again or ())
    for axis, value in locked.items():
        if value in excluded.get(axis, ()):
            raise Conflict(f"A-C02  {axis}={value} is both locked and ruled out", [f"drop one of the two for {axis}"])
    for rule, axis in broken(locked):
        other = next((a for a in rule["when"] if a != axis), axis)
        raise Conflict(f"A-C01  {other}={locked[other]} (locked) and {axis}={locked[axis]} (locked): {rule['why']} ({rule['id']})", ways_out(locked, excluded, (other, axis)))
    if not solvable(dict(locked), excluded):
        raise Conflict("A-C03  nothing is left that fits all that is locked and ruled out", ways_out(locked, excluded, tuple(locked)))
    idea, state = dict(locked), {axis: "locked" for axis in locked}
    for axis in ORDER:
        if axis in idea:
            continue
        # The others are drawn as if this one had never been drawn again, unless they can't stay.
        for turn in range(again[axis] + 1):
            # First what the axis would be by itself. Only if a rule is against it, the next by weight.
            source = random.Random(hashlib.sha256(f"{seed}/{axis}/{turn}".encode()).digest())
            weight = lambda v: AXES[axis][v] * (WANTED if v in wanted.get(axis, ()) else 1)  # noqa: E731
            ranked = sorted((v for v in AXES[axis] if v not in excluded.get(axis, ())), key=lambda v: -(source.random() ** (1 / weight(v))))
            fitting = (v for v in ranked if not any(True for _ in broken({**idea, axis: v})) and solvable({**idea, axis: v}, excluded))
            value = next((v for v in fitting if not turn or v != value), ranked[0] if not turn else value)
        idea[axis] = value
        by = next((r["id"] for r, _ in broken({**idea, axis: ranked[0]})), None) if value != ranked[0] else None
        state[axis] = "wanted" if value in wanted.get(axis, ()) else f"fits {by}" if by else "drawn"
    return idea, state


def ways_out(locked, excluded, axes):
    """For each lock: would it work without it, and with what instead?"""
    found = []
    for axis in dict.fromkeys(axes):
        rest = {a: v for a, v in locked.items() if a != axis}
        if any(True for _ in broken(rest)):
            continue
        fit = [v for v in AXES[axis] if v not in excluded.get(axis, ()) and not any(True for _ in broken({**rest, axis: v})) and solvable({**rest, axis: v}, excluded)]
        if fit:
            found.append(f"unlock {axis} ({', '.join(fit[:4])} fit{'s' if len(fit) == 1 else ''})")
    return found or ["unlock more than one of them"]


def derived(idea):
    out = {}
    for rule in WORDS["derived"]:
        if rule["what"] not in out and holds(rule["when"], idea):
            out[rule["what"]] = (rule["is"], rule["id"])
    return out


def score(idea, state, wanted, families):
    """Three parts, each from 0 to 1: how much of what was wanted is in it, how far it is from all families, and how well the axes go together."""
    asked = [a for a in wanted if a in idea]
    fit = sum(idea[a] in wanted[a] for a in asked) / len(asked) if asked else 1.0
    mine = {"activity": idea["activity"], "combat": derived(idea)["combat"][0], "occupants": idea["occupants"], "scale": idea["scale"], "site": SITES.get(idea["site"], "surface")}
    near = (0.0, None)
    for name, family in families.items():
        same = [2 * (mine["activity"] == family["activity"]), mine["combat"] == family["combat"], 1.5 * (mine["occupants"] == family["occupants"]), mine["scale"] == family["scale"],
                mine["site"] == family["site"], 3 * (idea["purpose"] in " ".join([name.replace("_", " "), family["brief"].get("title", ""), family["brief"].get("fantasy", "")]).lower())]
        near = max(near, (sum(same) / 9.5, name), key=lambda n: n[0])
    bent = sum(s.startswith("fits") for s in state.values()) / len(ORDER)
    return fit, 1 - near[0], 1 - bent, near[1]


def tell(seed, idea, state, wanted, families, again=()):
    fit, far, whole, near = score(idea, state, wanted, families)
    print(f"#{seed}{''.join('+' + a for a in again)}  {idea['purpose']}, {idea['history']}, {idea['site']}")
    for how in ("locked", "wanted", "drawn"):
        if any(s == how for s in state.values()):
            print(f"  {how:8} " + " · ".join(f"{a} {idea[a]}" for a in ORDER if state[a] == how))
    for axis in ORDER:
        if state[axis].startswith("fits"):
            rule = next(r for r in RULES if r["id"] == state[axis][5:])
            print(f"  bent     {axis} {idea[axis]}, because {rule['why']} ({rule['id']})")
    print("  follows  " + " · ".join(f"{what} {value} ({rule})" for what, (value, rule) in derived(idea).items()))
    print(f"  a thought  {thought(seed, idea)}")
    print(f"  score {(fit + far + whole) / 3:.2f}   wanted {fit:.2f} · new {far:.2f}{f' (nearest {near})' if near else ''} · unbent {whole:.2f}")


def thought(seed, idea):
    return random.Random(f"{seed}/thought/{idea['emotion']}").choice(WORDS["wrong"][idea["emotion"]])


def brief(name, seed, idea):
    """Only what the idea knows. The rest says TODO, and the catalog refuses a brief that still does."""
    follows = derived(idea)
    return {"schema": 1, "id": name, "namespace": "slop_places", "title": "TODO", "status": "draft",
            "fantasy": f"TODO: {thought(seed, idea)}", "decision": "TODO: what does one have to decide here?", "scale": idea["scale"], "site": SITES.get(idea["site"], "surface"),
            "activity": idea["activity"], "occupants": idea["occupants"], "combat": follows["combat"][0], "silhouette": "TODO: what does one see from 60 blocks?",
            "principal_room": "TODO: the room people remember", "trace_of_use": "TODO: what shows that somebody was here?", "must_have": [], "may_have": [], "never": ["boss"],
            "idea": {"seed": seed, "land": LAND[idea["site"]], **{a: idea[a] for a in ORDER}, **{k: v for k, (v, _) in follows.items()}}}


def pairs(said):
    out = {}
    for one in said:
        axis, _, value = one.partition("=")
        if axis not in AXES:
            raise SystemExit(f"A-C04  there is no axis {axis!r}; there are {', '.join(ORDER)}")
        if value not in AXES[axis]:
            raise SystemExit(f"A-C04  {axis} can't be {value!r}; it can be {', '.join(AXES[axis])}")
        out.setdefault(axis, []).append(value)
    return out


def selftest():
    done = []
    for seed in range(1000):
        idea, state = draw(seed)
        assert set(idea) == set(ORDER) and not list(broken(idea)), (seed, idea)
        done.append(idea)
    assert draw(41) == draw(41)
    for axis in ORDER:
        never = set(AXES[axis]) - {i[axis] for i in done}
        assert not never, f"{axis} is never {never}"
    # Drawing one axis again leaves those alone that nothing ties to it.
    changed = Counter()
    for seed in range(200):
        before, after = draw(seed)[0], draw(seed, again=["emotion"])[0]
        assert before["emotion"] != after["emotion"] and all(before[a] == after[a] for a in ORDER if a != "emotion"), seed
        after = draw(seed, again=["site"])[0]
        changed.update(a for a in ORDER if before[a] != after[a])
    assert changed["site"] > 190 and changed["emotion"] == 0, changed
    # Locks hold, or the tool says why they can't.
    for seed in range(200):
        r = random.Random(seed)
        locked = {a: r.choice(list(AXES[a])) for a in r.sample(ORDER, 4)}
        try:
            idea, _ = draw(seed, locked)
            assert all(idea[a] == v for a, v in locked.items())
        except Conflict as e:
            assert str(e).startswith("A-C") and e.ways, locked
    try:
        draw(41, {"scale": "scene", "purpose": "tollhouse"})
        raise AssertionError("a tollhouse without rooms was accepted")
    except Conflict as e:
        assert str(e).startswith("A-C01") and any("scale" in w for w in e.ways) and any("purpose" in w for w in e.ways), e.ways
    hit = sum(draw(s, wanted={"site": ["snow"]})[0]["site"] == "snow" for s in range(300)) / 300
    assert hit > 0.3, hit
    calm = sum(derived(i)["combat"][0] == "none" for i in done) / len(done)
    print(f"1000 ideas, no rule broken, every value drawn; {calm:.0%} without combat, what is wanted comes {hit:.0%} of the time")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("what", choices=["new", "brief", "axes", "selftest"])
    p.add_argument("id", nargs="?")
    p.add_argument("--seed", type=int, default=1)
    p.add_argument("--count", type=int, default=1)
    for option in ("lock", "want", "not", "again"):
        p.add_argument(f"--{option}", action="append", default=[], dest="exclude" if option == "not" else option)
    a = p.parse_args()
    if a.what == "selftest":
        return selftest()
    if a.what == "axes":
        for axis in ORDER:
            print(f"{axis:13} {', '.join(AXES[axis])}")
        return
    locked, wanted, excluded = {k: v[0] for k, v in pairs(a.lock).items()}, pairs(a.want), pairs(a.exclude)
    try:
        if a.what == "new":
            families = catalog.load()
            for seed in range(a.seed, a.seed + a.count):
                tell(seed, *draw(seed, locked, wanted, excluded, a.again), wanted, families, a.again)
            return
        folder = catalog.FAMILIES / a.id
        if folder.exists():
            raise SystemExit(f"A-C05  there is a family {a.id} already")
        folder.mkdir(parents=True)
        (folder / "brief.json").write_text(json.dumps(brief(a.id, a.seed, draw(a.seed, locked, wanted, excluded, a.again)[0]), indent=2) + "\n")
        print(folder / "brief.json")
    except Conflict as e:
        print(f"CONFLICT {e}\n  ways out: " + " | ".join(e.ways))
        sys.exit(1)


if __name__ == "__main__":
    main()
