"""Resolve cells before baking. A fallback borrows art, never its combo position."""
from dataclasses import replace
import json
from math import isfinite
import runpy
import shutil

from bake import write
import kit
from kit import CALIBRATION, MOD, RES, ROOT, draw
from kit.export import HEAVY, ID, bundle, fragments, java

COLUMNS = "roll rising falling landed crouch sprint back left right forward still".split()
DIRECTIONS = dict(left=(1, 0), right=(-1, 0), forward=(0, 1), back=(0, -1), sprint=(0, 1))


def table(source, steps, dash=.8, heavy=None):
    """The heavy row, if given, is one more row named heavy. Its cells are the heavy press's
    own answers by column, and it is not a step of the light chain."""
    if not isfinite(dash) or not steps:
        raise ValueError("give at least one step and a finite dash")
    if heavy is not None and "heavy" in steps:
        raise ValueError("heavy names the heavy row, give the step another name")
    steps = dict(steps) | ({} if heavy is None else dict(heavy=heavy))
    rows = list(steps)
    for key, row in steps.items():
        if not isinstance(key, str) or not key.isidentifier():
            raise ValueError(f"give row {key!r} a name such as one or two")
        if set(row)-set(COLUMNS):
            raise ValueError(f"{key} unknown columns {set(row)-set(COLUMNS)}")
    cells = {(r, c): steps[r].get(c) for r in rows for c in COLUMNS}
    lines, resolved, files, errors = [], {}, {}, []

    def resolve(cell, stack=()):
        if cell in stack:
            raise ValueError(f"cycle through {cell}")
        if cell in resolved:
            return resolved[cell]
        r, c = cell
        spec = cells.get(cell)
        if not isinstance(spec, str) or not spec.strip():
            raise ValueError(f"missing {r} {c}")
        op, *args = spec.split()
        if op in ("fallback", "mirror"):
            if len(args) != 2:
                raise ValueError(f"{op} needs row and column")
            original, move, motion = resolve(tuple(args), stack+(cell,))
            if op == "fallback":
                result = original, move, motion
            else:
                x, z = motion.step
                result = cell, move, replace(motion, reverse=not motion.reverse, step=(-x, z))
        elif op == "carry":
            if c not in DIRECTIONS or args:
                raise ValueError("carry needs a ground direction")
            _, move, motion = resolve((r, "still"), stack+(cell,))
            x, z = DIRECTIONS[c]
            # Release the drive foot during the dash. Preserve later pivots.
            plants = tuple(p for p in motion.plants if p[1] >= move.window[0])
            result = cell, move, replace(motion, step=(x*dash, z*dash), lean=motion.lean+6*z,
                                         bank=8*x, dash=True, plants=plants)
        else:
            path = source.parent/op
            if path not in files:
                files[path] = runpy.run_path(str(path))["move"]
            move = files[path]
            version = args[0] if args else next(iter(move.versions), None)
            if len(args) > 1 or version not in move.versions:
                raise ValueError(f"choose a version of {op} from {list(move.versions)}")
            result = cell, move, move.versions[version]
        resolved[cell] = result
        return result

    for cell, spec in cells.items():
        label = " ".join(cell)
        try:
            resolve(cell)
            op, *args = spec.split()
            if op == "carry":
                extra = " (outside old .5 to 1.5 study)" if not .5 <= dash <= 1.5 else ""
                lines.append(f"{label}  carried  {dash:g} blocks{extra}")
            elif op == "fallback":
                motion = resolved[cell][2]
                still = cell[1] in DIRECTIONS and not (any(motion.step) or motion.travel or motion.route or motion.orbit)
                extra = " (stationary)" if still else ""
                lines.append(f"{label}  fallback  {' '.join(args)}{extra}")
            else:
                lines.append(f"{label}  authored  {spec}")
        except (ValueError, KeyError, OSError) as error:
            lines.append(f"{label}  missing  {error}")
            errors.append(label)
    return lines, resolved, errors


def stock_roll(folder, source, graph, profile, rules):
    """Keep the shipped roll stroke when a trial replaces its pair's light graph."""
    data = RES/"data/slop_combat/slop_combat"
    stock = json.loads((data/f"profile/{source}.json").read_text())["rules"]
    target = stock["binding"]["responses"]["roll"]
    key = target["node"]
    move = json.loads((data/f"graph/{source}.json").read_text())
    graph["edges"].update(move["edges"])
    node = move["nodes"][key]
    drawing = node["clip"].split(":")[1]
    shutil.copyfile(MOD/f"art/clips/slop_combat/{drawing}.gltf",
                    folder/f"source/sketch/{drawing}.gltf")
    node["clip"] = "sketch:"+drawing
    rule = stock["nodes"][key]
    rule["motion"]["support"] = node["clip"]
    rule.pop("milestone", None)
    graph["ways"].append(dict(to=key))
    graph["nodes"][key] = node
    profile["rules"]["nodes"][key] = rule
    for companion in (profile, rules):
        if companion:
            companion["rules"]["binding"]["responses"]["roll"] = target | dict(graph=ID)


