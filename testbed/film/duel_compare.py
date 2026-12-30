"""Compare the two-client reports by action, independent of local clocks."""
import csv
import sys
from collections import Counter


def events(record, column):
    value = record[column]
    return [] if value == "-" else [e.split("/") for e in value.split(",")]


def metrics(rows):
    server, red, blue = rows

    def moves(side):
        return Counter(tuple(e[:3]) for e in events(side, "moves") if len(e) == 4)

    extras = moves(red) - moves(server)
    repeats = sum(count for key, count in extras.items() if key in moves(server))
    cuts = extras.total() - repeats
    truth = Counter(map(tuple, events(server, "contacts")))
    phantom = sum((Counter(map(tuple, events(side, "contacts"))) - truth).total()
                  for side in (red, blue))
    estimates = Counter((a, blow) for a, _, blow in events(red, "sweep_estimates"))
    actual = Counter((a, blow) for _, a, blow, _, _ in events(server, "contacts"))
    spans = [side.get("server_span", "-") for side in rows]
    disagreement = "-"
    if server["case"] == "roll":
        disagreement = "?" if "-" in spans else str(sum(s != spans[0] for s in spans[1:]))
    return cuts, phantom, (estimates - actual).total(), red["mend_blocks"], disagreement, repeats


def read(path):
    with open(path) as source:
        data = csv.DictReader(source, delimiter="\t")
        for server in data:
            sides = server, next(data), next(data)
            assert [r["side"] for r in sides] == ["server", "Red", "Blue"]
            key = tuple(server[k] for k in ("row", "case", "rtt", "jitter", "loss"))
            yield key, metrics(sides)


if __name__ == "__main__":
    print("| Row | Case | RTT | Loss % | Wrong cuts | Phantom contacts | Extra sweeps | Mend (blocks) | Span disagreements | Repeats |")
    print("|---|---|---|---|---|---|---|---|---|---|")
    for (key, before), (other, after) in zip(*map(read, sys.argv[1:]), strict=True):
        assert key == other
        n, name, rtt, _, loss = key
        cells = [n, name, rtt, loss, *(f"{a} → {b}" for a, b in zip(before, after))]
        print("| " + " | ".join(cells) + " |")
