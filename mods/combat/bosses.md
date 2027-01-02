# Boss knockdowns against players

These are the stock warnings at normal speed, in server ticks. A moving blade can connect later in its sweep. The first column names the owner of the hit. The config keys below use the move or damage type. Both final tiers use the same title moves unless noted.

| Boss | Knockdown | Warning | How to avoid it and why it qualifies |
|---|---|---:|---|
| Aveline | `aveline/split` | 24 | Sidestep the opening cut. Her raised weapon commits to a narrow line, with a long pause before the return. |
| Aveline | `aveline/fall` | 24 | Move off the descending weapon’s line. The long drop shows where the blade will land. |
| Morwenna | `black_flame` rings in Answer and Dance | 28 per band | Cross inward onto the band that just burned. A whole ring lights up before it burns. The quicker pillars have their own damage source. |
| Eclipse's Beast | `eclipse_dash` out of the pool | 23 | Step across the marked lane. The dash has the longest of the three pool warnings. |
| Celophane | `wound_fist` | 24 | Leave the marked circle. The overhead fist has a fixed footprint. |
| Celophane, giant form | `giant_fist` | 126 slam, 360 shatter | Leave the raised hand's footprint. Only the direct crush qualifies. Jump the surrounding shock. |
| Bula | `vortex_of_will` burst | 80 | Escape the radius or roll the burst. A 30-tick mark and 50-tick pull precede a single explosion. |
| Ondine, Frater 474 | None | — | Neither has a qualifying implemented attack. |
| Placeholder and trial forms | None | — | Summons and form changes have no direct warned blow. |
| Gravelord | `cleave` | 22 | Step behind the raised stone or roll the swing. The aim locks before the smash. The faster enraged swing is quick. |
| Bone Sovereign | `soul_lance` | 30 | Cross the marked ray. The lance commits to one narrow line. |
| Walking Cataclysm | `cataclysm` | 40 or longer | Run out of the growing blast radius. The whole charge leads to one blast. |
| Silk Tyrant | `web_pounce` | 30 before leap | Leave the web mark before the spider lands. Its full body follows the leap. |
| Void Herald | `void_gaze` | 30, 36 on the star tier | Leave the beam line or take cover. The beam shows its direction before it burns. |
| Hexmother | `triple_hex` | 40 | Step outside the marked areas. The simultaneous detonation gives time to choose a gap. |
| Archsummoner | `blood_sigil` | 40 | Leave the sigil. The long cast shows the whole dangerous area. |
| Wither | `minecraft:wither_spawn` | 220 | Back away during the initial charge. The explosion is centered on the Wither. Flying skulls lack that warning. |
| Warden | `minecraft:sonic_boom` | 34 | Roll at the end of the chest charge or retreat beyond range. The boom tracks through walls. |

For minibosses using individual abilities, only abilities actually present on the creature count. Ordinary tiers keep their original rules.

| Miniboss family | Ability | Warning | How to avoid it and why |
|---|---|---:|---|
| Zombie | `grave_slam` | 20 | Leave the marked impact. The raised arms show the slam. |
| Skeleton | `rune_circle` | 30 before closing | Walk out through the gap. The closing ring shows the opening. |
| Creeper | `cinder_dash` | 30 | Step off the dash line. The charge commits its direction. |
| Spider | `snare_leap` | 30 before leap | Clear the marked web. The leap commits to that point. |
| Enderman | `glance` | 30 | Leave the beam. The line shows where it will burn. |
| Witch | `lesser_hex` | 30 | Leave the marked patch. Only the detonation counts. |
| Evoker | `single_verdict` | 30 | Step off the marked line. The strike follows the warning. |

The permanent guards, shades and nuns in `#slop_combat:boss_followers` share the boss ceiling and follow-up allowance. They have no separate knockdown attack.

All other moves default to quick unless listed as strong in `stagger.knockdown.sources.bosses.attacks`.
Use `slop_bosses:` before the Slop boss keys and `affix:` before title and ability names. The stock map is in [BossRules](src/main/java/io/github/virtuouz/slop/combat/impl/BossRules.java).
