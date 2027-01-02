# Add a weapon

## 1. Import from an approved commit

Work at the checkout root. Substitute your folder, worktree and commit. For the battle axe run

```sh
d=mods/combat/art/trial/battleaxe
git archive "$APPROVED_COMMIT" "$d/game" | tar -x
python3 mods/combat/art/import_weapon.py "$d/game" build/check-battleaxe
```

Read `game/kit.md`. Each take in `moves.json` needs its world export, both endpoints, four samples per tick, 20 ticks/s, Blender left/back/up and WXYZ rotations. Include hips, waist, chest, head, arm/elbow/wrist and leg/knee/ankle/toe pairs plus hammer or butt pivot. Check the edge, grip, throw and chain sockets against the kit. Fix missing tracks at source.

## 2. Install your files

Copy the shape of `$d/weapon.json`. Set item, head and handle (from `assets/slop_weapons/weapon_models/<item>/metal`), damage, speed, both hands, two first-person swings and language keys. Order graph entries by priority with an unconditional last entry. Use main, special and ability in text. The six directions are air, crouch, sprint, back, left and right. Use `branches` and `prefix` to skip an already played opener. The axe uses `on_hit`, boss variant `orbit`, `repeat` for the linked tails and `hold: [14,14]` for lowering and release. Optional `levels` select release nodes by ticks held. For an orbit authored around (0,0), list its takes in `face_origin` so the server and picture aim at the same point. The axe has no ability.

```sh
python3 mods/combat/art/install.py "$d"
```

Keep generated clips, paths, graphs, moveset, weapon binding, settings, optional ability, item model and weapon entry. Reinstall after every take change. Review the diff for stale files when a take disappears. The build collects entries and translations.

## 3. Choose server behavior

If needed add one class implementing `WeaponRule` under `mods/combat/src/main/java/io/github/virtuouz/slop/combat/impl/weapon/<kind>/`. Put its fully qualified name in `mods/combat/src/main/weaponRules/<kind>.txt`. Return `slop_combat:<item>` from `kind()`. Read your `settings` with `new WeaponSettings<>(kind(), codec).get(player)`. Use `entered`, `tick`, `beforeHit`, `hit`, `over`, `incoming`, `canBegin` and `ability` only where needed. The rule is shared. Keep each player's action state separate. Let `s = WeaponSession.of(player)`. Use server ticks, world points and speeds in blocks per tick. Supply tuning from your kit.

| Weapons | Example |
|---|---|
| Battle axe | See `battleaxe/BattleAxe.java`. `Wounds.split(player,source,loss,portion)` defers post-mitigation loss. `Wounds.contact(player,40,payment,links)` pays once per damaging window after trades. Unpaid debt survives stowing and logout. |
| Odachi | In `beforeHit`, validate the target, call `s.defer(mob,contact.place(),amount,weight,ttl,perMob,total)` and return `Resolution.STORED`. `s.forget(n)` drops oldest cuts. `s.open(bonus)` pays once per victim. |
| Chain blade, chain saber, rapier, flail | One `new LivePass()` per pass. Submit all `Segment(part,oldBase,oldTip,base,tip)` together to `sweep(player,segments)`. Split tip and near zones. Use `collect` per sample and `finish()` at pass end for priority across samples. `Part("chain",1,r,.5,2)` loses to `Part("blade",2,r,1,1)`. Call `hit.apply(player,damage,stagger)` once. Suppress duplicate graph hits. |
| Rapier, lance, odachi | `WeaponActions.guard(player,delay,ticks,counterTicks)` then `counter(player,mob.getUUID())`. For marks, add your state JSON under `data/slop_combat/slop_combat/state`, set seconds, most, effect and `per_giver`. Use `s.mark(mob,id)` for grip-bound marks, `States.count` and `States.take`. |
| Mace | In `beforeHit` query `WeaponSession.staggered(mob)` before this blow adds points. Only then call `s.nail(mob,ticks,bossPoints)` once. Query `WeaponSession.nailed(mob)`. |
| Lance, chain sickle, harpoon gun | For each captive call `s.hold(mob,ticks,bossPoints)`. Drive front slots first with `s.drive(mob,goal,speed,damagePerSpeed,bossPoints)`. Use a rotating goal to swing the captive into others. Check `wall()` and `other()`. Call `s.release(mob)` on interruption. |
| Chakram, hatchet | Use `WeaponActions.Flight.hit(uuid)` per leg and `home(position,player,ticksLeft)` on return. Hatchet calls `Torn.tear(mob,slot,velocity)` once. Effects return at 50 ticks and visibility at 100. |
| Chain axe, harpoon gun, anchor | One `new Head(player,muzzle)` per head. `advance(next,radius,true)` hooks a body or block. `position()` follows the moving box, `show(slot,length)` publishes a cable each tick, `tow(speed,slack)` moves the owner separately. Use `release()`, then `recall(ticksLeft)`. |
| Glaive, anchor | `Head.trace(player,from,to,0)` finds a brace. Pass it to `Head.vault(player,brace,reach,velocity,bossPoints)`. |
| Sickle | Set ability `kill_window` to 100. `Grants.active(player,id)` drives the edge effect. Return `s.dash(reach,ticks,false)` from `canBegin`, then call with true in `ability`. |
| Anchor | Set ability `charges` to 2 and `cooldown` in seconds. `Cooldowns.available(player,id,ability)` counts ready charges. |

