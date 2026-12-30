"""Three ways to strike from a jump. The wheel was chosen and is in the table; the other two
stay as drawings.

python3 -B mods/combat/art/trial/hammer/strips.py air build/review/903-air.png"""
PROPOSALS = {
    "A the anchor": ("air_anchor.py", [2.5, 5, 7, 9.5, 11, 13.5, 16],
                     "the head is thrown down ahead from the top of the jump and strikes first; "
                     "the fighter streams out behind it like a flag and is pulled down after."),
    "B the wheel": ("air_wheel.py", [2.5, 4.5, 6.5, 8, 10.5, 13, 15.5],
                    "one flat turn in the air leaning back against the head, landing as a sweep "
                    "at knee height that carries on round."),
    "C the hoist": ("air_hoist.py", [2.5, 4, 5.5, 7, 9, 11, 13],
                    "the head swings under and up and carries the fighter higher, hung beneath "
                    "it; it strikes going up and falls back into the carry.",
                    dict(zoom=.36, drop=30)),  # it goes higher than the tall frame
}
