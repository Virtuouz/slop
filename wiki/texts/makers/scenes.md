title: Scenes
state: done
issues: 169

A scene is a list of steps on a timeline, for the entrance of a boss or another big moment. Everyone nearby sees the same moment, including players who arrive late.

[Slop Core](/mods/core/) runs scenes. It can place an entity, play a sound, show a title or wait for a condition. These steps keep their `slop_bosses:` names even without Slop Bosses. Existing packs and saved scenes keep working.

For a temporary background use a `slop_core:sky` step. Give it a `sky` ID and a duration in `ticks`. The optional `stage` starts at zero. Set `sunrise` to `true` for a look that fades at dawn. The client needs the mod that draws that look. A sky break appears in front of it.

[Slop Bosses](/mods/bosses/) adds the scene commands, camera shake, beams, sky breaks and boss animations. This example uses it.

{{scene mods/bosses/src/gametest/resources/data/slop_bosses_test/slop_scene/trial.json}}

The file is `data/<pack>/slop_scene/<name>.json`, and `/slop_bosses scene play` plays it:

{{example mods/bosses/src/gametest/resources/data/slop_bosses_test/slop_scene/trial.json}}

- `at` is in seconds. While a `wait` holds, the clock stands still for everyone.
- After a restart, the scene goes on from the last step marked `"safe": true`. What a step has done in the world is never done twice.
- Players keep control of their view all the time.
- A mod can add kinds of steps.
