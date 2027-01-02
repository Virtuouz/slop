title: Combat
state: done
label: mod:combat

With [Slop Combat](/mods/combat/), fights have a rhythm: strike, roll, block, and strike again when it counts. Any weapon in your hand is enough.

### Combat camera
Turn on `combat_camera` in [your settings](/settings/combat/) to look over your right shoulder in rear view. The little cross shows where you aim. Allow for the drop of an arrow as usual.

Press Z in this view or in first person to follow an enemy near your aim. Two gold marks show which one. Hold a movement key and tap M to switch in that direction on the screen. M alone goes right and wraps around.

You can aim at a hand, head or other part that takes damage. The camera follows that part as it moves. If you lose the part, the lock looks for another target near your aim. A message tells you when none is in sight. The lock leaves other players alone. When Passing Cut turns your view, the lock keeps its target and gently resumes following afterwards.

The view lifts when the enemy comes close and draws back and down for a giant, as far as walls allow. A small mouse movement shifts your aim briefly, then the lock eases it back.

Press Z again or flick the mouse about 25 degrees in half a second to let go. Behind a wall the marks vanish and your look stops following at once. Stay out of sight for a moment and the lock ends. A blow can still turn only as far as the weapon allows.

### Main attacks
Tap the attack key. Each tap plays the next attack of the weapon's combo and hits every enemy in its path. A tap in the middle of a swing does nothing, so the rhythm wins and not the fastest finger. Main attacks cost nothing.

A [sword](/gear/weapons/) alone cuts where its blade goes: a cut down from the shoulder, one across and a high one that hurts most, each with a step toward the enemy. Whoever the blade passes is hurt, and nobody else.

{{clip combat/light Main attacks}}

### Passing Cut
With a sword in your main hand, press **1** by default to glide past an enemy, cut as you go and turn to face their back. Use it during a sword cut or another ability and the glide starts as that move ends. Your next tap continues the combo. After the first cut, for example, you still cut across.

The cut takes 1.1 seconds at normal sword speed and deals 3.5 swings of damage, a little more than all three taps together. It is ready again after 8 seconds. You need room beside the enemy and a place to stand behind them. Against a wall, at a ledge, before water or lava, in a tight crowd or before something very wide, you cut from the front instead. A roll calls it off.

You can still aim with the mouse as your view turns. To turn the view yourself, switch off `turn_look` in your [settings](/settings/combat/). Your next cut goes where you look.

### Special attacks
Hold the key for {slop_combat.heavy_hold_seconds} s and let the weapon go. It costs {slop_combat.heavy_cost} stamina, takes longer, hits harder and ends the combo. A special attack builds more stagger than a main attack with the same weapon.

{{clip combat/heavy A special attack}}

### Attacks that move you
Some weapons can carry you with the swing: a step forward, a lunge, a dash to a side or back. If an attack can go several ways, it goes where you hold the movement keys as it begins. If you have let go by then, the keys you held at the click count. It stops at walls, at enemies and at a ledge, and it doesn't protect you. A sword's cuts step toward the enemy; large two-handed swords are meant to go much further.

### Weapon abilities
The held weapon’s tooltip shows each ability and its cooldown. The signs to the right of the hotbar show the keys. A sign clears as the ability recovers and flashes when ready. You can chain ready abilities straight out of a combo and switch weapons without an extra wait. Each ability keeps cooling down while its weapon is put away. If the server enables a wait between different kinds of weapons, a padlock shows while it lasts.

Only abilities in your main hand take over their numbers. Rebind any of the nine Weapon ability keys under Controls → Slop Combat to give the number back to the hotbar. The wheel still works.

### Full combos
Such a weapon can also reward you when every attack of a main combo hits an enemy: a little more damage, which adds up and quickly runs out. Small fields below the crosshair show how much you have and for how long. A miss earns nothing, but takes nothing away.

### What each weapon reaches
A sword alone reaches as far as its blade does after its step, about two and a half blocks. The others, and two weapons together, reach what these shapes cover.

{{diagram swings}}

### Rolling
Press R to roll the way you move, or backward if you stand still. It costs {slop_combat.roll_cost} stamina and goes {slop_combat.roll_distance} blocks. For the first {slop_combat.roll_protection_seconds} s nothing can hurt you, unless you end the roll early by blocking.

{{diagram roll}}

{{clip combat/roll A roll}}

### Blocking
Hold Use to block. To block even when looking at a door or chest, assign **Guard** in Controls under Slop Combat. Guard uses your shield if you have one.

