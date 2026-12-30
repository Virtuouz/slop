"""A self-contained trial in the film stand's disposable world."""
from hashlib import sha256
import json
from math import ceil
import os
import re
import shlex
import shutil
import subprocess
import sys

from bake import write
from kit import MOD, RES, ROOT, SECTIONS, draw

ID = "sketch:cut"
HEAVY = "sketch:heavy"
DATA = "data/sketch/slop_combat"
ASSETS = "assets/sketch/slop_combat"
CLASSPATH = MOD/"build/sketch.classpath"


def prepare(helper):
    if not CLASSPATH.exists():
        command = os.environ.get("SLOP_GRADLE", "./gradlew").replace("{tree}", ROOT.name)
        gradle = [sys.executable, helper, "gradle"] if helper else shlex.split(command)
        subprocess.run([*gradle, ":mods:combat:prepareSketch"], cwd=ROOT, check=True)


def java(tool, *args):
    result = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", CLASSPATH.read_text(),
                             "io.github.virtuouz.slop.combat.impl.clip."+tool, *args],
                            capture_output=True, text=True)
    if result.returncode:
        cause = result.stderr.splitlines()
        message = next((s for s in cause if "Exception" in s or "Error" in s), result.stderr)
        message = message.split(".gltf: ")[-1].split("Exception: ")[-1].split(" missed input:")[0]
        raise ValueError(message.replace("drifts at", "foot slides at tick")
                         .replace("lifts at", "foot lifts at tick")
                         .replace("grip out of reach at", "grip impossible at tick"))


def fragments(move, art):
    end = move.keys[-1].tick
    step = [row[:4] for row in art["root"]]
    blow = dict(id="cut", at=move.live, track="main", edge="blade", radius=.01, damage=1, stagger=1)
    node = dict(ticks=end, clip=ID, step=step, blows=[blow])
    if move.impact is not None:
        node["impact"] = move.impact
    graph = dict(clock=dict(swing=12.5), ways=[dict(to="cut")],
                 edges=dict(blade=SECTIONS["edge"]), nodes=dict(cut=node))
    binding = dict(stance="slop_combat:sword", rig="sketch:player", main="slop_combat:straight_sword",
                   manifest=ID, required=[ID], responses={}, milestones=[])
    budget = dict.fromkeys("damage stagger push exhaustion proc resource wear".split(), 1)
    stroke = dict(hand="main", surface="edge", solid="blade", share=budget)
    motion = dict(support=ID, carry=0, trim=0, air_turn=0, brake=0)
    # Leaving early keeps the rest of the clip as the window for a late press.
    leave = end if move.leave is None else move.leave
    link = dict(on="light", open=move.live[1], yield_at=leave, late=min(40, ceil(end-leave)),
                target=dict(graph=ID, node="cut", entry="catch"))
    rule = dict(motion=motion, exits=[link], roll=[], budget=budget, blows=dict(cut=stroke))
    profile = dict(version=2, rules=dict(binding=binding, nodes=dict(cut=rule)))
    if move.weapon:
        move.weapon.fragments(graph, profile)
    return graph, profile


def export(folder, move, motion):
    gltf = draw(move, motion)
    graph, profile = fragments(move, gltf["extras"]["slop_support"])
    # What only the rehearsal's picture needs goes beside the drawing, not into it.
    shield = gltf["extras"].pop("slop_shield", None)
    notes = [f"shield {' '.join(f'{v:.5f}' for v in row)}" for row in shield or ()]
    if move.quiet:
        notes.append("quiet")
    (folder/"picture.txt").write_text("\n".join(notes)+"\n")
    write(folder/"source/sketch/cut.gltf", gltf)
    bundle(folder, graph, profile)


def stage_stance(folder, binding, animation, drawing, rows):
    """Return the exact animation bytes for both hashes."""
    namespace, name = animation.split(":")
    if (not re.fullmatch(r"[a-z0-9_.-]+", namespace) or namespace in (".", "..")
            or any(not re.fullmatch(r"[a-z0-9_.-]+", part) or part in (".", "..")
                   for part in name.split("/"))):
        raise ValueError("invalid stance animation ID")
    relative = f"assets/{namespace}/slop_combat/animation/{name}.json"
    stance = (RES/relative).read_bytes() if drawing is None else json.dumps(
        drawing, indent=2, allow_nan=False).encode()
    if rows is not None:
        section = json.loads(stance)
        if "off" in binding:
            section = section["pair"]
        poses = section["locomotion"]["poses"]
        if not rows or rows[-1].get("when") or any(row["pose"] not in poses for row in rows):
            raise ValueError("stance needs all named poses and a default")
        binding["stance"] = dict(animation=animation, rows=rows)
    else:
        binding["stance"] = animation
    if drawing is not None:
        path = folder/relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(stance)
    return stance


