"""One continuous drawing can cross the same target more than once."""
from dataclasses import dataclass, replace
from math import isfinite
import re


@dataclass(frozen=True)
class Span:
    name: str
    start: float
    end: float
    contact: float = None
    weight: float = 1
    sound: str = None
    cue: str = None
    hand: str = "main"
    swing: str = None

    @property
    def mark(self):
        return (self.start+self.end)/2 if self.contact is None else self.contact

    def fields(self):
        row = dict(at=(self.start, self.end))
        if self.contact is not None:
            row["contact"] = self.contact
        if self.swing:
            row["swing"] = self.swing
        if self.sound:
            row["sound"] = self.sound
        if self.cue:
            row["cue"] = self.cue
        return row


def passes(live, blows=()):
    """Accept the original single interval and the paired weapons' five-column rows."""
    if blows:
        return tuple(Span(name, a, b, weight=w, hand=hand) for name, hand, a, b, w in blows)
    if len(live) == 2 and isinstance(live[0], (int, float)):
        return (Span("cut", *live),)
    rows = []
    for i, row in enumerate(live, 1):
        span = row if isinstance(row, Span) else Span(f"hit{i}", *row)
        if span.contact is None:
            span = replace(span, contact=span.mark)
        rows.append(span)
    return tuple(rows)


def check(spans, end):
    if not spans:
        raise ValueError("give at least one live span")
    names = set()
    for span in spans:
        if not re.fullmatch("[a-z][a-z0-9_]{0,31}", span.name) or span.name in names:
            raise ValueError(f"invalid or duplicate blow name {span.name}")
        names.add(span.name)
        if not 0 <= span.start < span.end <= end:
            raise ValueError(f"{span.name}: live interval must fit the node")
        if not span.start <= span.mark <= span.end:
            raise ValueError(f"{span.name}: contact outside live span")
        if not isfinite(span.weight) or span.weight <= 0:
            raise ValueError(f"{span.name}: expected positive weight")
        if span.hand not in ("main", "off"):
            raise ValueError(f"{span.name}: expected main or off")


def shares(rows, end):
    check(rows, end)
    total = sum(row.weight for row in rows)
    if not isfinite(total):
        raise ValueError("total blow weight must be finite")
    for row in rows:
        yield row, 1 if len(rows) == 1 else row.weight/total
