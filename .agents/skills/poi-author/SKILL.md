---
name: poi-author
description: Making a family of places for Slop (a house, ruin, mine, camp, castle or a scene without rooms) from a brief to a pack that passes poiCheck and looks like something. Read when your task is to add or change anything in mods/places/families or the shared rooms in tools/poi.
---

# Making a place

The engine plans, the pack says what with. Fields: [POI README](../../../mods/poi/README.md). Design:
[minecraft-architect](../minecraft-architect/SKILL.md); where it differs from the README, the README wins.

1. **Look first.** `python3 tools/poi/catalog.py similar <id>` once your brief is written, and the families that are there. Another style
   or size of one of them is a variation, not a family. A family has its own decision for the player.
2. **Write `brief.json`** before any block: what one sees from 60 blocks (`silhouette`), the one room people will remember
   (`principal_room`), what shows that somebody was here (`trace_of_use`), the choice (`decision`), and what must be in every plan (`must_have`).
3. **Write `family.py`** with `tools/poi/poi_kit.py`. Take rooms from `tools/poi/illagers.py`, things for the yard from
   `tools/poi/yards.py`, and draw the principal room and one large thing outside yourself. Copying a room under a new name is no new room.
4. **Build and check:** `python3 tools/poi/build.py <id>`, then
   `./gradlew :mods:poi:poiCheck -Pdata=mods/places/families/<id>/pack -Pseeds=200`. All 200 seeds have a plan, nothing is walled off.
   A finding says what to do; its code is in the README.
5. **Film it** with `testbed/film/atlas.py`, and give the pictures to somebody with [poi-review](../poi-review/SKILL.md). Fix the worst first.

## What goes wrong

- **Every attempt fails the same way:** the room is too small for its pieces, or too large for the house. Widen `size` of the place before you
  shrink the room. Give each piece a narrow second version.
- **A long shape where a house is wide:** the floor is as large as its rooms. Fewer rooms on a floor, or one more floor.
- **Grey box:** one wall block, one trim, one roof, each from another material, and something tall that stands alone. More blocks in one
  role are confetti, not detail.
- **Furniture that fills a wall but says nothing:** each piece shows one thing somebody does there, and one thing is out of order.
- **A clue that is sometimes gone:** `keep` on the piece and `needs` on the room.
- **A thing outside that is never there:** it needs level, dry ground of its size. Put it nearer, or `drape` it.
- Nothing that falls in a path or floor (sand, gravel). A captive needs a cell of two blocks' height and a hatch to trade through.

## What it can't do

Say so in the brief instead of pretending: water that rises, cliffs to hang from, people who talk or keep a shop open, quests. Rooms in a house are
at most 7 high; only a place of `parts` has larger ones.