def compile_table(folder, rows, resolved, landing="landed", tap=0, responses=None,
                  entries=None, marks=None, balance=False, momentum=None, charge=None, drawing=None):
    entries = dict(entries or {})
    marks = dict(marks or {})
    if landing not in ("landed", "supported"):
        raise ValueError("landing is landed or supported")
    heavy = "heavy" in rows
    rows = [r for r in rows if r != "heavy"]

    def name(r, c):
        return f"heavy_{c}" if r == "heavy" else f"s{rows.index(r)+1}_{c}"

    def targets(row, air=False):
        for column in COLUMNS:
            # Opt in to a catch even after the four-tick landing window.
            when = [landing] if air and column == "landed" else [column]
            yield dict(when=[] if column == "still" else when,
                       target=dict(graph=HEAVY if row == "heavy" else ID,
                                   node=name(row, column), entry="catch"))

    # Shorten the standing opener on release. Links still pick up the whole drawing.
    tap = tap if heavy else 0
    origin, first, _ = resolved[rows[0], "still"]
    if not 0 <= tap <= first.window[0]:
        raise ValueError("Plan entry cannot skip the first standing cut")
    standing = name(*origin)
    # A mirrored reply has a drawing and strikes of its own, outside the ordinary press table.
    responses = dict(responses or {})
    dash = responses.get("perfect_dodge")
    extra = {}
    if isinstance(dash, dict):
        cell, _, source = dash["cell"].partition(" pass ")
        r, c = cell.split()
        side = dash["side"]
        if not source or side not in ("left", "right"):
            raise ValueError("a mirrored perfect dodge needs a pass source and a left or right side")
        other = "left" if side == "right" else "right"
        responses["perfect_dodge"] = dash["cell"]
        responses["perfect_dodge_"+side] = dash["cell"]
        other_cell = r, c+"_"+other
        _, move, motion = resolved[r, c]
        x, z = motion.step
        extra[other_cell] = other_cell, move, replace(motion, reverse=not motion.reverse, step=(-x, z))
        responses["perfect_dodge_"+other] = " ".join(other_cell)+" pass "+source
    graph = profile = strong = rules = None
    art = {}
    notes = []
    for i, row in enumerate(rows+["heavy"]*heavy):
        # A heavy ends its phrase: the next light begins the chain again.
        following = rows[0] if row == "heavy" else rows[(i+1) % len(rows)]
        for column in COLUMNS+[c for r, c in extra if r == row]:
            cell = row, column
            key = name(*cell)
            origin, move, motion = extra[cell] if cell in extra else resolved[cell]
            clip = name(*origin)
            if clip not in art:
                reach = []
                gltf = draw(move, motion, body_track=momentum is not None, notes=reach)
                notes.extend(f"{key} {line}" for line in reach)
                gltf["extras"].pop("slop_shield", None)
                if tap and clip == standing:
                    support = gltf["extras"]["slop_support"]
                    if any(any(row[1:4]) for row in support["root"] if row[0] <= tap):
                        notes.append(f"{key} tap at tick {tap:g} skips part of the standing step")
                    support["entries"]["tap"] = tap
                support = gltf["extras"]["slop_support"]
                for mark, tick in marks.pop(" ".join(origin), {}).items():
                    if mark in support["entries"] or not 0 <= tick < move.keys[-1].tick:
                        raise ValueError(f"invalid mark {clip} {mark}")
                    support["entries"][mark] = tick
                write(folder/f"source/sketch/{clip}.gltf", gltf)
                art[clip] = gltf["extras"]["slop_support"]
            single, companion = fragments(move, art[clip], motion)
            weapon = move.kind
            node = single["nodes"].pop("cut")
            rule = companion["rules"]["nodes"].pop("cut")
            if graph is None:
                graph, profile = single, companion
                graph["ways"] = [dict(to=name(rows[0], "still"))]
                profile["rules"]["openers"] = list(targets(rows[0]))
                if tap:
                    profile["rules"]["openers"][-1]["target"]["entry"] = "tap"
            elif row == "heavy" and strong is None:
                strong, rules = single, companion
                strong["ways"] = [dict(to=name("heavy", "still"))]
                rules["rules"]["openers"] = list(targets("heavy"))
            node["clip"] = rule["motion"]["support"] = "sketch:"+clip
            # A cell with one blow names it after itself, several keep their own names too.
            names = {b["id"]: key if len(node["blows"]) == 1 else f"{key}_{b['id']}"
                     for b in node["blows"]}
            for blow in node["blows"]:
                blow["id"] = names[blow["id"]]
            rule["blows"] = {names[k]: v for k, v in rule["blows"].items()}
            air = column in ("rising", "falling")
            link = rule["exits"][0]
            rule["exits"] = [link | target for target in targets(following, air)]
            if heavy:
                rule["exits"] += [link | dict(on="heavy") | target
                                  for target in targets("heavy", air)]
            for exit in rule["exits"]:
                target = exit["target"]
                route = key, target["node"]
                if route in entries:
                    target["entry"] = entries.pop(route)
            # Graph checks reachability before version 2 reads the ordered exits.
            # Its links stay inside one graph. The exits may cross to the other.
            mine = HEAVY if row == "heavy" else ID
            node["links"] = [dict(on=e["on"], to=e["target"]["node"]) for e in rule["exits"]
                             if e["target"]["graph"] == mine]
            if momentum:
                momentum(key, rule)
            (strong if row == "heavy" else graph)["nodes"][key] = node
            (rules if row == "heavy" else profile)["rules"]["nodes"][key] = rule
    if entries or marks:
        raise ValueError(f"unknown routes {list(entries)} or drawings {list(marks)}")
    (folder/"reach.txt").write_text("\n".join(notes))
    # responses = {"perfect_dodge": "one sprint"}: the cell a granted reply begins.
    for reply, cell in responses.items():
        if reply == "roll" and cell.startswith("stock "):
            stock_roll(folder, cell.split()[1], graph, profile, rules)
            continue
        perfect = reply in ("perfect_dodge", "perfect_dodge_left", "perfect_dodge_right")
        cell, _, source = cell.partition(" pass ")
        r, c = cell.split()
        if source:
            # Borrow the passing and facing rules, keeping the drawing's own step clock.
            data = RES/"data/slop_combat/slop_combat"
            stock = json.loads((data/f"profile/{source}.json").read_text())["rules"]
            key = stock["binding"]["responses"]["perfect_dodge" if perfect else reply]["node"]
            part = json.loads((data/f"graph/{source}.json").read_text())["nodes"][key]
            move = (strong if r == "heavy" else graph)["nodes"][name(r, c)]
            move.update({field: part[field] for field in ("pass", "face")})
            if isinstance(dash, dict) and perfect:
                move["pass"].update(side=other if (r, c) in extra else side, beside=dash["beside"])
                if (r, c) in extra:
                    (strong if r == "heavy" else graph)["ways"].append(dict(to=name(r, c)))
        target = dict(graph=HEAVY if r == "heavy" else ID, node=name(r, c), entry="catch")
        if reply == "roll" or perfect:
            destination = rules if r == "heavy" else profile
            node = destination["rules"]["nodes"][target["node"]]
            if reply == "roll":
                node["exits"] = []
            else:
                node["milestone"] = "perfect_dodge"
            if reply == "perfect_dodge":
                for part in (profile, rules):
                    if part:
                        part["rules"]["binding"]["milestones"].append(reply)
        for companion in (profile, rules):
            if companion:
                companion["rules"]["binding"]["responses"][reply] = target
    if heavy:
        for companion in (profile, rules):
            companion["rules"]["binding"]["required"] = [ID, HEAVY]
        if charge:
            charge(graph, profile["rules"], strong, rules["rules"])
        bundle(folder, graph, profile, strong, rules, kind=weapon, balance=balance, drawing=drawing)
    else:
        bundle(folder, graph, profile, kind=weapon, balance=balance, drawing=drawing)
    java("Preview", folder, "false", "", str(weapon.base if weapon else CALIBRATION["base"]))


