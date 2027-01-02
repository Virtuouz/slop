"""Print a BossShots rehearsal or check the resulting server and picture records."""
from collections import defaultdict
import json
from math import isclose
from pathlib import Path
import subprocess
import sys

SIDE = "follow -6.7 1.8 1.28 0 1.6 1.28"
# Second tap relative to first. Leave AI on so knockback can move the target.
TAKES = {
    "side": (SIDE, 15),
    "rear": ("follow -4.2 3.6 -4.5 0 1.9 .45", 27),
    "eye": ("view own", 8),
    "third": ("view own", 8),
    "single": (SIDE, None),
    "pair": (SIDE, 15),
    "edge": (SIDE, 15),
    "early": (SIDE, 4),
    "late": (SIDE, 28),
    "vault": (SIDE, None),
}


def script():
    commands = []

    def put(t, line):
        commands.append((t, line))

    put(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    for t, line in enumerate([
            "packs file/sketch", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
            "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
            "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
            'config slop_mob_affixes {"enabled":false}', "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0 -60 0 0 0",
            "fill -16 -61 -12 16 -61 32 polished_andesite", "pack sketch on"], 1):
        put(t, line)
    t = 260
    attrs = dict(max_health=1000, knockback_resistance=0, movement_speed=0, follow_range=0,
                 attack_damage=0)
    values = ",".join(f'{{id:"minecraft:generic.{k}",base:{v}.0d}}' for k, v in attrs.items())
    husk = ('{Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:1000f,'
            'attributes:['+values+'],ArmorItems:[{},{},{},{id:"minecraft:stone_button"}]}')
    for name, (camera, tap) in TAKES.items():
        put(t, "tick rate 20")
        put(t+1, "tp @e[type=!player] 0 -60 -40")
        put(t+2, "kill @e[type=!player]")
        put(t+3, "item replace entity @a weapon.mainhand with air")
        put(t+4, "tp @a 0.0 -60 0.0 0 0")
        put(t+10, "item replace entity @a weapon.mainhand with minecraft:mace")
        gap = {"edge": 3.45, "vault": 8.0}.get(name, 2.99)
        for x in (-.34, .34) if name == "pair" else (0.0,):
            put(t+11, f"summon husk {x} -60 {gap} {husk}")
        put(t+12, "hud on" if name in ("eye", "third") else "hud off")
        put(t+13, camera)
        if name == "third":
            put(t+14, "press key.togglePerspective 0")
        put(t+33, "tick rate 8")
        t += 37
        put(t, f"film main/{name} 102 clip")
        if name == "vault":
            put(t+2, "press key.forward 7")
            put(t+2, "press key.sprint 7")
            put(t+5, "press key.jump 1")
        put(t+8, "press key.attack 0")
        if tap is not None:
            put(t+8+tap, "press key.attack 0")
        t += 104
    put(t, "tick rate 20")
    put(t+2, "kill @e[type=!player]")
    put(t+4, "pack sketch off")
    put(t+70, "time set 5000")
    print(";\n".join(f"{tick} {cmd}" for tick, cmd in sorted(commands, key=lambda c: c[0])))


def check(folder):
    for name in TAKES:
        rows = [json.loads(s) for s in (folder/name/"trace.jsonl").read_text().splitlines()]
        assert sum(r.get("pictures", 0) for r in rows) == 306, name
        stop = name in ("late", "single")
        visits = list(dict.fromkeys(r["node"] for r in rows if "node" in r))
        if name == "vault":
            assert visits == ["vault"], visits
            continue
        assert visits == (["main"] if stop else ["main", "main_slam"]), (name, visits)
        ticks = [json.loads(s) for s in (folder/name/"ticks.jsonl").read_text().splitlines()]
        server = [r for r in ticks if r["side"] == "server" and "age" in r]
        origin = server[0]["tick"]-server[0]["age"]
        marks = {}
        for row in server:
            offset = row["tick"]-row["age"]-origin
            expected = 43/1.5 if row["node"] == "main_slam" else 0
            assert isclose(offset, expected, abs_tol=1e-6), (name, row)
            for span in row["spans"]:
                if not span["id"].startswith("haft_"):
                    marks[span["id"]] = offset+span["mark"]
        expected_marks = {"sweep": 12, "cross": 32}
        if not stop:
            expected_marks["slam"] = 62
        assert marks.keys() == expected_marks.keys(), (name, marks)
        for key, tick in expected_marks.items():
            assert isclose(marks[key], tick/1.5), (name, marks)
        assert server[-1]["tick"]-origin == (41 if stop else 55), name
        hits = defaultdict(list)
        for line in (folder/name/"events.jsonl").read_text().splitlines():
            event = json.loads(line)
            key = event["id"]
            if key["kind"] != "result" or event["sample"]["view"] != "server":
                continue
            detail = event["detail"]
            if detail["healthAfter"] >= detail["healthBefore"]:
                continue
            blow = key["blow"].removeprefix("haft_")
            t = event["sample"]["clip"]+(43 if blow == "slam" else 0)
            low, high = {"sweep": (11, 14), "cross": (31, 33.5), "slam": (61, 64)}[blow]
            assert low <= t <= high, (name, blow, t)
            hits[key["victim"]["uuid"]].append(blow)
            print(name, key["victim"]["uuid"][:6], blow, round(t, 3))
        assert sum(map(len, hits.values())) == sum("hurt" in r for r in rows), name
        assert len(hits) == (2 if name == "pair" else 1), name
        for sequence in hits.values():
            expected = ["sweep", "cross"] if stop else ["sweep", "cross", "slam"]
            if name == "edge":
                expected = ["slam"]
            assert sequence == expected, (name, sequence)


if __name__ == "__main__":
    if len(sys.argv) == 1:
        script()
    else:
        check(Path(sys.argv[1]))
