---
name: combat-animation
description: How fighters move in Slop - body mechanics, stance, footwork, speed, weight, weapons, order of work and checks. Read before drawing, changing, importing, filming or reviewing any movement of a player or of a mob that fights with a player's weapon, walking and running included, and before writing a brief for such work.
---

# Combat animation

The one place for what we know about moving bodies. If another page, an old brief or an older script says
something else, this skill wins. Bosses with bodies of their own also follow `docs/animation.md`.

The goal is a cool, stylised dark fantasy fight, not realism. But a viewer must believe that a **body** does
it: someone with mass, on two feet, who means to hit. Exaggerate the idea, never the basics.

## Idea rounds are for ideas

The owner's time decides whether an idea is good. Faults in stance, steps, speed or limbs are ours to find.

1. **One film, one question.** Write down which idea the film is to settle before you draw.
2. **Take the basics, don't invent them.** Guard, walk, run, start, stop, turn, jump and landing come from the
   shared approved pieces. What you draw new is the attack.
3. **Nothing with a basic fault is shown,** however good the idea is.

## Order of work

1. Read [body](references/body.md) and [feet and travel](references/feet-and-travel.md), your weapon in
   [weapons](references/weapons.md), and the verdicts on earlier versions of the move.
2. Write the **six lines** below into your notes.
3. Draw **6 to 10 key poses**, look at them large, from the side and over the shoulder, without the weapon too.
   Redraw what is stiff, squatting or unreadable. For a new kind of move stop here for a review.
4. Fill in at real speed: a rough version of the whole move, from guard through the hit to the next start.
5. Run the checks in [checking](references/checking.md), then look at the film the way it describes.
6. Show the rough. Polish only what was chosen, and polish never costs speed or size of pose.
7. Build it into the game and check it **again there**: [films and the game](references/film-and-game.md).

### Six lines before drawing

- **Guard:** which foot carries the weight, which side leads?
- **Feet:** which step or pivot carries each blow, which foot catches the weight?
- **Cause:** what moves first, what lifts the mass, why does the weapon follow?
- **Lead and trail:** where does the weapon overtake the body, and what turns it round?
- **Off hand:** what does the other hand do in each blow? **Grips:** how is each weapon held in each key pose?
- **Run-out:** where does the force go after the hit, and which pose starts the next move?

## Never

- Patter: more than 3 steps a second in a fight, 4 walking, 4.5 sprinting.
- Legs that walk under a body that stands still, or arms that strike without hips and chest.
- Squatting as a way to stand or travel. Deep knees belong to a wind-up, a low blow or a landing.
- Stretched limbs, limbs that jump between frames, a held weapon that trembles.
- A body that stops at every drawn pose. A pose is a place the motion passes through.
- Flight with other gravity than the game's.
- Steps or turns that serve no purpose. In a chain every step closes, leaves or wins an angle, a dodge answers
  an attack one can see, and a blow lands at least every second.
- A core move that only works if the enemy can be lifted, pinned or dragged. Large bosses can't be.
- Squeezing in something small because the distance or the time is short. Change the distance, take one real
  step, or say that it doesn't fit.
- Smoothing a finished take to get past a check.

## Your job has its own page

This page holds for everyone. Then read the one for your job:

| You | Skill |
|---|---|
| brief others, decide what the owner sees | [animation-director](../animation-director/SKILL.md) |
| draw a player's move, walk or stance | [animation-moves](../animation-moves/SKILL.md) |
| animate a mob that fights with a player's weapon | [animation-mobs](../animation-mobs/SKILL.md) |
| bring moves into the game | [animation-in-game](../animation-in-game/SKILL.md) |
| judge a film you did not draw | [animation-review](../animation-review/SKILL.md) |
| build or tune the checks | [animation-checks](../animation-checks/SKILL.md) |

## Words

Main attack, special attack, ability attack. Never "light" or "heavy attack". Third person comes first.

## Two skills from outside as groundwork

For work in Blender also read `scenario-blender-expert` (reliable scripts without a window, looking at every stage)
and `scenario-blender-animation` (key poses, spacing, arcs, balance, critique). They are copied unchanged, see
[EXTERNAL.md](../EXTERNAL.md). **Where they differ, this skill wins:**

- We use Blender **4.3.2**, they are written for 5.2. Here `action.fcurves` is right, and action slots and
  channelbags do not exist. Take their advice, not their scripts: those are not tested on our version, and the ones
  that set keys need slots.
- Holding a pose and then snapping ("pillars") suits acting shots. In a fight the body keeps moving through its poses.
- Planted feet do not slide. Frame counts there are for 24 or 30 pictures a second, ours are ticks, 20 a second.
- Leave out faces, lip sync, their plugin, live sessions and sibling skills that are not in this repository. Install
  nothing.

## Keeping this up to date

- Each verdict of the owner goes into the matching page **on the same day**: what was wrong, the rule, the
  number, the date. Replace the old rule, don't add a second one beside it.
- A number needs a source: an approved version, a measurement, or "estimate".
- A fault the owner finds and the checks did not is a fault of the checks too: add it to them, with the rejected
  version as a test.
- Keep this page under two screens. Briefs point here and say only what is special about their move.
- The repository is public. No names of other games, films or people, and nothing about private references.
