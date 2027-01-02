# Authoring, validation and handoff

## Choose an output path

Use the project's native tooling first. For a site build read supplied terrain and align local axes to world axes. For a portable structure declare the paste anchor, front, floor offset and empty volume. Keep the source recipe editable, then derive the preview, block list and placement files from the same geometry. Never rename one format to imitate another.

Workflow references:

- [minecraft-build-design](https://github.com/yimeng-YM/minecraft-build-design/blob/main/SKILL.md) covers terrain-aware design, Python recipes, previews and schematic checks. When available, inspect its local instructions for site alignment, export and verification.
- [minecraft-builder-skill](https://github.com/mattzh72/minecraft-builder-skill/blob/main/SKILL.md) covers JavaScript recipes, state lookup, structure NBT and preview. If installed, use its actual runner contract.
- [Java structure format](https://minecraft.wiki/w/Structure_file) describes serialization. Verify against a known-good file from the target game. The upstream toolkits are optional and are not bundled here.

## Bundled studies

Resolve SCRIPT to the absolute path of scripts/pieces.py beside SKILL.md. Run from a writable project output directory. Use a fresh output filename.

```bash
python3 -B "$SCRIPT" desk --turns 1
python3 -B "$SCRIPT" wall --turns 0
python3 -B "$SCRIPT" chandelier --nbt lamp.nbt --data-version "$DATA_VERSION"
python3 -B "$(dirname "$SCRIPT")/check_pieces.py" --nbt
```

The names are chair, desk, table, washstand, bookcase, chandelier and wall. All emit JSON with X,Y,Z size, local placements, front and placed-block counts. Turns are clockwise quarter rotations viewed from above. The rotated bounding-box minimum is zero. A chair faces the user with its low step while its state points toward its high back. Mount the chandelier's central chain immediately under a solid ceiling. The wall opening is intentionally omitted from the placement list. Clear its window separately when building in occupied terrain.

JSON and geometry tests use standard Python 3. Optional compressed Java NBT writing and round-trip tests require nbtlib 2.0.4 with NumPy in an isolated environment. Read DATA_VERSION from a matching Java structure, never from a guessed game-version string. Specifying it does not convert block names or guarantee compatibility. These small fixtures contain no entities or custom block-entity payloads. Check empty barrels and neighbor updates after placement. Counts describe placed blocks, not crafting costs. Adapt the recipes into project code for custom work. The script is a component library, not a full building generator.

## Procedural SLOP and Atlas workflow

1. Inspect the current module before binding anything. Useful starting points are mods/poi/README.md, its production resource decoders, tools/pieces.py, multipart fixtures and testbed camera tooling. Treat Atlas models and dimensions as design intent. Identify every requirement as native data, custom piece, review target or capability gap.
2. Fix site, profile, path, mandatory rooms and signatures. Name connection sockets, supported faces, entrance orientation, floor offset, occupied volume, interaction space, variants and allowed transformations for each reusable piece. Inspect the actual loader's origin and collision conventions before importing. Keep author notes out of strict data files.
3. Place required workstations before optional props. If the fit fails, try mirrored or smaller arrangements, then omit the lowest-priority prop. Preserve gameplay requirements. For micro scenes check the lightweight path before inventing empty rooms. For large complexes agree floor levels, joins, service routes and skyline before detailing wings.
4. Separate seeds for plan, structure, texture, furniture, vegetation and history. Derive a repeatable random stream from stable identifiers per feature. Avoid process-dependent hash functions. Hiding roofs or trees in a cutaway must never reroll a tower. Compare occupied coordinates across view modes.
5. Reuse available planner tests. Look for poiPictures, /slop_poi check, explain, grid and place, and verify current syntax. Test placement commands only in an authorized disposable world. Offline plans cannot prove real terrain fit or registry validity. Compare natural generation, deliberate placement and serialized reload where possible.
6. Capture the smallest, typical and largest allowed layouts plus a difficult orientation and a damaged seed. Preserve failures with seed, origin, pack version, camera, offending cells and corrective rule. Check whether a repeated room actually serves a different activity or just changes wood color.

## Acceptance review

| Question | Evidence | Corrective move |
|---|---|---|
| Is the entrance obvious before arrival? | Distant and player-height approach | Adjust landing, silhouette or light contrast |
| Can a stranger identify the craft? | Unlabeled threshold view | Expose the primary tool and connect supplies |
| Does texture have a cause? | Straight-on bay and adjoining corner | Consolidate scattered blocks beneath the source |
| Can the occupant complete a routine? | Walk to each working face, open and return | Move the prop or reserve more clearance |
| Is a required route intact? | After furnishing, damage and each transformation | Reject the blocking variant and retain the seed |
| Is the file faithful? | Decode size, positions, states, contents and orientation | Fix the transform or writer and export again |

Distinguish a checked coordinate list, decoded export, visual inspection and live game test. State precisely which passed. Never infer one from another.
