---
name: animation-mobs
description: Animating mobs in Slop that fight with a player's weapon and moves, such as tiered zombies and skeletons or guards with a profession - fitting moves to their bodies, warnings, abilities, skill levels and the player in the film. Read when your task is a mob's fight, ability or retargeted move.
---

# Mobs that fight with a player's weapon

First read [combat-animation](../combat-animation/SKILL.md). Bosses with moves of their own follow `docs/animation.md`.

## Fit the moves, don't redraw them
- Real model, texture and size. Check front, scale and pivots on a rest picture beside the player.
- Angles for hips, bend, chest and head. Feet by their place on the ground, scaled to the leg; planted feet stay planted.
  Both hands solved onto the grips with the mob's own arms. Weapon, steps and reach grow with the body, **the timing stays**.
- Its own posture is a constant layer (hunched, low head) and must not soften the blow. Capes, chains and riders
  follow with delay.

## Warnings and abilities
- A warning lasts 14 to 22 ticks. First the body, with an outline one knows from the front, then ground or light. Two
  abilities differ within the first 6 ticks. Judge warnings from the **player's** view.
- An ability comes out of a step or blow and ends in the next one, not from standstill to standstill.
- Write a table: warning, lock, hit, end, area, and what a player does against it.

## Skill is what it chooses, not how well it is drawn
Novice to master differ in phrase length, directional moves, pauses, reaction and answers to distance, never in
sloppy animation or hidden damage. They react to what a player could see, with a human delay. At most two attack at once.

## The player in the film is a person
- List **every** hit: out of the way in time (starting at least 5 ticks after the warning shows), braced and driven back,
  or hit: folded, staggered 6 to 12 ticks or thrown, and up again.
- At least two clean hits on the player per film, so that one sees how dangerous the mob is, and some attacks of their own.
- No weapon passes through a body without an answer. Put tick, distance and answer of each hit into the README, measured
  on the real meshes.
- Camera near enough to read the mob's arms; the player's back must not hide it.
