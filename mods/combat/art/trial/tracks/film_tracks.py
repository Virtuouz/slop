"""Print a BossShots script after staging tracks.py."""
from pathlib import Path
import runpy

daggers = Path(__file__).resolve().parents[1]/"daggers/film_daggers.py"
stand = runpy.run_path(str(daggers))
stand["TRIAL"]["tracks"] = (72, 6, [5, 29], [])
script = stand["shots"](views=("shoulder",), takes=("tracks",))
for line in script.splitlines():
    tick, command = line.split(" ", 1)
    # Wait for the sketch resources to finish loading on a busy film stand.
    if int(tick) >= 112:
        tick = int(tick)+300
    if command.startswith("follow "):
        command = "view .65 -58.6 -2.15 .65 -59 .5;"
    elif command.startswith("film "):
        command = "film tracks 72 clip;"
    elif command.startswith("gui "):
        command = "gui 1 1280 720;"
    print(tick, command)
