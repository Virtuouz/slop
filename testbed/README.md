# Film props in the testbed

Put a marker on a command stack. Use the carrier already chosen for the
move. For instance, in a fresh development world with cheats on, run

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"gold",costume:"hunter",stowed:1b}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"sea",stowed:1b}]
```

Switch to third person. Repeat without `stowed:1b` to draw each sword.
Use `minecraft:custom_data` alongside the carrier's other components.
This swaps the held drawing on a particular actor. The carrier still
decides moves, contacts, traces and the inventory picture. A shot must
time its own draw and animate the reach. Replace both stacks with air
to clear. Nothing is registered, crafted or dropped as a new item.

The main hand selects the costume. Use `knight` with `scythe` for the
horned armour and floating jaws, `hunter` with `great`, `gold` + `sea`
or `reed` for the quiver, or `runner` with two `arc` blades for the cape
and trailing light. The hunter carries a decorative pair with great or
reed. Use `film_prop:"empty"` for a costume without a visible main weapon.
Omit costume to keep the existing skin. Enable cape visibility for runner.

## Drawing sockets

All distances are player pixels (16 per model block before player scale).
The main fist is the origin. PropMesh Y points to the tip, Z through the
flat. Combat kit paths put the same forward distance on local Z. Use
zero slide and the support distance below as spread for a two-hand bake.
The second hand comes from the clip. A single iron sword still idles in
one hand. Leave the off hand free for support.

| Marker | Butt to tip along Y | Width | Second fist Y |
| --- | --- | --- | --- |
| scythe | −25 to 25 | 25 across head, 1.65 shaft | +9 or −9 on the pole |
| great | −5.7 to 33.5 | 5.3 | −3.5 |
| gold, sea | −5.7 to 19.5 | 3.1 | one per hand |
| reed | −5.3 to 29 | 1.1 | −3.5 |
| arc | −5.7 to 24.5 | 3 plus curve | one per hand |

The stowed grip is relative to the body's pivot, +X toward the
wearer's left, +Y down, +Z back. Rotations in degrees about Z then X.
Use these for the fist at pickup. The scabbard stays at the same transform.

| Marker | X, Y, Z | Roll, pitch |
| --- | --- | --- |
| gold, sea or arc in main | −6, −1, 4 | −40, 0 |
| gold, sea or arc in off | 6, −1, 5.5 | 40, 0 |
| great | −8, −5, 11 | −36, 0 |
| scythe | 0, 7, 6 | −55, 0 |
| reed | 4, 11, −5 | 0, 78 |

For a separate left-hand scabbard while reed is drawn, use

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"reed",costume:"hunter"}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"case"}]
```

The fist holds the case eight pixels from its mouth. Clear the off-hand
stack for the automatic hip mount before stowing reed. Keep the main
and off stacks in sync at the cut. A loose weapon rendered outside
the hand layer needs its own attachment in the shot.
