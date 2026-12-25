title: Boss slots
state: done
issues: 151

A generated place can keep its last room free for a boss, and any mod can fill it. Neither has to know the other.

{{diagram slots}}

The mod with the boss says once, while the game starts, that it has one. It is asked when a player comes near, and may say no.

{{example mods/poi/src/gametest/java/io/github/virtuouz/slop/poi/world/InsideGameTest.java from BossSlots.register(}}

- `FILLED`: the boss is there. The world remembers that, also after a crash, so it never comes twice.
- `NOT_NOW`: maybe later, for example because a [gate](/makers/facts/) is still closed. Guards stand there until then.
- `DECLINED`: never. The guards are all there is.

If nobody has the boss, or the mod with it fails, players find guards. This part works, but no boss and no finished place uses it yet.
