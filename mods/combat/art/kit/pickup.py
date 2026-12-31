"""Static entry offsets of a selected table route, before any runtime choices."""


def pickups(spec, cells, chain):
    rows = list(spec["steps"])
    previous = None
    for name in chain:
        row, column = name.split()
        node = ("heavy" if row == "heavy" else f"s{rows.index(row)+1}")+"_"+column
        entry = spec.get("entries", {}).get((previous, node), 0)
        if previous is None and node == "s1_still" and spec.get("heavy"):
            entry = spec.get("tap", 0)
        if isinstance(entry, str):
            origin = " ".join(cells[row, column][0])
            entry = 0 if entry == "catch" else spec["marks"][origin][entry]
        yield node, entry
        previous = node
