"""Standing tap rehearsal. Lift through the crown, drive down, wait, lift again.

Stage this table instead of slice.py. The other columns borrow the standing drawings.
"""
from kit.table import COLUMNS


def row(name, drawing):
    return dict.fromkeys(COLUMNS, "fallback "+name+" still") | dict(still=drawing+" still")


steps = dict(lift=row("lift", "scoop.py"), drive=row("drive", "drop.py"))
marks = {"drive still": {"crown": 3}}
# Follow the head as it goes back over the shoulders. Keep time for the haul home.
lift = dict(decay=5, direction=[0, 0, -1], minimum=.12, curve=[
    [0, 0, 0], [2, 10, 10], [4, 16, 16], [5, 18, 18],
    [7, 21, 21], [9, 24, 24], [12.25, 30, 30], [17, 40, 40]])
drive = dict(decay=5, direction=[0, 0, -1], full=.38, curve=[
    [0, 0, 0], [3, 13, 6], [7, 19, 9], [9, 22, 11],
    [11, 26, 14], [12, 29, 17], [14.5, 36, 24], [19.5, 46, 34]])


def momentum(name, rule):
    lifting = name.startswith("s1_")
    rule["momentum"] = lift if lifting else drive
    if not lifting:
        for link in rule["exits"]:
            link["late"] = 36
    else:
        link = rule["exits"][-1]
        carried = link | dict(when=["momentum"], yield_at=7.75, late=30,
                              target=link["target"] | dict(entry="crown"))
        # Once the head has fallen, plant and start over.
        restart = carried | dict(when=[], target=link["target"] | dict(node="s1_still"))
        rule["exits"] = [carried, restart]
