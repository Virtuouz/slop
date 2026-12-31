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
import kit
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


def fragments(move, art, motion=None):
    """motion.reverse: a pair's mirrored cell, in which the blows change hands with the drawing."""
    end = move.keys[-1].tick
    step = [row[:4] for row in art["root"]]
    kind = move.kind
    radius = kind.radius if kind else .01
    channels = "damage stagger push exhaustion proc resource wear".split()
    swing = 12.5
    budget = dict.fromkeys(channels, 1)
    if kind and kind.pair:
        # Pay for the whole drawing once, however many times the blades cross.
        # Profile.Budget reads factors up to ten. Keep the whole preview clock.
        budget["damage"] = min(10, end/swing)
    blows, strokes = [], {}
    for row, part in kit.spans.shares(move.spans, end):
        name, hand = row.name, row.hand
        if motion and motion.reverse and kind and kind.pair:
            hand = "off" if hand == "main" else "main"
        blows.append(dict(id=name, **row.fields(), track=hand, edge="blade", radius=radius,
                          damage=budget["damage"]*part, stagger=part))
        prefix = "" if hand == "main" else "off_"
        strokes[name] = dict(hand=hand, surface=prefix+"edge", solid=prefix+"blade",
                             share=dict.fromkeys(channels, part))
    node = dict(ticks=end, clip=ID, step=step, blows=blows)
    if motion and motion.ballistic is not None:
        if motion.lift or motion.travel or motion.inherit_speed:
            raise ValueError("ballistic replaces keyed flight and speed inheritance")
        node["ballistic"] = motion.ballistic
        launch = motion.ballistic["launch"][0]
        approach = [row for row in step if row[0] <= launch]
        node["step"] = approach if any(row[1] or row[3] for row in approach) else []
    if motion and (motion.travel or motion.lift or motion.route):
        lift = motion.lift or tuple((t, y) for t, y, _ in motion.travel)
        if motion.route:
            lift = [(t, y) for t, _, y, _ in step]
        up = [i for i, (_, y) in enumerate(lift) if y]
        if up:
            node["lift"] = lift[max(0, up[0]-1):up[-1]+2]
            if motion.ease_lift:
                node["ease_lift"] = True
            if motion.cross_edges:
                node["cross_edges"] = True
            for key in step:
                key[2] = 0
    if motion and motion.fall_bonus is not None:
        node["fall_bonus"] = motion.fall_bonus
    if motion and motion.knockout != 4:
        node["knockout"] = motion.knockout
    if motion and motion.inherit_speed:
        node["inherit_speed"] = True
    if move.impact is not None:
        node["impact"] = move.impact
    graph = dict(clock=dict(swing=swing), ways=[dict(to="cut")],
                 edges=dict(blade=(kind.sections if kind else SECTIONS)["edge"]),
                 nodes=dict(cut=node))
    binding = dict(stance="slop_combat:sword", rig="sketch:player", main="slop_combat:straight_sword",
                   manifest=ID, required=[ID], responses={}, milestones=[])
    if kind:
        binding["main"] = "sketch:"+kind.name
        if kind.pair:
            binding["off"] = "sketch:"+kind.name
    movement = dict(support=ID, carry=0, trim=0, air_turn=0, brake=0)
    # Leaving early keeps the rest of the clip as the window for a late press.
    leave = end if move.leave is None else move.leave
    link = dict(on="light", open=min(move.window[1], leave), yield_at=leave, late=ceil(end-leave),
                target=dict(graph=ID, node="cut", entry="catch"))
    rule = dict(motion=movement, exits=[link], roll=[], budget=budget, blows=strokes)
    if move.buffer is not None:
        rule["buffer"] = move.buffer
    profile = dict(version=2, rules=dict(binding=binding, nodes=dict(cut=rule)))
    if move.weapon:
        move.weapon.fragments(graph, profile)
    return graph, profile


