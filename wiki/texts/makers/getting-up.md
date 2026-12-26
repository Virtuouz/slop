title: Ways to get up
state: done

With [Slop Downed](/mods/downed/) a friend's hand gets you up. Data packs can add more ways, such as a potion that you drop. The mod comes with none.

{{example mods/downed/src/gametest/resources/data/slop_downed_test/slop_way_up/dropped_potion.json}}

- `how`: `help` if somebody else holds the use key on them with the item, `use` if they hold it themselves, `drop` if they drop it.
- `item`: Which item, as in advancements.
- `seconds`: How long it takes. Leave it out for at once. A hit breaks it off.
- `health_percent`: The part of their health they get up with.
- `uses_up`: `false` if the item isn't used up.

The files are in `data/<namespace>/slop_way_up/`.

### Tags
- Damage types in `slop_downed:kills_for_good` kill at once.
- Items in `slop_downed:usable_while_down` work as always on the ground.
- Mobs in `slop_downed:keeps_its_target` never turn away from somebody who is down.

### How it looks
With Slop Combat, a resource pack can replace the movements in `assets/slop_downed/slop_combat/body`, such as `crawl.json` and `help.json`. The [mod's description](https://github.com/Virtuouz/slop/blob/main/mods/combat/README.md#body-movements) explains what is in them.

### Mods
`Downed.is(player)` in the core says whether somebody is down. `GettingUp.now` gets them up, and that one call is enough for an item of your own. `DownedEvents` tells of both, and can forbid them.
