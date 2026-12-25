# Unreleased

The base for six bosses of their own. Morwenna has the first of her fight and Bula has his; the
others have none yet. Aveline, Morwenna, Celophane, Ondine,
Frater 474 and Bula have their models.

- A creative tab with a spawn egg for each boss.
- Other Slop mods know who is possessed, so nothing they wear acts for them.
- An order between the bosses: scenes can't bring Aveline or Ondine before three great horrors of
  different families have fallen, Morwenna before both of those, or Celophane before the Ender
  Dragon. A player who is near learns why. Data packs can change it.
- `/slop_bosses spawn <boss>` summons one: Aveline, Morwenna, Celophane, Ondine, Frater 474 or Bula.
- What they share: an arrival in which they can't be hurt, phases, a weak state, a boss bar, more
  health for a group, a set of drops for everyone who did enough damage, no despawning, and the way
  back to their place when nobody is left. A fight goes on after a restart.
- Frater 474 has his look, with his two shadow brothers. His attacks are still to come.
- Bula has his model, twenty blocks tall. He hovers and wanders, comes down to the ground in his
  weak state, and has the animations for his staff, throw, binding and possession, which the fight
  will use.
- Bula wears what this world does to him: half faded and frayed as he wanders, and in his fight his
  surface breaks and flakes away. His nine instruments are dull until each wakes. He moves more slowly and
  heavily, and his arrival, weak state and death are new. `/slop_bosses bula` tries it.
- Bula has his fight: nine attacks, one for each instrument, a binding, and possession for groups.
  From the second phase on they come in pairs. He comes into the Overworld by himself, very rarely,
  and leaves an enchanted book and bottles o' enchanting besides the usual drops.
- What players carried when Doom takes them falls straight down from the hole, not far and wide.
- Large bodies have several hitboxes that move with them.
- Numbers are in `config/slop_bosses.json`.
- `/slop_bosses reset`, for admins: clears what players built in an area such as the End's main
  island, after a preview and a confirmation. Nothing does it by itself.
- From now on the mod remembers which blocks players placed.
- Celophane has her model: she bows in her weak state until her face is in reach, takes her
  farewell before she dies, and has the animations for her Doom, which the fight will use.
- With Slop Combat they have a stagger bar. Without it, everything else works.
- Force fields, places that pull, push or lift, for the fights to come. `/slop_bosses field place slop_bosses:doom` tries one.
- Followers: creatures that fight beside a boss, take turns, and can be revived. The placeholder
  boss has two for trying them out.
- The world remembers which of these bosses were slain, and each player which fights they were in.
- A data pack can gate a boss: a scene that would place one doesn't start while
  `<namespace>:spawn/<boss>` is closed, and players near learn why. The command is never gated. No
  gate comes with the mod.
- Great beams: a slow charge, a silence, a thin line and a column that sweeps, with the struck ground marked from the start. `/slop_bosses beam`, and a scene step. Nothing fires one by itself.
- A black hole with a turning disk for fights to come, violet and gold for Celophane, drawn without
  shaders: `/slop_bosses hole`.
- Scenes, for entrances: `/slop_bosses scene` and data pack files. Nothing plays one by itself yet.
- A sky that breaks like glass, as a scene step, from code and with `/slop_bosses sky`. The clouds
  fade away while it is broken. The scene `slop_bosses:sky_break` shows it.
- Morwenna dances: waves of her hands call pillars of black flame rimmed in red-orange, each warned of by a circle.
- Morwenna leaves those who crowd her: she sinks into her pool and rises from another, and the pool
  she left stays dangerous for a while.
- The three nuns at Morwenna's feet fight for her: fire, a slowing grasp and a thread that shields
  her. They can be felled, and she raises them again.
- Possession, for the fights to come: a player's body attacks the others for a few seconds, with
  their weapon and their health, while they look on. `/slop_bosses possess` tries it.
