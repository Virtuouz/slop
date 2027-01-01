# Checking

A check finds faults. It never proves that a move is good.

## Run all of them, every time
```bash
python3 .agents/skills/combat-animation/scripts/gate.py <review folder>
```
It looks for `world.json` of every take below the folder, runs all checks, writes `GATE.txt` and cuts the first
1.2 seconds of every film at 30 pictures a second (`FFMPEG` names the program if it isn't on the path).
**No data, no takes or a crash count as failed.** Commit `GATE.txt` with the review.

| Check | Finds |
|---|---|
| `body` | patter, shuffling runs, squatting travel, a dead upper body, blows of the arm alone |
| `shake` | limbs that jump between samples |
| `tremble` | a held weapon that rocks |
| `pulse` | a body that stops at every drawn pose |

Each finding is fixed, or answered by take and tick in the README with a reason the move itself has ("he dives under
the swing here"). "The distance was too short" is no reason. Findings on approved takes exist, so look, don't
count. If a limit is wrong, correct the check and say so, don't step round it.

**Data:** every take, walks and runs included, exports `world.json`: a list of `{"tick", "tracks"}`, 4 samples a
tick, blocks, Z up, each track `[x, y, z, qw, qx, qy, qz]`, with at least hips, chest, head, both shoulders, elbows,
wrists, hips of the legs, knees, ankles, toes, and the tip of every weapon.

Not measured yet, so look for it: a weapon that passes through somebody who doesn't react, floaty jumps, stretched limbs, spins that stall, a guard too square or too
straight, a limp off hand, a pause without a blow, speed against the weapon's approved set.

## Look
1. The opening pictures, one by one. Would a person move like this?
2. The travel **between** the blows, at 30 pictures a second. Sheets of 5 or 6 a second hide it.
3. The whole film at real speed, over the shoulder, through the end and into the next start.
4. The worst three places of each check as neighbouring frames.
5. The film beside the last approved one: speed, size of poses, reach.

For a new weapon or a new kind of move also ask two fresh viewers who get only pictures and no explanation: what
happens, where is the weight, where does it hang, which moment is weakest?

## Report
Say what is weak before someone else does: the three weakest places, every unanswered finding, every change of speed
in numbers. Reading a number in your own notes that breaks a rule and sending the film anyway is the worst
mistake of all. It happened once.
