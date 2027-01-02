"""Print the hammer impact rehearsal, or measure a recorded run on the integrated server."""
from collections import defaultdict
from itertools import takewhile
import json
from math import dist
from pathlib import Path
from statistics import mean
import sys


def rehearse(joint=False, crowd=False):
    sys.path.insert(0, str(Path(__file__).resolve().parents[2]/"scythe/main"))
    from joint import put, reset, review, setup, steps, zombie

    setup()
    if joint:
        # First four five-distance series from the joint review at normal tick rate.
        review(True)
        steps[:] = [(t, command.replace("film joint/", "film impact/"))
                    for t, command in steps if t < 2253 and not command.startswith("tick rate")]
        put(2254, "pack sketch off")
        put(2330, "time set day")
        return
    put(11, "steady")
    put(258, "effect give @a resistance infinite 9 true")
    put(264, "hud off")
    put(259, "tag @a add target")
    t = 290
    takes = [("main", 3), ("special", 2), ("side_main", 1),
                        ("side_special", 1), ("m", 20), ("s", 20)]
    if crowd:
        # The two groups share the filmed camera, simulation rate and approach.
        takes = [("film", 5), ("crowd", 20), ("single", 20)]
    for move, count in takes:
        study = len(move) == 1 or move == "single"
        if move.startswith("side"):
            put(t-6, "view -8 -57 3 0 -59 3")
        put(t-5, "gui 1 "+("160 90" if study and crowd else "240 136" if study else "854 480"))
        put(t-3, "tick rate "+("20" if study else "6"))
        spin = crowd or move.endswith("special") or move == "s"
        length = 155 if spin else (96 if study else 109)
        put(t, f"film impact/{move} {length*count} clip")
        for n in range(count):
            reset(t)
            gap = 7.0 if move == "special" else (6.5 if spin else 3.)
            if study or crowd:
                gap = 6.80+.1*(n % 5) if spin else 2+.5*(n % 5)
            offsets = [0., -.78, .78] if move in ("special", "film", "crowd") else [0.]
            for i, x in enumerate(offsets):
                tag = "walker" if (study or crowd) and i == 0 else f"foe{i}"
                put(t+7, zombie(x, 9. if spin else 7.).replace("reach_foe", tag))
                if (study or crowd) and i == 0:
                    put(t+10, "hunt")
                put(t+(30 if spin or not study else 25),
                    f"tp @e[type=zombie,tag={tag}] {x} -60 {gap} 180 0")
            if spin:
                put(t+31, "press key.attack 10")
            else:
                put(t+33, "press key.forward 35")
                put(t+31, "press key.attack 0")
                put(t+35, "press key.attack 0")
            t += length
        t += 12
    put(t, "tick rate 20")
    put(t+2, "config slop_combat_client {}")
    put(t+4, "pack sketch off")
    put(t+80, "time set day")


def script():
    rehearse("--joint" in sys.argv, "--crowd" in sys.argv)
    from joint import steps
    print(";\n".join(f"{t} {cmd}" for t, cmd in sorted(steps, key=lambda row: row[0])))


def measure(folder, stats):
    def read(name):
        with (folder/(name+".jsonl")).open() as stream:
            yield from map(json.loads, stream)

    frames = defaultdict(list)
    for row in read("ticks"):
        if row["side"] == "server":
            for mob in row["mobs"]:
                frames[mob["id"]].append((row["tick"], mob))
    hits = [r for r in read("trace") if "hurt" in r]
    events = [e for e in read("events") if e["id"]["kind"] == "result"
              and e["sample"]["view"] == "server"
              and e["detail"]["healthBefore"] > e["detail"]["healthAfter"]]
    landed = defaultdict(set)
    for i, (hurt, event) in enumerate(zip(hits, events, strict=True)):
        t, mob = hurt["serverTick"], hurt["hurt"]
        blow = event["id"]["blow"]
        landed[blow].add(mob)
        end = next((h["serverTick"] for h in hits[i+1:] if h["hurt"] == mob), t+28)
        # Stop at the next hit or removal from the lane. Measure horizontal displacement
        # before the chase resumes, with at most twelve ticks for the impulse to decay.
        samples = [p for tick, p in frames[mob] if t <= tick < end and p["at"][2] > -20]
        paused = list(takewhile(lambda p: p["paused"], samples))
        peak = max(dist(p["at"][::2], hurt["at"][::2]) for p in samples[:12])
        stats[blow].append((event["detail"]["speed"], peak, len(paused)/20))
    caught = landed["lap1"]
    if folder.name in ("crowd", "film", "single"):
        caught = set().union(*(ids for name, ids in landed.items() if name.startswith("lap")))
    return len(landed["rise"] & caught), len(caught)


def report(folders):
    stats = defaultdict(list)
    retained = caught = 0
    for folder in folders:
        finished, reached = measure(folder, stats)
        retained += finished
        caught += reached
    print("blow hits blocks/s blocks seconds")
    for name, values in stats.items():
        print(name, len(values), *(round(mean(v), 3) for v in zip(*values)))
    if folder.name in ("s", "crowd", "film", "single"):
        print("retained", retained, "/", caught)
    else:
        print("heads", sum(len(stats[k]) for k in ("sweep", "cross", "slam")), "/ 60")


if __name__ == "__main__":
    if len(sys.argv) == 1 or sys.argv[1] in ("--joint", "--crowd"):
        script()
    elif (Path(sys.argv[1])/"crowd").exists():
        for take in ("film", "crowd", "single"):
            print(take)
            report([Path(sys.argv[1])/take])
    elif (Path(sys.argv[1])/"slam0").exists():
        report([Path(sys.argv[1])/f"slam{i}" for i in range(4)])
    else:
        for take in ("m", "s"):
            report([Path(sys.argv[1])/take])
