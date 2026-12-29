# Drawing moves

A drawing is a glTF. The compiler turns it into the two files the game reads: the clip for the picture and the blade path that server, picture and trail share. [combat-engine.md](../../../docs/combat-engine.md) says how they are used.

| Folder | Compiled by | To |
|---|---|---|
| `clips/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileClips` | `src/main/resources` |
| `test/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileTestClips` | `src/gametest/resources` |

Commit the results too. A test fails if they don't fit the drawing.

## By script

`bake.py` has curves, turns, arms, legs that stand on the ground, and the writer. It needs only Python 3. `test/cross.py` is a small example, `clips/sword.py` the sword's whole phrase with feet that stand and an own view: `python3 mods/combat/art/test/cross.py` writes its glTF. Kinds that share a blow share its curves in the script; each kind still gets a clip of its own, as length and beat differ.

## With any other program

Bake it down to this:

- glTF 2.0, one buffer inside the file, linear keys, at most 4 MiB. Time begins at 0, 20 ticks are a second.
- Nodes without children, scale or a rest turn. +X is the player's left, +Y up, +Z forward.
- One animation for the body. Each of these nodes turns: `hips`, `chest`, `head`, and with `_r` and `_l`: `arm`, `elbow`, `leg`, `knee`, `blade`. Leave `blade_l` out for a single weapon. Turns are in the body's space, but elbows and knees bend about X from the part above them. Limbs hang down at rest.
- `hips` also moves, in units of 16 of the model's pixels above the ground.
- A blade points along -Z, with its flat side to X, and has its keys when hips, chest and arm have theirs. Where its fist is follows from the arm.
- Optional: a second animation called `own` for the own view, with `hand_r`, `hand_l`, `elbow_r`, `elbow_l`. Hands are the closed fists in blocks from the eye, and turn with the blade along +Z. An elbow's place says where the arm comes from. It is a wish: the closed fist holds a weapon within 28° of square to the forearm, and the game turns the forearm if a drawing asks for more. Keep the wish close to that, or the arm swings about by itself.
- Outside, the game puts fists and weapons on the blade path. If one is out of the arm's reach, the shoulders and then the hips go after it. A drawing that needs this by more than 6 pixels fails a test, with its node and tick.
- A node called `track_<name>` with a place and a turn becomes a path of its own: a thrown weapon, a claw, a tail. Along +Z, in blocks from the feet. A file may have only these, for a creature.

What isn't right is refused with the reason.
