title: Slop POI
for: server

Read when the server starts, and by the game's `/reload`. It only changes what is generated from then on.

- `enabled`: Whether places are generated at all.
- `distance`: The average distance between places, in chunks.
- `scene_distance`: The same for small scenes without rooms.
- `landmark_distance`: The same for large, rare places such as big dungeons.
- `left_out`: Places, by ID, that are never built.
