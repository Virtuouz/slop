---
name: animation-in-game
description: Bringing approved Blender moves into the Slop game and proving that they look the same there - import, hits, blends, foot planting, traces of the real client and films. Read when your task is to import, bind, fix or film a move in the running game.
---

# From the drawing into the game

First read [combat-animation](../combat-animation/SKILL.md) and [films and the game](../combat-animation/references/film-and-game.md).
The approved drawing is the target. You don't redesign it. If it can't work in play, say where and why.

## Import
- Approved takes only, by commit. Curves as they are, contact times from the same source for client and server.
- In finished steps: one set, commit, next set. Every older weapon plays as before; prove it with pose samples.
- Hits follow what the blade passes. If it doesn't reach, turn the body or step.

## If it jerks or looks different
Find the stage before you change anything. Print the joints at quarter ticks after each:

source → imported data → sampled pose → guard and footwork → planting and steering → hand and contact corrections →
hit stop → blend → render

Name the **first** stage in which the jump appears and rule out the measurement (uneven sample times, the hit stop,
estimated joints). Fix causes, the biggest first. Never smooth the final pose, move a hit or loosen a limit.

- One decision per step or blow, run as a smooth curve.
- Hit stop holds the whole body. Blends start from the speed the body has.

## Prove it
1. A test without a window sends the take through the whole path and compares it with the source, with and without a
   target, standing, walking and turning.
2. `gate.py` on the joints the **real client** drew.
3. A film of Blender beside the game on the same clock, and one unbroken sequence with real inputs.
4. Standing and moving, small and large enemy, uneven ground, 0 and 150 ms delay. All tests green.

README: how to play it, what differs from the drawing and why, touched shared files, the three weakest moves.
