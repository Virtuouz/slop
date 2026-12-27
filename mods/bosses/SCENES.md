# Scenes

A scene is a list of steps on a timeline: at second 2 a title, at second 9 a boss. It is read from
a data pack, the server keeps its clock, and every player who is near sees the same moment of it,
also one who arrives late. Players keep control of their camera.

[Slop Core](../../core/README.md#scenes) supplies the timeline, conditions, triggers and the
steps `place_entity`, `sound`, `title` and `wait`. Their IDs still start with `slop_bosses:`
even without Slop Bosses. The commands, other steps and optional Slop Titles cards need
Slop Bosses.

## Commands

For operators.

| Command | What it does |
| --- | --- |
| `/slop_bosses scene play <scene> [position]` | Plays it there |
| `/slop_bosses scene stop` | Stops the nearest one |
| `/slop_bosses scene jump <seconds>` | Moves the nearest one to this second |

A jump forward does what was passed over, such as placing an entity, and waits for nothing on the
way. A jump back shows everything again but does nothing in the world a second time: stop and play
again for that. `/reload` reads changed files; a scene that is already playing keeps the old one.

## Writing a scene

The file `data/<namespace>/slop_scene/<name>.json` is the scene `<namespace>:<name>`. A file that
is wrong is named in the server's log with the reason and left out; the others still load. A
misspelled optional setting is not noticed.

```json
{
  "steps": [
    {"at": 0, "type": "slop_bosses:shake", "strength": 0.6, "seconds": 2},
    {"at": 1, "safe": true, "type": "slop_bosses:sound", "sound": "minecraft:block.bell.use"},
    {"at": 2, "type": "slop_bosses:place_entity", "entity": "slop_bosses:placeholder",
     "name": "star", "offset": [0, 0, 8], "keep": "finished"},
    {"at": 3, "type": "slop_bosses:wait",
     "until": {"type": "slop_bosses:player_near", "radius": 20}, "limit": 30},
    {"at": 4, "type": "slop_bosses:title", "title": "A star has come"}
  ]
}
```

| Setting | Default | Meaning |
| --- | --- | --- |
| `steps` | | What happens. `at` is in seconds; steps of the same second happen as listed |
| `radius` | 128 | Who is this near sees it |
| `area` | 64 | Two scenes this near want the same place (the larger of both counts) |
| `if_busy` | `refuse` | When the place is taken: `refuse` not to start, `replace` to end the other |
| `when_empty` | `pause` | While no living player, apart from spectators, is within the radius: `pause`, `continue` or `end` |
| `when_removed` | `end` | When something the scene placed dies or is removed: `end` or `continue` |
| `restart` | `resume` | After a restart of the server: `resume` or `end` |
| `length` | | Seconds, if the scene should last longer than its steps |
| `triggers` | none | What starts it by itself |

### Restarts

The clock stands still while the server is off. With `resume` it goes back to the last step
marked `"safe": true` (or the start), and what players see plays again from there. What a step has
done in the world is never done twice. A resumed scene with `when_empty` `end` first waits for
someone to come back. With `end` the scene ends at once and cleans up.

### Steps

| Type | Settings |
| --- | --- |
| `slop_bosses:beam` | A [great beam](BEAMS.md#in-a-scene): `beam`; `from`; `to` or `follow`; `target`, `part`; `hold` |
| `slop_bosses:animation` | `animation`; `target` (the `name` of a placed boss; without it the boss nearest the origin); `seconds` (1); `loop` (false) |
| `slop_bosses:place_entity` | `entity`; `name`; `offset` ([0,0,0]); `yaw` (0); `keep` (`always`): stays, `finished`: only if the scene runs to its end, `never`: removed with the scene. It waits until the place is loaded. A scene doesn't start while the gate `<namespace>:spawn/<entity>` of one of these is closed, and players within 64 blocks see its hint ([gates](../../core/README.md#gates)) |
| `slop_bosses:next_life` | `name`; `offset` ([0,0,0]). Between two [lives of a boss](README.md#lives-and-forms): the next one begins here, and nothing hurts it until the scene is over. Waits until the place is loaded. In a scene played by command it does nothing |
| `slop_bosses:sky` | Cracks, breaks or closes the sky: see [SKY.md](SKY.md) |
| `slop_bosses:shake` | `strength` (0 to 1); `seconds`. Weaker farther from the origin, and off for players who turned shaking off |
| `slop_bosses:title` | `title` (a text component); `subtitle`; `seconds` (3.5); `fade` (0.5) |
| `slop_bosses:sound` | `sound`; `volume` (1); `pitch` (1); `everywhere` (false). Not played for someone who comes more than half a second late |
| `slop_bosses:wait` | `until` (a condition); `limit` in seconds; `on_limit`: `continue` (default) or `end` |

While a `wait` holds, the clock stands, for everyone.

A boss's animation is the boss's own: someone who comes into sight of it in the middle sees it
from its start.

### Conditions

| Type | Settings |
| --- | --- |
| `slop_bosses:player_near` | `radius` around the origin |
| `slop_bosses:entity_gone` | `target`. Needs `"when_removed": "continue"` |

### Triggers

| Type | Settings |
| --- | --- |
| `slop_bosses:dragon_fight_ended` | `first_only` (true). The scene plays in the middle of the island, on top of the exit portal |

## Adding a step type from a mod

The server and the players' games both need the mod. A step is a record with a codec, registered
in the common initializer. Its `run` is called on the server when the clock gets there.

```java
public record ThunderStep(int bolts) implements SceneStep {
    static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("mymod", "thunder");
    static final MapCodec<ThunderStep> CODEC =
            RecordCodecBuilder.mapCodec(i -> i.group(
                            Codec.INT.fieldOf("bolts").forGetter(ThunderStep::bolts))
                    .apply(i, ThunderStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean run(StepContext context) {
        // What it changes in the world.
        return true;
    }
}

SceneSteps.register(ThunderStep.TYPE, ThunderStep.CODEC);
```

What players only see or hear is drawn on their side, from the clock:

```java
ClientScenes.present(ThunderStep.class, (scene, step, late) -> { /* show what is left of it */ });
```

- `duration()`: how long it shows, so that the scene lasts that long.
- `run` returning false holds the clock and calls it again next tick; say so with `mayHold()`.
  `held()` counts the ticks and `data()` is saved with the run, so that work spread over many
  ticks, such as clearing an area, goes on after a restart. When `skipping()`, don't wait for
  something to happen.
- `ended(context, reason)`: take back what should not outlive the scene. The presenter's `stop`
  does the same on the players' side; it is also called for a player who leaves.
- For what is drawn every frame, `ClientScenes.watched()` gives each scene and its `clock`.

Conditions (`SceneConditions.register`) and triggers (`SceneTriggers.register`) are added the same
way. Call `SceneTriggers.fire` when your trigger happens. `Scenes.play` starts a scene from code.