def bundle(folder, graph, profile, strong=None, rules=None, *,
           animation=None, drawing=None, rows=None):
    """One light graph. With strong and rules a heavy graph beside it, which the moveset
    names for the held press. Both share the manifest and the bakes."""
    java("ClipCompiler", folder/"source", folder)
    data, assets = folder/DATA, folder/ASSETS
    (assets/"support").mkdir()
    binding = profile["rules"]["binding"]
    study = None
    if binding["main"].startswith("sketch:"):
        from kit.hammer import WEAPONS
        study = WEAPONS[binding["main"]]
    if animation is None:
        animation = binding["stance"]
        if study and drawing is None:
            drawing = study.animation()
    stance = stage_stance(folder, binding, animation, drawing, rows)
    if rules is not None:
        rules["rules"]["binding"]["stance"] = binding["stance"]
    bakes = {}
    # Every drawing starts in the ready stance, so a late press may pick it up from rest.
    both = [profile]+[rules]*bool(rules)
    late = any(e["late"] for p in both for rule in p["rules"]["nodes"].values()
               for e in rule["exits"])
    digest = sha256(stance+json.dumps([profile, graph, rules, strong]).encode())
    for node in [*graph["nodes"].values(), *(strong["nodes"].values() if strong else ())]:
        key = node["clip"]
        if key in bakes:
            continue
        name = key.split(":")[1]
        clip = (assets/f"clip/{name}.clip").read_bytes()
        support = (data/f"support/{name}.json").read_bytes()
        (assets/f"support/{name}.json").write_bytes(support)
        bakes[key] = dict(clip=key, sha256=sha256(clip).hexdigest(), ticks=node["ticks"],
                          sockets=dict(main=binding["main"]),
                          bridges=[entry for entry, tick in json.loads(support)["art"]["entries"].items()
                                   if late or tick])
        digest.update(clip+support)
    manifest = dict(revision=digest.hexdigest()[:16], rig=binding["rig"], stance=animation,
                    stance_sha256=sha256(stance).hexdigest(), support=bakes)
    style = json.loads((RES/"data/slop_combat/slop_combat/moveset/sword.json").read_text())
    style["moves"] = dict(light=ID, heavy=HEAVY) if strong else dict(light=ID)
    style.pop("ability", None)
    weapon = dict(items="minecraft:iron_sword", moveset=ID, priority=1000)
    for kind, value in (("graph", graph), ("profile", profile), ("manifest", manifest),
                        ("moveset", style), ("weapon", weapon)):
        path = data/kind/"cut.json"
        path.parent.mkdir()
        path.write_text(json.dumps(value, indent=2)+"\n")
    for kind, value in (("graph", strong), ("profile", rules)):
        if value:
            (data/kind/"heavy.json").write_text(json.dumps(value, indent=2)+"\n")
    if study:
        study.pack(folder)


def play(folder, move, helper):
    sys.path.insert(0, str(ROOT/"testbed/film"))
    import combat

    run = ROOT/"testbed/run/shots"
    job = dict(main="minecraft:iron_sword", presses=[0], hits=[sum(move.live)/2],
               length=move.keys[-1].tick, datapack="sketch", resourcepack="sketch")
    script = combat.script([("sketch", job)], combat.QUICK, 10)
    lines = []
    for line in script.split(";"):
        if " film " in line:
            tick, _, take, _ = line.split()
            when = int(tick)+combat.LEAD+round(sum(move.live)/2)
            # Bracket the requested pose. Input and presentation need not share a tick.
            for delay in (0, 2, 4):
                lines.append(f"{when+delay} shot sketch_{take.split('/')[-1]}_{delay}")
            continue
        lines.append(line)
    shots = folder/"play.shots"
    shots.write_text(";".join(sorted(lines, key=lambda s: int(s.split()[0]))))
    staged = []
    try:
        for kind, target, version in (("data", "datapacks", 48), ("assets", "resourcepacks", 34)):
            pack = run/target/"sketch"
            pack.mkdir(parents=True)
            staged.append(pack)
            (pack/"pack.mcmeta").write_text(json.dumps(
                dict(pack=dict(pack_format=version, description="Combat sketch"))))
            shutil.copytree(folder/kind, pack/kind)
        if helper:
            subprocess.run([sys.executable, helper, "film", shots], cwd=ROOT, check=True)
        else:
            subprocess.run(["./gradlew", ":testbed:runBossShots", f"-Pshots=@{shots}"],
                           cwd=ROOT, check=True)
    finally:
        for pack in staged:
            shutil.rmtree(pack)
