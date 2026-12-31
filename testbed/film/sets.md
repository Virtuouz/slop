# Empty combat sets

Use the BossShots commands in [sets.shots](sets.shots) in a disposable flat world.
A build places real blocks over existing terrain. Give each set empty space above ground.
Use integer coordinates for the block of air at the actor's feet. For example,
`filmset arena 0 80 0` puts the centre at (0.5, 80, 0.5). Move the player nearby
before building so the chunks reach the camera. Allow time for construction, lighting
and chunk meshes before starting the stage clock. The sample uses distance 8.

| Command | Horizontal clearance each way | Layout |
| --- | ---: | --- |
| `filmset arena X Y Z` | 52 | Open court, raised spokes past radius 16, drop at radius 40 |
| `filmset plain X Y Z` | 41 | Stone to the west and north, high bluff to the east |
| `filmset cave X Y Z` | 26 | Low red terraces, scattered hot coals, roof roughly 9–15 blocks up |

Reserve Y−2 through Y+36. A name alone, e.g. `filmset plain`, recalls just
the light, fog, sky, weather and clock for that set, with details at its last build point. `filmset off` returns
control to the game. Blocks stay. The overrides follow the current client level.
They leave the server clock, weather and mob spawning rules alone. Disable
spawning separately for an empty take. Use fresh terrain for each build.

## Rulers and assumptions

Both references run at 30 frames per second. Coordinates below count from the
top left. Heights and distances are estimates from perspective. A standing
figure is about 1.8 blocks. The visible square paving is the second ruler.
For colour checks I took per-channel medians of 24 by 20 pixel patches over
three consecutive frames. Effects and compression are part of those readings.

* Scythe reference, 9.5 s. The figure spans roughly 160 px vertically. The
  pale centre spans about 380 px across at the farther depth. At 17.5 and
  34.5 s, counting tiles out from the centre gives a dark hub about 2–3
  blocks across, pale rim near radius 4, dark border near 6, four rough
  courses then patterned stone, cyan and white near 12 and a pale line
  near 15. Rough paving at (45,465) reads #52397A. The outer spokes extend
  through pale chevrons to a bright band. Their far ends are hard to count.
* Scythe reference, 1.5 s. Tall shafts near x=150, 280, 400, 520 and 655
  are about 30–40 px wide and rise roughly 270–320 px above the apron.
  On a 60° vertical lens the central 120 px pitch at 576 px height is
  about 14°. I used 20 full columns, 18° apart, and a shorter broken
  row behind. The camera sits behind centre, narrowing that pitch. The radius of 44 and height of 33 preserve the apparent
  width and rise of a roughly 3.5-block shaft. Absolute distance is
  less certain than the ratio. At (135,125) the shaft reads #473062,
  against lilac #BD97D7 at (50,40). At 57 s the low haze reads #513F6D
  and a bright fold #DE93EA. The sky uses a fixed star seed and curved
  bands around the compass.
* Weapons reference, 6, 32 and 40 s. At 32 s a roughly 235 px figure
  gives about 130 px per block nearby. Grass steps behind it fall to
  about 35–65 px each. Model single rises starting a few blocks from
  centre, a stone shelf about five blocks across in the crop, and a
  steep face several figures high. Grass (10,475) at 6 s reads #314A47.
  The 32 s sky (82,116) reads #6E8ABB and stone (281,267) #333D54.
* Weapons reference, 47, 51 and 52 s. A roughly 260 px figure stands
  before one-block shelves about 45–65 px high. The floor at (10,460)
  reads #260906 at 51 s and the distance at (30,139) #130500. Roof
  height and the shape beyond the first shelves are inferred. Keep
  the near ground dark enough for orange sparks to read.

The sample uses the 60° external view. Centre crop 1280×720 to 960×720
for the court and 405×720 for the other two sets.

## Film grade

Fog starts at −7 blocks on the plain to tint even the nearest grass, and 2 elsewhere. These are chosen reproduction values. The reference
does not reveal actual shader settings or time of day. The light map uses
a fixed ambient colour and grades bright local lights toward warm white.

| Set | Client time | Rain | Fog RGB | Fog end | Ambient RGB |
| --- | ---: | ---: | --- | ---: | --- |
| Arena | 18000 | 0 | #553B70 | 61 | #B787FF |
| Plain | 13000 | 0.12 | #7894BC | 46 | #8AA4FF |
| Cave | 18000 | 0 | #130500 | 23 | #683C2B |

Leave at least the view distance plus the radius between the camera and
any previous set. Fog colours distant geometry but its outline can still
show against the sky. The sample films short real-time holds as well as
nine stills. For smoother motion slow the game before recording.
