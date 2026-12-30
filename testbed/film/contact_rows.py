"""Check a film fixture before grouping hits for display."""
from collections import Counter


def contact_rows(trace, expected):
    """Keep the full hurt rows in trace order. Expect one (victim id, frame time) pair per row.

    Trace has no blow IDs or miss events. An empty expectation checks only for absence of damage rows.
    """
    wanted = Counter(expected)
    found = Counter((row["hurt"], row["t"]) for row in trace.hurts)
    if found != wanted:
        raise ValueError(f"hurt rows (victim, t): missing {dict(wanted - found)}, unexpected {dict(found - wanted)}")
    return trace.hurts
