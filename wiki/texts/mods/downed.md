title: Slop Downed
state: done
label: mod:downed

You no longer die at once. You fall and bleed out, and a friend can still revive you.

### When you fall
You have {slop_downed.bleed_seconds} seconds on the ground, and every hit makes them fewer. You can crawl, look around and chat, but neither fight, use anything nor open your inventory. Nothing heals you there. A Totem of Undying helps before you fall, and not after.

Hold Backspace for {slop_downed.give_up_seconds} s to give up. Letting go stops it. You can change the key under Controls.

### Reviving a player
Aim at the downed player and hold Use for {slop_downed.help_seconds} seconds. Bleeding pauses during the revive, so even a rescue in the last second works. Hits still hurt and can kill, and a hit on either of you breaks it off, so clear the ground first. They get up with {slop_downed.risen_health_percent}% of their health. A mark on the screen shows who is down, where, and how long they have left.

Falling again within {slop_downed.again_minutes} minutes is {slop_downed.again_factor} times as fast, each time.

### What to know
- Alone you fall too, and nobody gets you up.
- Mobs and bosses turn to those who still stand, but they don't spare you if nobody does.
- A boss's fight goes on until the last of you is dead.
- Leaving the game doesn't help: the time goes on without you.
- The void kills at once, and so do a few attacks of the greatest bosses.
- Gems, trims and armor sets sleep until you are up.

### How it looks
With [Slop Combat](/mods/combat/) you see players fall, drag themselves over the ground, kneel down to help and pull each other up by the hand, and your own hands do the same. Without it they use the game's own poses.

### What you need
Only the server needs the mod. Players who have it too see all of this on the screen. The others read it in the chat and above the hotbar, and give up with `/downed give_up`.

Servers can change every number in the [settings](/settings/downed/), and [data packs](/makers/getting-up/) can add ways to get up.
