# Unreleased

The base for five bosses of their own. None has its fight yet. Ondine has her model.

- `/slop_bosses spawn <boss>` summons one: Aveline, Morwenna, Celophane, Ondine or Frater 474.
- What they share: an arrival in which they can't be hurt, phases, a weak state, a boss bar, more
  health for a group, a set of drops for everyone who did enough damage, no despawning, and the way
  back to their place when nobody is left. A fight goes on after a restart.
- Large bodies have several hitboxes that move with them.
- Numbers are in `config/slop_bosses.json`.
- Celophane has the size and hitboxes of her model: she bows in her weak state until her face is
  in reach, and takes her farewell before she dies.
- With Slop Combat they have a stagger bar. Without it, everything else works.
- Scenes, for entrances: `/slop_bosses scene` and data pack files. Nothing plays one by itself yet.
- A sky that breaks like glass, as a scene step, from code and with `/slop_bosses sky`. The scene
  `slop_bosses:sky_break` shows it.
