# Staff play study

The command below opts one staff into the trial. Tap attack for three blasts or hold to repeat. Hold use for the bubble. Roll teleports and ability 1 holds a monster. Poses are temporary.

`/give @s slop_magic:staff[minecraft:custom_data={slop_staff_trial:1b}]`

Bold move descriptions mark owner decisions. Timings and distances are trial values or proposals. File references are Java source lines in Magic unless marked otherwise.

## Moves and views

**The free hand casts. Movement keys only move.** Magic takes aim on ticks 12, 32 and 52 of a 60-tick attack (`StaffTrial:172`). An instant quarter-block line ends at the first body or wall within 24 blocks (`Basic:85`). The server slows walking to 45%, then 25% on ticks 11–13 and restores it by 16. No sprint. An unblocked enemy hit interrupts. Bubble and teleport can cancel through tick 9. Blasts push the caster back 0.25, 0.4 and 0.9 blocks on safe ground. They throw ordinary mobs 2.25, 3.5 and 5 blocks before resistance. Bosses get a small nudge. Combat supplies mob stagger bars.

For old hit damage D, old sustained damage was 4D × 20 / 36 = 2.22D per second. Now (2.4 + 2.4 + 3.2)D × 20 / 60 = 2.67D per second, up 20% before armour and other effects.

**Right click raises a three-hit bubble that repels non-boss attackers.** Magic handles use (`Focus:110`) and damage (`StaffTrial:198`). Each hit removes a third of the shell, including arrows and boss blows. The third still protects. Mend one every 3 s or all after 8 s broken. Player saves keep recovery and cooldowns. The shell dents for two ticks. Each blast throws the attacker 4, 5 or 6 blocks before resistance and slides the caster back 0.15, 0.25 or 0.5 blocks. The last one also throws nearby non-allies within three blocks of the shell. Arrows bounce harmlessly without throwing the shooter directly. Core's `Immovable:25` also exempts summons and tagged creatures. Keep Combat guard (`Blocks:289`) from awarding another block or stagger.

**Teleport replaces roll.** Magic checks the body path in eighth-block steps (`Blink:56`) and asks `Core/MayMove:55`. Seven blocks along movement, backward when still. Stops at walls and deep drops, steps up one block, and lets airborne players cross gaps. Six seconds between uses. Core tells Combat to skip both roll prediction and server rolls.

**1 · Dark red prison holds one non-boss monster within 24 blocks.** For four seconds Magic stops movement, AI and outgoing damage (`Prison:56`). Incoming hits get a 1.5× critical multiplier. Watch for stacking with existing critical hits. Cooldown is 18 seconds.

**2 · Beam from the staff.** Hold aim during the 12-tick warning. The next ten ticks cut through enemies up to 24 blocks away, stopping at the first wall. Each enemy takes at most one hit per five ticks. Prison boosts both hits. Turning slows, the caster recoils up to 2.5 blocks on safe ground and the key rests for 14 seconds.

**3 · Small Doom pulls the caster, allies and enemies. Only enemies take contact damage.** Throw up to 16 blocks. After ten ticks of growth the field pulls within six blocks for four seconds. Contact within 1.2 blocks hurts every ten ticks at most. The field folds inward and bursts. Cooldown is 25 seconds. PvP off excludes players other than the caster. Skip downed players. Core checks movement permissions and boss immunity. The trial limits the pull on players so they can walk out.

Other players get shapes within 64 blocks (`SpellShape:47`). The free arm rises while the legs walk. `TrialLight:17` places the first-person palm low and keeps the bubble at the rim. Only the caster sees dimming, jolt and flash. Test changes of field of view when drawn poses arrive. The four cooldown signs share one row above the hotbar.

## Compatibility and play order

Magic owns the kit, input, server rules and drawing. Without Combat, Magic adds a teleport key. Weapons supplies ability 1. Combat alone needs no staff files.

Leave old staffs, wands, books and their shots alone. The trial ornament replaces its own shot and the held copied spell. Keep the page stored. Prefer new ornaments over changing existing items. A reversible bench conversion could preserve parts, rolls, wear and gems.

1. S · Compare trial and old staffs. Swap mid-burst.
2. M · Convert, reload and reverse.
3. L · Watch walking casts from both views.
4. M · Try teleport against walls and drops.
5. L · Attack a prisoner together. M · Beam through the prisoner and a crowd.
6. L · Gather for beam. Repeat with allies, PvP off and a downed player.

## Owner choices with recommendations

1. Should a falling critical stack with the prison bonus? I recommend one bonus per hit.
2. Should the bench offer conversion? I recommend leaving existing staffs alone.
