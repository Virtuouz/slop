"""Run with the path to <order>/film/waiting."""
from contextlib import redirect_stdout
with redirect_stdout(None):
    from waiting import names
from pathlib import Path
import sys, json
def check(directory):
    """Verify the rendered feet in both stationary holds, including the row lookup."""
    import math
    for name in sorted(names):
        path = directory / name / 'trace.jsonl'
        frames = {r['t']: r['body'] for r in map(json.loads, path.read_text().splitlines())
                  if 'right_sole0' in r.get('body', {})}
        def spread(t):
            body = frames[min(frames, key=lambda k: abs(k-t))]
            return math.dist(body['left_sole0'], body['right_sole0'])
        calm, combat = spread(1), spread(22)
        if len(frames) < 75 or not (calm > .33 and combat > calm + .1):
            raise ValueError(f'{name} waiting poses missing or indistinguishable ({calm}, {combat})')
        print(name, round(calm, 3), round(combat, 3))


check(Path(sys.argv[1]))
