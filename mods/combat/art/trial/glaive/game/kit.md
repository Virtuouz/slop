# Glaive drawings

The archive holds moves.json and the quarter-tick joint samples it names. To reconstruct a world position, add the row's lift to each joint's Z. Missing lift means zero. Collision height interpolates between whole ticks.

## Grip and support

Both hands slide toward the socket during compression. The butt stays planted as the shaft bends. Crouch or sprint and press main attack to start the plant. Release immediately for the low vault, or hold for up to fifteen charge levels. The release repeats the final interval of preparation, so the held pose must already be in place at tick 47.

The main graph chooses each continuation after a fresh directional press. A drawn contact still needs support in the world. Keep the plant points in the same space as the wrists. The server checks the surface, and the client draws the bent shaft against the same clock.

| Drawing | Support ticks | Exit |
|---|---|---|
| main | 50 | Dive and low sweep |
| short | 50 | Cross over the shoulder |
| relay | 50, 65, 82 | Descending cut and sweep |
| climb | 49, 66, 83 | Cut down from above |
| early | 46 | Miss and recover on landing |

The packaged graphs include the support branches, release levels and lift timing. Preserve them when updating a drawing.
