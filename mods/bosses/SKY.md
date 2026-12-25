# The sky that breaks

The sky is a pane. A first blow leaves a web of bright cracks, a second a hole with a night full of
stars behind it, and the pieces turn and fall: sky on one side, night on the other. It can close
again, slowly or at once. It works in every dimension, and a small one can hang in the air.

The cracks are made from a seed, so that all players see the same, and what is seen follows from
when the blows fell, so that someone who comes late sees the current state. Players who turned on
"Hide Lightning Flashes" get no swell of light, dimmer lines and cracks that grow slowly.

## In a scene

The step `slop_bosses:sky` (see [SCENES.md](SCENES.md)). `slop_bosses:sky_break` is a ready scene to
look at: `/slop_bosses scene play slop_bosses:sky_break`.

```json
{"at": 1, "type": "slop_bosses:sky", "effect": "crack", "yaw": 180, "elevation": 40, "seed": 7},
{"at": 5, "type": "slop_bosses:sky", "effect": "break"},
{"at": 17, "type": "slop_bosses:sky", "effect": "close", "seconds": 6}
```

| Setting | Default | Meaning |
| --- | --- | --- |
| `effect` | | `crack`, `break` or `close` |
| `name` | `sky` | Which break this is, when a scene has several |
| `yaw` | 180 | Compass direction to it, as an entity's yaw: 0 south, 90 west, 180 north |
| `elevation` | 40 | Degrees above the horizon |
| `size` | 52 | From its middle to the end of the cracks, in degrees (in the air: blocks, 2) |
| `offset` | none | In the air instead, at this distance from the scene's origin |
| `seed` | 1 | Another seed, other cracks |
| `color` | none | `"#rrggbb"`: a plain color behind the hole instead of the stars |
| `layer` | none | What else is behind the hole, see below |
| `seconds` | 6 | How long closing takes; 0 is at once |

The place and looks come from the first step of a name; later ones only need `effect` (and
`seconds`). Breaking what was never cracked cracks it in the same moment. A scene that ends takes
its sky with it, fading over a second and a half: give it a `length` for as long as the hole should
stay. While a `wait` holds the clock, the pieces hang where they are.

## From code

```java
SkyBreak hand = SkyBreaks.open(level, SkyPane.inAir(at, yaw, 1.5F, seed), at, 64);
hand.breakOpen();   // or crack() first
hand.close(40);     // heals in 2 s and is gone; remove() takes it at once
```

`SkyPane.inSky(yaw, elevation, size, seed)` makes one in the sky. A break made from code is not
saved: after a restart its owner makes it again. `/slop_bosses sky crack|break|air|close|clear` tries
it out.

## Behind the hole

A mod draws there, such as an eye that looks at players, by registering a layer in its client
initializer. It is seen only through the hole.

```java
SkyLayers.register(ResourceLocation.fromNamespaceAndPath("mymod", "eye"), frame -> {
    // frame.matrix(): origin at the middle of the break, x right, y up, z toward the player,
    // 1 = the pane's radius. Draw at a z below 0.
});
```

A layer is not drawn for a break in the air, or with a shader pack.

## Clouds

While a break in the sky is there, the clouds of the players who see it are gone: they fade out as
the sky cracks and back in once it has closed, or its scene has ended or was stopped. A break in the
air leaves them. This holds for the game's clouds and Sodium's. Clouds that a shader pack draws
itself stay.

## Shader mods and Sodium

The breaks of the sky are drawn right after the game's sky with the game's own shaders, so the
world is in front of them. With Sodium nothing changes. With a shader pack in use
(Iris) they are drawn after the world, beyond the farthest blocks, in plain colors: the night
behind is one color with its bright stars, and there is no layer.
