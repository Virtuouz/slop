# Slop Core

The library the Slop mods share. The jar of every mod that uses it contains it. Alone it changes
nothing a player notices.

It has config files with `/slop reload`, the interfaces through which mods meet without knowing each
other (`api.combat`, `api.loot`), the world's memory (`api.memory`) and jobs (`api.jobs`).

## Jobs: heavy work beside the server thread

A job has three steps: **copy** what is needed on the server thread, **calculate** on one of the
core's own threads without touching the world, and **apply** the result on the server thread.

```java
Jobs.job(MOD_ID, "paths")
        .key(mob.getUUID())                   // a newer job with this key replaces the older
        .wanted(Wanted.alive(mob))            // also loaded(level, chunk) and online(player)
        .copy(() -> new Around(...))          // a record that implements Snapshot
        .calculate((around, cancel) -> ...)
        .apply(result -> ...)
        .submit(server);                      // false if it wasn't taken
```

- A result that is no longer wanted is dropped, and so is everything when the server stops, which
  doesn't wait for the threads.
- Results of one mod and name are applied in the order the jobs were submitted. In which tick
  depends on the machine.
- One or two threads at low priority, and at most 256 waiting jobs, 64 of one mod. Mods take turns.
- An error is logged with the mod and the job's name and ends only that job.
- `/slop perf report` shows each job's numbers waiting, running, done, dropped, refused and failed,
  and its time as the part `job: <name>`.
- In a development environment a level, chunk or entity in the snapshot or among the lambda's
  captured values is refused. `Jobs` says what that check can't see.

Work that must stay on the server thread, such as changing blocks, is not for jobs.

## The world's memory

Mods send **signals** about what happened. Data files say which signal is remembered as which
**fact**. A fact has a count, and the game time in ticks of the first and the last time. One that
nobody recorded has a count of 0: asking for it never fails.

Each fact exists for the whole world, which is what progress goes by, and each player has a record
of their own with what they took part in. Both are saved with the world, on the overworld, so they
are the same in every dimension. Facts stay when the mod that made them is removed.

### Sending a signal

On the server thread:

```java
Signals.send(
        server,
        new Signal(
                ResourceLocation.fromNamespaceAndPath("slop_events", "event_ended"),
                Map.of("event", "slop_events:blood_moon", "outcome", "survived"),
                players)); // who took part, online or not
```

Then add a file that says what to remember, here
`data/slop_events/slop_fact/survived.json`:

```json
{
  "signal": "slop_events:event_ended",
  "where": { "outcome": "survived" },
  "facts": ["slop_events:survived/{event.path}"]
}
```

| Field | Meaning |
|---|---|
| `signal` | Which signal |
| `where` | Values it must have. Left out, every one matches |
| `facts` | The facts to record. `{name}` is the signal's value of that name; `{name.namespace}` and `{name.path}` are the two halves of an ID |
| `to` | `both` (the default), `world` or `players` |

A signal records each fact once, however many files name it. A data pack replaces a file by having
one at the same path; `"facts": []` switches it off. A broken file is named in the log and left out.

A mod may also record facts from code:

```java
Facts.world(server).record(id);          // once more
Facts.player(server, uuid).set(id, 3);   // or clear(id)
Fact fact = Facts.world(server).get(id); // happened(), count(), first(), last()
```

`Signals.SENT` tells listeners about every signal, after its facts are recorded.

### What is sent now

`slop_core:boss_died`, with the values `source` and `boss` (the entity type):

| Sent by | `source` | Facts |
|---|---|---|
| The core, for the Ender Dragon. Also `first`: `true` or `false` | `minecraft` | `minecraft:slain/ender_dragon` |
| Slop Bosses | `slop_bosses` | `slop_bosses:slain/<boss>` |
| Mob Affixes, for minibosses. Also `rank`: `netherite` or `nether_star` | `slop_mob_affixes` | `slop_mob_affixes:slain/<namespace>/<mob>` and `.../<mob>/<rank>` |

Everyone in a boss's fight takes part, also those who are dead or gone when it falls, and so does
whoever landed the last hit. A boss or miniboss that dies with no player in its fight counts for
nobody. For the dragon it is everyone who hurt it and everyone at the island when it dies.

If a world's dragon was slain before the core kept count, the world gets the fact when the server
starts. Nobody's own record does, as the game doesn't say who fought.

### Commands

For operators:

| Command | What it does |
|---|---|
| `/slop facts list` | The world's facts |
| `/slop facts set <fact> [count]` | Sets how often it happened, 1 if not given |
| `/slop facts clear <fact>` | Forgets it |
| `/slop facts player <players> list\|set\|clear ...` | The same for players' own records, also of those who are offline |

The dragon's fact comes back at the next start if the game still knows the dragon was slain.
