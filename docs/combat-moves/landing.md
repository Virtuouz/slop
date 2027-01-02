# Following a jump

A move opts in with two clip ticks. The wheel study uses
`"air_phase": {"fall": 7, "landing": 8.5}`. Pace the approach to `fall`
from the estimated time left in the jump. Hold there if necessary and
reach `landing` on the first supported tick. A press just above the floor
may leave only one tick for the turn. Below four estimated ticks on a jump attack, start halfway through the
turn and fit the closing half into the available interval. Keep the rest of the clip, including its hit windows and
recovery, at its usual rate.

The wheel and sprint-jump vault start in flight. Give them no step and
no launch. Leave travel, steering, gravity and collision to the player's
existing jump. The separate pole-vault study starts on foot and still
needs its plant and throw. Keep its authored takeoff and ballistic travel.
The two landing marks must agree. In all three cases the existing rules
for fall protection and drop bonuses still apply.

Use the same clock adjustment on the server and the predicting client.
Read support from the moving body so a stair tread, slab or water can end
the wait and a ceiling cannot. The server owns the resulting clock and
contacts. Send the adjusted timing with the visit so observers can follow
it without guessing a floor from another player's velocity.

Bound the wait to 60 game ticks from the press or authored takeoff,
including time spent over empty space. End a missed move without
manufacturing a landing or moving the player to a floor. Existing moves
without the marks keep their clocks.
