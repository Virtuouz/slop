"""Two light taps, resampling movement on each return."""
dash = .8
first = dict(still="dash.py still", forward="carry", back="carry", left="carry",
             right="mirror one left", sprint="dash.py forward", rising="spin.py",
             falling="hop.py", landed="fallback one still", crouch="sweep.py",
             roll="fallback one forward")
steps = {
    "one": first,
    "two": {c: "fallback one "+c for c in first} | dict(still="sweep.py", forward="carry"),
}