def moveset(source):
    folder = ROOT/"build/sketch"/source.stem/"set"
    folder.mkdir(parents=True, exist_ok=True)
    report = folder/"report.txt"
    for kind in ("source", "assets", "data"):
        if (folder/kind).exists():
            shutil.rmtree(folder/kind)
    lines = []
    try:
        spec = runpy.run_path(str(source))
        # Before the move files are read: they ask the kit which arm to draw.
        kit.set_off(spec.get("off"))
        rows = spec["steps"]
        lines, resolved, errors = table(source, rows, spec.get("dash", .8), spec.get("heavy"))
        if errors:
            raise ValueError("unresolved cells "+", ".join(errors))
        compile_table(folder, list(rows)+["heavy"]*("heavy" in spec), resolved,
                      landing=spec.get("landing", "landed"), tap=spec.get("tap", 0),
                      responses=spec.get("responses"), entries=spec.get("entries"),
                      marks=spec.get("marks"), balance=spec.get("balance", False),
                      momentum=spec.get("momentum"), charge=spec.get("charge"))
    except Exception as error:
        for kind in ("assets", "data"):
            if (folder/kind).exists():
                shutil.rmtree(folder/kind)
        report.write_text("\n".join(lines+[f"Failed. {error}"])+"\n")
        raise
    for file in ("reach.txt", "overlaps.txt"):
        lines.extend((folder/file).read_text().splitlines())
    report.write_text("\n".join(lines+["Packed paths, supports and profile passed."])+"\n")
    print(report)