def export(folder, move, motion):
    notes = []
    gltf = draw(move, motion, notes=notes)
    (folder/"reach.txt").write_text("\n".join(notes))
    graph, profile = fragments(move, gltf["extras"]["slop_support"], motion)
    # What only the rehearsal's picture needs goes beside the drawing, not into it.
    shield = gltf["extras"].pop("slop_shield", None)
    notes = [f"shield {' '.join(f'{v:.5f}' for v in row)}" for row in shield or ()]
    if move.quiet:
        notes.append("quiet")
    (folder/"picture.txt").write_text("\n".join(notes)+"\n")
    write(folder/"source/sketch/cut.gltf", gltf)
    bundle(folder, graph, profile, kind=move.kind)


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
           kind=None, animation=None, drawing=None, rows=None, balance=False):
    """One light graph. With strong and rules a heavy graph beside it, which the moveset
    names for the held press. Both share the manifest and the bakes. kind: the weapon, if
    it is not the straight sword. Its calibration goes into the pack, and a pair can match the moveset in each hand."""
    java("ClipCompiler", folder/"source", folder)
    data, assets = folder/DATA, folder/ASSETS
    (assets/"support").mkdir()
    binding = profile["rules"]["binding"]
    study = None
    if not kind and binding["main"].startswith("sketch:"):
        from kit.hammer import WEAPONS
        study = WEAPONS[binding["main"]]
    if animation is None:
        animation = binding["stance"]
        if study and drawing is None:
            drawing = study.animation()
    # The armed treatment is the stock stance: the fist up, as with a second grip.
    if balance and not kind and not study and kit.OFF_STYLE != "armed":
        # Animations selects by moveset ID. Both graphs must bind the same exact bytes.
        drawing = json.loads((RES/"assets/slop_combat/slop_combat/animation/sword.json").read_bytes())
        # The sword arm is presented too: the fist further out and ahead, which lifts the
        # upper arm off the ribs and opens the elbow. Pixels right, up and ahead.
        drawing["ready"]["hand"] = [8.4, 13.6, 4.5]
        drawing["fight"]["hand"] = [7.6, 16.6, 5.8]
        for pose in ("ready", "fight", "sprint", "block", "perfect"):
            drawing[pose]["empty_arm"] = (kit.loose_tuple(kit.off_rest())
                                          if kit.OFF_STYLE in kit.HANGING else kit.off_rest())
            if kit.OFF_STYLE == "firm" and pose == "sprint":
                # A runner's arm: the upper arm a little back, the forearm carried ahead.
                drawing[pose]["empty_arm"] = kit.OFF_RUN
            if kit.OFF_STYLE == "balance":
                drawing[pose]["empty_swing"] = [3, 10, 18]
        animation = ID
    stance = stage_stance(folder, binding, animation, drawing, rows)
    if rules is not None:
        rules["rules"]["binding"]["stance"] = binding["stance"]
    bakes = {}
    # Declare bridges for late presses and offset entries.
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
        # A stroke can play only part of a longer drawing.
        ticks = json.loads((data/f"path/{name}.json").read_text())["tracks"]["main"][-1][0]
        bakes[key] = dict(clip=key, sha256=sha256(clip).hexdigest(), ticks=ticks,
                          sockets={hand: binding[hand] for hand in ("main", "off")
                                   if hand in binding},
                          bridges=[entry for entry, tick in json.loads(support)["art"]["entries"].items()
                                   if late or tick])
        digest.update(clip+support)
    manifest = dict(revision=digest.hexdigest()[:16], rig=binding["rig"], stance=animation,
                    stance_sha256=sha256(stance).hexdigest(), support=bakes)
    style = json.loads((RES/"data/slop_combat/slop_combat/moveset/sword.json").read_text())
    style["moves"] = dict(light=ID, heavy=HEAVY) if strong else dict(light=ID)
    style.pop("ability", None)
    weapon = dict(items="minecraft:iron_sword", moveset=ID, priority=1000)
    files = [("graph", graph), ("profile", profile), ("manifest", manifest),
             ("moveset", style), ("weapon", weapon)]
    if kind:
        sections = dict(kind.sections)
        if kind.pair:
            # Each hand's blows name their own sections, on their own track.
            sections |= {"off_"+name: line for name, line in kind.sections.items()}
            hand = dict(moveset=kind.moveset) if kind.moveset else dict(items="minecraft:iron_sword")
            attack = dict(shape=dict(type="arc", reach=2, angle=90), hit_at=.3, duration=1,
                          damage=1)
            # One weapon alone keeps its stock moves. Only the pair is the trial.
            files[3:] = [("dual", dict(main=hand, off=hand, priority=1000, moves=style["moves"],
                                       light=[dict(hand="main", attack=attack),
                                              dict(hand="off", attack=attack)],
                                       heavy=attack))]
        calibration = dict(min=kind.base, base=kind.base, max=kind.base, sections=sections)
        (data/"calibration").mkdir()
        (data/f"calibration/{kind.name}.json").write_text(json.dumps(calibration, indent=2)+"\n")
    for part, value in files:
        path = data/part/"cut.json"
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
    marks = [s.mark for s in move.spans]
    job = dict(main=move.weapon.item if move.weapon else "minecraft:iron_sword", presses=[0], hits=marks,
               length=move.keys[-1].tick, datapack="sketch", resourcepack="sketch")
    script = combat.script([("sketch", job)], combat.QUICK, 10)
    lines = []
    for line in script.split(";"):
        if " film " in line:
            tick, _, take, _ = line.split()
            for i, mark in enumerate(marks):
                when = int(tick)+combat.LEAD+round(mark)
                # Bracket each mark. Input and presentation need not share a tick.
                for delay in (0, 2, 4):
                    suffix = f"_{i}" if len(marks) > 1 else ""
                    lines.append(f"{when+delay} shot sketch_{take.split('/')[-1]}{suffix}_{delay}")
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
