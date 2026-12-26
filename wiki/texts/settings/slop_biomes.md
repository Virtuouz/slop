title: Slop Biomes
for: server

Read when the server starts. They only decide what new land gets, and land that is there stays as it is.

- `enabled`: Whether new land gets our biomes at all. Land that has one keeps it.
- `common`: How common our biomes are. 2 is twice as common as usual, and 0.5 half.
- `left_out`: Biomes, by ID, that new land never gets.
- `at_most`: How much of each kind of land may become ours, all biomes together. With 0.4, at least 60 % of all forests stay forests of the game, and so do 60 % of all deserts.
- `rare_at_most`: The part of the land that is kept for rare biomes. It counts as part of `at_most`.
- `dimensions`: Other limits for a single dimension, by its ID, such as `"minecraft:the_nether": { "at_most": 0.3, "rare_at_most": 0.05 }`.
