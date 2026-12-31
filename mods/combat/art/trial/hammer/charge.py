"""Hold the mace to circle, release for a scoop, a rising blow or the full orbit."""
from kit.table import COLUMNS


def row(name, drawing):
    return dict.fromkeys(COLUMNS, "fallback "+name+" still") | dict(still=drawing)


steps = dict(one=row("one", "scoop.py still"))
heavy = row("heavy", "charge_loop.py") | dict(left="scoop.py still", forward="launcher.py",
                                               right="orbit.py")


def charge(graph, profile, strong, rules):
    # Reuse table cells as release drawings. All directions start the same lap.
    loop = "heavy_still"
    levels = [(0, "heavy_left", 0, 5, 17), (20, "heavy_forward", .3, 7, 20.5),
              (40, "heavy_right", .6, 9, 23)]
    nodes = strong["nodes"]
    policy = rules["nodes"]
    keep = {loop, *(name for _, name, *_ in levels)}
    for name in set(nodes)-keep:
        del nodes[name], policy[name]
    rules["openers"] = rules["openers"][-1:]
    for rule in [*profile["nodes"].values(), *policy.values()]:
        rule["exits"] = [e for e in rule["exits"]
                         if e["on"] != "heavy" or e["target"]["node"] == loop]
    for name in keep:
        nodes[name]["links"] = []
    nodes[loop].update(blows=[], turn=[[0, 20, 36]],
                       links=[dict(on="heavy", to=name) for _, name, *_ in levels])
    policy[loop].update(blows={}, exits=[], roll=[dict(open=0, close=20)], charge=dict(
        walk=.72, levels=[dict(after=t, node=name, velocity=[v, 0, 0])
                          for t, name, v, *_ in levels]))
    for _, name, _, contact, end in levels:
        policy[name]["momentum"] = dict(decay=0, full=.6, curve=[
            [0, 0, 0], [contact, 14, 8], [end, 14+end-contact, 8+end-contact]])