**Leave shared files alone.** Do not edit `install.py`, `import_weapon.py`, `build.gradle`, `fabric.mod.json`, mixins, shared lang files, `WeaponEntries.java`, `WeaponRule.java`, `PlayerMoves.java`, `Graph.java`, shared mechanics, other weapons, loot or recipes. Use a dedicated test class or the shared package checks.

**Into the Combat tab and into main.** Write `"combat_tab": true` into your `weapon_entries/<item>.json`. Without it the weapon stays out of the tab. Pack the drawings as `game/drawings.tar.xz` (flat, `moves.json` first) next to `kit.md`. The importer and PackageTest read them from there. Tests in the testbed package are found by themselves, without an entry in `fabric.mod.json`.

## 4. Test and film

```sh
python3 mods/combat/art/test_import_weapon.py
./gradlew :mods:combat:test :mods:weapons:test :mods:combat:runGameTest :testbed:runGameTest
python3 testbed/film/game_look.py --weapon battle_axe >build/main.shots
./gradlew :testbed:runBossShots "-Pshots=@$PWD/build/main.shots"
```

Check PackageTest XML for peaks ≤10 mm and ≤2°. Verify `/give @s slop_weapons:battle_axe` and confirm the Combat tab offers exactly one Battle Axe. Collect the client trace in `testbed/run/shots/film`. Copy `mods/combat/art/weapon_gates.py` into the review folder and run it with the gate directory, `--picture` and the weapon trace directory.

## 5. Shared game hooks

Paths below start at `mods/combat/src/main/resources` unless marked client. Keep a separate file for your kind. Keep the shared descriptors, engine, input, renderer, importer, hall and other weapons unchanged.

| Need | Example |
|---|---|
| 0. Tap and release | In a hall script use `42 press key.attack 0;` for a tap. Keep the shared key release and prediction correction. |
| 1. Full stagger | `data/slop_combat/slop_combat/reaction/mace.json` contains `{"reaction":"kneel"}`. Default is `knockdown`. Check `Knockdown.kneeling(mob)`. The opening lasts 40 ticks, ends on a nail, death or a hit taking at least six health. |
| 2. Body motion | `s.nail(mob,40,points)` drives in and ejects on death. During a pull use `BodyPose.reel(mob,12)`, then `BodyPose.prone(mob,8)`. Call `s.release(mob)` on cancellation. `BodyPose.sample(mob,partial)` returns vertical offset, pitch and knee weight. |
| 3. Two chains | Each tick publish `Cables.socket(player,0,"muzzle",fallback,head,4)` and `Cables.span(player,1,a,b,3)`. Use length zero to remove one. The importer retains muzzle and ring tracks. Add other track names to the move's `sockets` array. Hand uses the rope hold. |
| 4. Press choice | In `choose(player,current,keys)` examine the server's offhand, confirmed victim and stored charge. Return `new Choice(kneeling ? new Branch(finish,30,true) : null, new Branch(charged,60,true))`. Tap and hold use separate graph IDs and cooldowns. The last boolean routes a hold through main. Keep the special binding for hold detection. |
| 5. Early presses | Count `pressed(player,current,result)` by player and visit. Current may be null. `BUFFERED` precedes the opening. `DISCARDED` includes client skips and must never award a hit or resource. |
| 6. Transitions | Put adjacent clips in the same graph. Let the engine enter the next node so the shared pose history survives. Check pickup, contact, reversal and guard in `trace.jsonl` with `weapon_gates.py --picture` as above. |
| 7. Discovery | Add `MaceGameTest.java` implementing `FabricGameTest` under `testbed/src/gametest/java/io/github/virtuouz/slop/testbed/`. Run `./gradlew :testbed:runGameTest`. Both X values in `follow` and `shoulder` are relative. |
| 8. Look | Run `python3 testbed/film/game_look.py --weapon battle_axe --camera side >build/main.shots`, then `./gradlew :testbed:runBossShots "-Pshots=@$PWD/build/main.shots"`. Use `shoulder` for the over-the-shoulder view. Import `setup` and `shot` for custom press times. `--proof` adds four fixture shots. |
| 9. Sliding grip | Under **client** resources use `assets/slop_combat/slop_combat/mount/glaive.json` with `{"socket":-0.34375}`. Measure signed blocks from fixed model grip to exported joint along the blade. Default is the first frame of the take. Run `MountTest` and check rendered frames separately. |
| 10. Redirect | In `redirect(player,run)` return `"short"` on missing ground during the plant, otherwise null. Target a different node of the same graph. This uses normal node entry and clears pending input. |
| 11. Timed links | In `assets/slop_combat/slop_combat/windows/mace/main.json` set `{"*":{"lead":0,"buffer":1,"late":0}}`. A node key overrides the wildcard. Lead opens before the end, capped at last contact. Buffer adds earlier ticks and late extends expiry. Profile exits retain their own clocks. |
| 12. Comparable fights | Copy `testbed/film/battle_axe.json` to your own row. Set item, desired distance, steering code, ability slot (0 skips it) and frequency. Run `python3 testbed/film/fights.py path/to/row.json`, commit the generated class and request its printed name from the hall. For CSV use the `FIGHT,` rows in the testbed Gradle log. Each of five seeds runs skilled, timed, masher and blocks only for 160 ticks. Columns give item, policy, seed, attempts, accepted inputs, damage dealt and taken. |
