title: Jobs beside the server
state: done
issues: 217

A long calculation must not hold up the server. A job copies what it needs, calculates on a thread of its own, and brings the result back.

{{diagram jobs}}

{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/JobsGameTest.java from Jobs.job("slop_core", "steps")}}

- **Copy** and **apply** run on the server. **Calculate** doesn't, so it must not touch the world.
- The result is dropped if nobody wants it any more: the mob is gone, the chunk is no longer loaded, or the player has left. `.wanted(…)` says so.
- With `.key(…)` a newer job replaces an older one that still waits.
- Results come back in the order the jobs were given.
- At most two threads work, and at most 256 jobs wait, 64 for each mod. The mods take turns.
- `/slop perf report` shows how many of each ran, and how long.

While you develop, a job that takes the world or a mob along is refused, as that would sooner or later break something.

Work that has to stay on the server, such as placing blocks, can't be a job. [Sharing its time fairly](https://github.com/Virtuouz/slop/issues/248) is planned.