You can block at once during a swing, a weapon ability or a roll, even in midair. You stop the step and give up any hits still to come, the next queued attack and any protection from rolling. You keep the damage already dealt and pay the full cost. Let go of attack and press again when the old move would have ended.

A weapon stops most of a hit, a shield all of it. Each block costs stamina, more for a harder hit. If you have too little, your guard breaks and the hit lands in full. [Weapons of bone](/gear/weapons/) block better.

Raise a weapon at most {slop_combat.block.perfect_seconds} s before the hit, or a shield {slop_combat.block.shield_perfect_seconds} s, and it is a **perfect block**. It lets nothing through, costs nothing, and staggers the attacker.

{{diagram block}}

{{clip combat/perfect_block A perfect block}}

### Stamina
It comes back at {slop_combat.stamina_per_second} a second, starting {slop_combat.stamina_delay_seconds} s after you last used some.

{{diagram stamina}}

### Knockdown
The second hit of the hammer’s main attack throws a fresh zombie two blocks. A sword or scythe takes three blows. Four zombie blows can do the same to you without armor. An amber mark beneath your stamina warns you when you are close. Step away for two seconds and stagger starts to drain. A block stops it, but breaking your guard costs half a bar.

The more points spill over the bar, the farther you fly, up to six blocks. Walls stop you. You and ordinary mobs can go over a ledge and take fall damage. Recovery starts when you land.

Press **R** just before landing to roll through the fall. If you land flat, you can roll up two ticks after landing. Save enough stamina for a roll or you will spend at least a second and a half falling and getting up. You can still look around and take damage. Afterward you have eight seconds before you can be knocked down again. Creatures get three.

Bosses keep their own stagger bars. Their quick and strong hits can fill yours to 90%. Watch for the big warnings. Aveline’s overhead cut and the Gravelord’s raised stone can knock you down even with an empty bar. Roll as you land or press **R** two ticks later to escape the follow-up. In a boss fight you can fall only once in twelve seconds, even if another enemy hits you.

### Stagger
Bosses have a stagger bar below their health bar. Main attacks, special attacks and perfect blocks fill it. The last main attack in a combo adds more, and hammers build stagger fastest per hit. A single move with several blows can add up to a hammer special attack per boss with the standard weapons. Stripes mean the bar is locked. Once full, it can stay full until the boss finishes its attack. It falls again if you wait for more than {slop_combat.stagger.fall_delay_seconds} s, and it is larger against a group. One of the game's own bosses, such as the Wither, stops for {slop_combat.stagger.stun_seconds} s and takes more damage.

{{diagram stagger}}

This is the bar of the game's own bosses, against one player.

{{clip combat/stagger A full stagger bar}}

### Two weapons
Put a weapon into each hand, and the combo goes back and forth between them. Two weapons do {slop_combat.dual.damage_bonus%} of the damage of one over time, but their block stops only {slop_combat.dual.block_reduction%} of a hit. Each two-handed weapon needs enough Grip unless it has Featherweight or [Giant's Grip](/gear/gems/#giants_grip). With 1 Grip you can pair two plain ultra greatswords. New weapons no longer roll Featherweight, and new loot no longer includes Giant's Grip.

The fifth tap and the special attack swing both weapons together. Each can hit or miss on its own. If you swap one weapon and the pair no longer works, hits still to come are lost. Your next combo uses the main hand alone.

{{clip combat/two_weapons Two weapons}}

### The weight of armor
With [Slop Armor](/mods/armor/), what you wear changes how you fight. {slop_armor.weight.pieces} more light pieces than heavy ones make you light, and the other way round.

| | Light | Heavy |
|---|---|---|
| Such as | Leather, chainmail | Iron |
| A roll costs | {slop_armor.weight.light.roll_cost%} | {slop_armor.weight.heavy.roll_cost%} |
| Stamina starts regenerating after | {slop_armor.weight.light.stamina_delay%} of the time | {slop_armor.weight.heavy.stamina_delay%} |
| A block costs | {slop_armor.weight.light.block_cost%} | {slop_armor.weight.heavy.block_cost%} |
| A weapon's block lets through | {slop_armor.weight.light.block_leak%} of the usual | {slop_armor.weight.heavy.block_leak%} |
| Armor points | {slop_armor.weight.light.armor%} | {slop_armor.weight.heavy.armor%} |

Everything else, such as netherite, is medium and changes nothing.

### Changing it
Every number here is a [setting](/settings/combat/), and a data pack can give a weapon [attacks of its own](/makers/movesets/).
