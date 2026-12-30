# Arrows and quiver · #455

**Owner review · proposed values.** Today [limbs on a grip](../bows.md) make short bows and longbows. The arbalest and repeater on stocks are still drafts. Today's book activates every page. The quiver follows the planned cover limits in #367.

## Owner decisions and recommendations

**A1. Which heads?** Start with two. Use blade material levels and let packs tune the numbers.

| Head on a full shot | Copper 5.5 | Iron 6 | Diamond 7 | Netherite 8 |
|---|---:|---:|---:|---:|
| Broadhead adds physical damage | 2% | 4% | 6% | 8% |
| Hook slows by 20% for | ½ s | 1 s | 1½ s | 2 s |

Refresh the slow without stacking it. Halve its duration on bosses. Cobalt and bloodiron match diamond, wraithsteel and wrathsteel match netherite. Leave traits, rolls and gems to the weapon.

**A2. Which shafts?** Wood flies normally. Bamboo drops 20% less but costs 5% damage. Keep launch speed unchanged because speed affects damage. Ore strengthens only the head.

**A3. How many choices?** Give every offhand quiver five pockets, one stack per kind. Different potions count separately. Common, Uncommon, Rare, Epic and Legendary activate the first **1, 2, 3, 4 and 5** pockets respectively.

With a bow or crossbow in the main hand, Weapons supplies the [core row](../../core/README.md#choosing-during-a-fight) with icons and counts. G and J or Left Alt and the wheel cycle active kinds. K changes their order. Use the quiver to fill or empty it. The server locks both packing and ordering during combat.

If a Rare quiver runs dry in pocket two, offer only one and three. Apply the rarity limit before skipping empty pockets so four and five stay asleep. Select the first available if the choice runs out. Fall back to loose arrows when all active pockets are empty.

**A4. When is an arrow spent?** Have the server take the selected arrow on release or completed crossbow load. Cancelling costs nothing. Save charged stacks through swaps and restarts. Changing selection affects the next load. Charge one arrow per repeater round.

Vanilla and parts bows and crossbows take plain, tipped, spectral and parts arrows, loose or packed. Add ours to Minecraft's arrows tag as arrow items. Without a quiver preserve vanilla priority, including held crossbow rockets. Infinity saves only plain vanilla arrows. Creative stays free.

Keep the firing weapon and arrow with the shot. Apply broadhead damage before rounding each projectile's share. Hooks trigger on the first successful hit per full draw or charged shot. Fans, splits, delayed volleys, piercing and Multishot spend one arrow and allow one matching pickup at most. Free shots give none in survival.

**A5. Craft or find?** Shape one ingot or diamond into eight bundled broadheads. Add flint for hooks. Follow blade anvil tiers with Metals and use table recipes without it. Smith diamond bundles into netherite with template and ingot. Follow Metals upgrade lines too. A bundle, stick or bamboo, and feather make eight arrows.

Three leather and two string make a Common quiver. Dungeon chests offer copper or iron arrows and Uncommon or Rare quivers. Reserve Epic and Legendary quivers for boss loot.

## What travels with the item

Save head shape and material IDs on bundles, plus shaft ID on arrows. Show all three and their exact effects in the tooltip. Save rarity, ordered pocket IDs, full stacks and selected pocket ID on the quiver. Show counts, selection and sleeping kinds. Keep unknown parts intact and removable if a pack disappears. The server checks the equipped quiver and stack before spending anything.

## Issues after approval

1. **Small** — Draw original heads, shafts, quivers and row at play size for owner review.
2. **Medium** — Add parts, saved stacks, recipes, loot and tooltips. Check with and without Metals.
3. **Large** — Add flight and hits to both bow families and vanilla crossbows. Test pickup, volleys and enchantments. Repeat the [iron trials](../bows.md#the-budget) to check rounding and the 96 perfect-shot ceiling.
4. **Large** — Add quiver storage, row and spending. Test combat locks, two players, stale inputs and restarts on a dedicated server.
5. **Medium** — Once stocks land, integrate and test both parts crossbows with every arrow kind, saved loads and repeater counts.
