"""Repeat the crossing step early enough to see the pickup."""
from kit.table import COLUMNS

steps = {"one": {c: "fallback one still" for c in COLUMNS} | {"still": "crossing.py"}}
chain = ["one still", "one still"]
