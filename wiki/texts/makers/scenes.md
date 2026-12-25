title: Scenes
state: done
issues: 169

A scene is a list of steps on a timeline, for the entrance of a boss or another big moment. Everyone near sees the same, also those who come late. It is a part of [Slop Bosses](/mods/bosses/) today and is [to move into the core](https://github.com/Virtuouz/slop/issues/221).

{{scene mods/bosses/src/gametest/resources/data/slop_bosses_test/slop_scene/trial.json}}

The file is `data/<pack>/slop_scene/<name>.json`, and `/slop_bosses scene play` plays it:

{{example mods/bosses/src/gametest/resources/data/slop_bosses_test/slop_scene/trial.json}}

- `at` is in seconds. While a `wait` holds, the clock stands still for everyone.
- After a restart, the scene goes on from the last step marked `"safe": true`. What a step has done in the world is never done twice.
- Players keep control of their view all the time.
- A mod can add kinds of steps.
