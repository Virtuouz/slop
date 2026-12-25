title: Effects and shapes
state: done
issues: 244

Dots, lines and rings that warn of an attack, or are only there for the look. The server sends what to draw, and each player's game draws it.

{{diagram shapes}}

{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/EffectsGameTest.java from Effects.warn(level, ParticleTypes.SOUL, new Shape.Dot(off))}}

- `Effects.warn` is for what players have to see to survive. It is seen from up to 64 blocks away and is never left out.
- `Effects.draw` is for decoration, seen from up to 32 blocks away.
- Everything of one tick goes to a player in one message. [What that saves](/performance/)
- A player without the mods sees the game's own particles instead: warnings a little thinner, decoration only if there is room.
