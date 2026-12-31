"""Disposable mace trial. Ground and air use the same wheel for comparison."""
from kit.table import COLUMNS

steps = {"one": {c: "fallback one still" for c in COLUMNS} | dict(
    still="wheel.py hop", rising="wheel.py drop", falling="fallback one rising")}
