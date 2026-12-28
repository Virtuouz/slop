# Art of Slop Graves

`game/` holds what the game loads: copy it into `assets/slop_graves/` (`grave/` belongs into `textures/`, as it lies here).
The flame and its soot are in; a test compares them and `grave.json` with what the mod uses. The same goes for Sorrow.
All of it is written by the scripts, never by hand. Chosen: **the Flame** marks a grave, **Sorrow** is the merchant.

| To write | Run in `scripts/` |
| --- | --- |
| Sorrow: model, clips, textures, `sorrow.bbmodel` | `node sorrow_anims.mjs` |
| The cloth of the trading screen, `game/textures/gui/sorrow.png` | `node stall.mjs` |
| The Flame's pictures | `node flame_sheet.mjs` |
| The sheet of Sorrow, a film of its clips | `node sorrow_sheet.mjs`, `node sorrow_film.mjs <folder>` |
| A film of both in the real game, before there is code | `node game_film.mjs <run/shots> <steps file>`, then `:testbed:runBossShots -Pshots=@<steps file>` |

## The Flame

`game/textures/grave/grave.json` says which picture belongs to which state, how many there are and how fast they change.
One pixel is 1/16 block. A picture stands on the ground with its lower edge.

| State of the grave | Row | |
| --- | --- | --- |
| Standing, over 1/2 of the time left | `calm` | Pours downward, slowly |
| over 1/4 | `uneasy` | Tongues let go, more drops |
| over 1/12 (2.5 of 30 minutes) | `restless` | Shorter, quicker |
| below | `ending` | Thrown about |
| Popped | `pop`, once | Flares, goes gray, **falls** as ash. Drop the items at picture 5 (0.4 s) |
| Saved | `saved`, once | Turns the right way up, goes gold, is shut into a lamp and **rises** |

- **Who takes a saved flame:** the lamp is the one Sorrow carries, and it leaves through the same kind of slit in the air
  through which Sorrow comes and goes. Its fire in the game is that same gold. Sorrow itself needn't be there.
- **Draw** three flat pictures: `soot` lying 1/50 block above the ground, `halo` (middle at 22 pixels, alpha 0.3, tinted) turned to
  the camera, and `flame` turned to the camera about the upright axis only. That is 3 quads a grave, 60 for twenty.
- Full brightness, see-through, **with the depth test**, so that walls hide it. No depth writing. View distance at least 48 blocks.
- Start each grave at its own time (from its id), or twenty of them move as one. Loops may change to the next row at any picture.
- Gray against gold is also down against up, ash against a lamp, for whoever can't tell the colors apart.
- The states need a client with the mod. Others go on seeing particles; `POPPING` lasts less than a tick and a saved grave
  leaves the world at once, so the server has to send both as an event with the place, and the client plays the picture out.

## Sorrow

GeckoLib, 512 by 512 with a glow mask, 210 boxes. Its language: **it looks for somebody**; slow, heavy, never startled, and soundless.
The boots in its stirrups are of two different men, and backward, as for a dead rider. Neither is his.

| | |
| --- | --- |
| Hitbox | 1.4 wide, 2.8 high, eyes at 2.4. It is 3.4 blocks long; the lamp hangs 2 blocks ahead of its middle and isn't part of it |
| Name plate | None: it would lie across its ears for whoever stands near enough to see it |
| Culling | The box has to reach 5 blocks to every side: `arrive` and `leave` move it away from where it stands |
| Walking | `walk` covers 0.559 blocks a second. At another speed play it faster by the same factor, or the hooves slide |
| Turning its head | Turn the bone `look`; no clip touches it |
| Light | Give it a light level of its own (about 10), as the lamp hangs in front of its face |

| Clip | Seconds | |
| --- | --- | --- |
| `lamp` | 2.2, loop | The fire. **On a controller of its own, always.** It touches only `flame_0` to `flame_5` |
| `idle` | 12, loop | Breath, an ear, a head that follows it, the weight off one hind leg and back |
| `walk` | 1.9, loop | |
| `arrive` | 11.3 | Out of a slit in the air behind its place: the lamp, the mask, the hooves. The entity stands where it will end. Start it in the first tick and without blending, or the whole horse shows for a moment |
| `kneel`, `kneel_idle`, `rise` | 2.8, 6 loop, 2.6 | Kneels when somebody comes to trade |
| `trade` | 2.4 | While it kneels, after each trade: it bows, and the lamp burns higher |
| `smell` | 7 | Smells your hand (stand 2.5 blocks ahead of its middle), and turns its face away |
| `leave` | 11.8, holds | Turns round and walks out of the world. Remove it at the end |
| `hurt` | 4.4 | It can't be killed. A blow feels like heels: it looks round whether its rider is back. Don't start it again while it runs |

Seen in the real game through GeckoLib, in the place of another boss (`game_film.mjs`). Every clip but `lamp` keys all moving bones and starts and ends as `idle` starts, or kneeling. The scripts check how far a standing hoof slides.

## Kept for later

- **Widow Lye** (`widow_lye.bbmodel`, `scripts/washer.mjs`): not the merchant, but the owner likes this style for the people of a
  town. A draft: bones for hips, chest, head, arms, hair and what hangs from her yoke, but no elbows or legs and no clips yet.
- The Lodger (`lodger.bbmodel`, `scripts/lodger.mjs`), the One Who Waits and the Standing Grave (`scripts/graves.mjs`): not used.
