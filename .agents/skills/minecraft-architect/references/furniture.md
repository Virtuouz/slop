# Vanilla furniture by silhouette

Use silhouette, support, working surface and one identifying detail. Read the object at player height before adding trim. If it needs a label to be understood, change its shape or context. Match scale to adjacent doors and users.

Local X runs right, Y up and Z toward the viewer standing south looking north. Furniture begins at y=0 **on top of** a supporting floor at y=-1. This is one block higher than the floor coordinate in the room guide. Dimensions below are width × depth. Reserve a further standing row on the positive Z side unless specified. Treat each coordinate as one occupied cell, including thin decorations.

## Reusable assemblies

| Object | Footprint | Construction |
|---|---|---|
| Dining chair | 1 × 1 | Bottom straight spruce stair facing north. Its high half forms the back. Leave the low front step visible. Decorative seating only |
| Armchair | 3 × 1 | Same stair at x=1. Add low side slabs at x=0,2. For a thinner silhouette use upright trapdoors against the seat instead and verify hinge orientation |
| Settle | 3 × 1 | Three matching stairs in a straight run. Contrast end panels against a lighter backing wall |
| Pedestal table | 1 × 1 | Single fence below a carpet at y=1. Check adjacency for unexpected fence arms. Keep the carpet cell free of other props |
| Trestle table | 5 × 1 | Upright log ends at x=0,4, top spruce slabs at x=1..3 y=0. Set one supported place on an end at y=1. Add seating separately with an exit gap |
| Writing desk | 3 × 1 | Front-facing barrels at ends, top slab bridging x=1, lantern on one end and writing cue on the other. Center a chair opposite, with access around it |
| Bar | 5 × 1 | Alternate front panels and barrel faces, tie ends with log posts. Leave a staff entrance and a second counter-height surface behind |
| Sideboard | 3 × 1 | Front-facing barrels at ends and planks in the center. Top with a flower pot and stack books above only one end |
| Wardrobe | 3 × 1 | Two columns of plank or barrel fronts, third open linen column in pale wool, slab cornice. Use handles on solid side panels where they cannot intercept container use |
| Open bookcase | 3 × 1 | Two posts and book blocks around one empty niche. Add slab crown, one small object and a light on an adjacent desk |
| Washstand | 3 × 1 | Water cauldron between two counters. Hang a pale banner on the adjacent wall as linen. Keep basin top and approach clear |
| Stove | 3 × 2 | Furnace or smoker opening south, masonry cheeks, narrowing hood and continuous chimney. Use a warm block behind trim if fire is unsuitable |
| Sleeping alcove | 3 × 3 | Place a real two-part bed with its head against the back wall. Put a bedside barrel to one side and a low shelf overhead. Verify sleep and wake locations |
| Map desk | 3 × 2 | Cartography table beside matching planks. Use a pale carpet on one block as paper. A framed map needs entity-capable export |
| Tool rack | 3 × 1 | Two posts with a horizontal beam. Hang a chain under one end and place a grindstone on a supported plinth. Keep the work face clear |
| Loom station | 3 × 2 | Actual loom beside a wool bale and a matching hanging banner. Repeat the banner color in a finished rug |
| Chandelier | 3 × 3 | Center chain down from beam, horizontal plus of solid beams, hanging lanterns beneath tips. Reserve all occupied cells and measure headroom below the lowest tip |
| Reliquary | 3 × 3 | Low stepped plinth, central precious block, glass cover with side pillars. Frame the approach with candles on full supports |
| Crate stack | 2 × 2 | Fill three base cells and stack one barrel over a base. Vary end grain and lid orientation. Keep storage reachable or mark it purely scenic |

## What the engine will actually do

- A chair illusion does not seat a player by itself. A functional desk needs a matching workstation. Real workstation blocks can affect nearby villagers. An accessible barrel may also register as a job site. Use plain blocks when that behavior would be disruptive.
- Slabs, carpets, signs, trapdoors, buttons, lanterns and pressure plates occupy cells. Never assume two half-height objects can share one. Verify top support, wall support, hinge side, moisture and neighbor states. Opening a shutter may obstruct a route even if the closed state is safe.
- Specify both halves of doors and beds consistently. Rotate horizontal facings, log axes, connection keys and any directional metadata along with coordinates. Mirrors can also change hinge and stair handedness.
- Prefer blocks for portable presets. Item frames, armor stands, display entities, custom heads and map contents are optional enhancements with distinct serialization and performance costs. Provide a block-only alternative. Never represent missing data as functional inventory or a working mechanism.
- In tight rooms substitute a wall-side ledge for a deep desk, a single stair for a wide chair or a barrel for a chest needing lid space. Preserve the action and omit garnish first.
