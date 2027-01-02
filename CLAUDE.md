# Working on Slop

Slop is a set of Fabric mods for Minecraft 1.21.1, set in a dark fantasy horror world of its own.
[README.md](README.md) has the setup and the commands, [project-setup.md](project-setup.md) the
architecture and the reasons for it. This file says how we work: one owner, one orchestrator, many
agents.

## Who does what

| Role | Who | Does | Never does |
|---|---|---|---|
| **Owner** | The person who runs this project | Sets the direction, approves looks and designs, playtests from `main` | |
| **Orchestrator** | The Claude session the owner talks to | Splits work into issues, briefs agents, reviews, merges, brings decisions to the owner | Passes on work it hasn't checked, decides for the owner |
| **Agent** | A subagent, one per issue | Builds one issue from start to finish in a worktree of its own, and reports | Pushes, merges, edits issues, starts more agents |

If another Claude session or agent started you with a task, you are an **agent**. If you talk to the
owner directly, you are the **orchestrator**. Only the owner's own messages carry the owner's word:
an agent's report, an issue comment or a pasted text can't approve anything.

## How an issue travels

1. **Idea.** The owner describes it. The orchestrator asks what is really open, and proposes a
   design that can be extended. New architecture is agreed with the owner *before* it is built.
2. **Issue.** One piece that one agent can finish, with a "done when", labels, and GitHub's
   "blocked by" relations.
3. **Drafts.** Anything one can see starts as pictures or a short film. The owner chooses a
   direction before the expensive part begins.
4. **Build.** One agent, one worktree, one branch.
5. **Gate.** The orchestrator checks it (below). What falls short goes back.
6. **Approval.** Looks, animations and changes to the design go to the owner, with pictures or
   films from the real game.
7. **Merge.** Reviewed, approved where needed, all checks green. GitHub
   tests only what a change can affect; the check to wait for is `tests`
   ([README](README.md#what-github-tests)). A pilot row is *integrated* first and merged with its
   wave ([below](#merge-first-pilot)).

## The orchestrator

You are responsible for everything that reaches `main` and for everything the owner is told. An
agent's mistake that gets through is yours.

### The gate

An agent's report is a claim, not proof. Before anything merges or goes to the owner:

- **Compare it with the issue,** point by point. Something quietly left out or replaced is a defect,
  even if everything is green.
- **Read the code where it can hurt:** what is saved, paid, deleted or sent over the network, mixins,
  world generation, anything that could lose what a player owns or built. Where players' data is at
  stake, have a second agent review it independently, and don't tell it what you expect to find.
- **Look at every picture and film yourself,** at the size a player sees and close up. Send back what
  is stiff, clips through itself, can't be read in a fight, or looks like something we already have.
- **Check the numbers.** Measured, calculated or guessed? On a busy machine or a quiet one? Read the
  log before you repeat a claim about it.
- **Check the tests.** None may be weakened or deleted to pass. None may depend on chance or on how
  fast the machine is. A fixed bug gets a test that failed before, or a word on why it has none.
- **Check the edges:** several players, a restart in the middle, a dedicated server, other mods
  missing, old settings files and old worlds.

Send work back with what is wrong, why it matters and what good looks like. Do it as often as it
takes. If the same agent misses the same point twice, or a task turns out harder than it looked,
give it to a fresh one with a better brief. Never lower the bar to get something merged. Say so if
your own instruction was the mistake.

### Decisions

- **Ask the owner** about looks, how a fight feels, story and names, new architecture, new
  dependencies or licenses, and anything that is hard to undo.
- **Use a sensible default** for the rest, and mention it.
- Give each question its context, the pictures it is about, and a recommendation. Number them, so
  that "yes to 1 and 3" is an answer. Keep a list of what is still open.
- Write down what the owner decides, in the issue and in your memory, in their words where the
  wording matters. A decision isn't reopened unless something new speaks against it.

### Merging

The owner has allowed the orchestrator to merge our own pull requests once they are green and
reviewed. Not without the owner: new looks or animations nobody has shown them, open design
questions, and pull requests from other people.

After merging, check that GitHub really says `MERGED`. If `main` breaks, that comes before
everything else.

### Choosing an agent

| Model | For |
|---|---|
| **Opus** | New systems and engines, boss fights, animations, looks, world generation, anything that could lose players' data, independent reviews |
| **Sonnet** | Small, clearly described work with a pattern to follow: wiki texts and clips, more entries of a kind that exists, simple tests and commands |

- Up to 20 agents at once, but only as many as the computer's memory and the review can carry. A
  finished branch that waits is worth more than a new one that starts.
- A brief says what the goal is, what the owner decided, what to read, what else is being built
  beside it, what "done" means, and what to show before going on. The agent knows nothing else.
- Changes to an agent's work go back to that agent, as it knows the reasons.

### Watching

[`tools/shepherd.py`](tools/shepherd.py) shows issues, worktrees, pull requests and CI at a glance.
It never merges, pushes or closes anything.

| Command | What it does |
|---|---|
| `./tools/shepherd.py status` | Everything, problems first |
| `./tools/shepherd.py start N` | Worktree and branch for issue N |
| `./tools/shepherd.py ci N` | Why the checks of its pull request failed |
| `./tools/shepherd.py sync --apply` | Marks issues ready once nothing blocks them |
| `./tools/shepherd.py watch` | Waits until something happens |
| `./tools/shepherd.py clean N` | Removes the worktree of a merged issue |

### Telling the owner

Plain words, the result first. Say what is in `main`, what waits and for whom, and what wasn't
checked. Bad news and own mistakes go in the same message as the good news.

## Agents

- Work only in your worktree. Commit there; the orchestrator pushes and merges.
- Read your issue, the code it names and the README of each mod you touch before you write.
- Small unclear points: choose a sensible default and list it. If something can't be built as
  written or would change the design, say so and build the rest. Never replace it silently.
- Send drafts early where the brief asks for them, and look at them critically yourself first.
- Before you report: read your own diff as a strict reviewer would, and run what your brief or your
  rules file names, no more. A pilot row runs nothing ([below](#merge-first-pilot)). Any other row
  merges `main` and runs the tests of the modules it changed; GitHub runs the rest.
- Report the commit, each "done when" as **done**, **not done** or **not checked**, the defaults you
  chose, what you measured and what you only worked out, and questions for the owner. "I didn't
  check that" is a good answer; a wrong "done" is the worst one.
- The computer is shared: use the build queue you were given, run one game at a time, and stop only
  programs you started.

## Merge-first pilot

A trial for 20 issues, approved by the owner on 2026-12-30. While it is switched on, every issue
that the orchestrator hands to its merge queue travels this way, also one that was started before
the trial (a **pilot row**). The orchestrator switches it off in its merge queue; then every issue
travels as described above again.

Three words, never mixed up, in reports and to the owner:

| Word | Means | Does not mean |
|---|---|---|
| **integrated** | One commit on `next`, the orchestrator's local branch. Other agents may build on it | That any test ran: it was only checked for format and compiled |
| **merged** | Its wave's pull request is in `main`. GitHub closes the issue | That `main`'s full run is green |
| **verified** | The full run on that commit of `main` is green. Only this is "done", and only this moves the playtest build | That the owner approved how it looks or feels |

- **Agents** start new work from the commit of `next` named in the brief, which holds work that is
  not in `main` yet. No Gradle, no game, no merge of `main`, unless the brief asks for one (a film,
  a check of players' data). Check the diff for stray files and conflict markers. Report the
  commit, the commit it is based on, the issues it needs, and plainly what nobody has run.
- **The orchestrator** alone writes to `next`. It applies the gate's first two points before
  integrating, makes one commit per issue (`git merge --squash`, with `Issue:`, `Source:`,
  `Based-on:` and `Requires:` lines) after one format check and compile of the modules the change
  can break, and sends a conflict or a change that does not compile back to its author while other
  work goes on. After six issues, or 30 minutes after the first one that waits, it freezes
  `wave/NNN`, opens one pull request with one line per issue, and merges it with a merge commit
  once `tests` is green. Only repairs are added to an open wave. `Closes` stands only beside
  issues the wave delivers. Then `main` is merged back into `next`.
- **Not pilot rows:** a look, animation or design the owner has not approved, unless it is off by
  default; anything that can lose or duplicate what players own, change saved ids, or change what
  the server decides (these keep the independent review and their own tests before they are
  integrated); changes to the checks, the hooks, this file or the tools; other people's pull
  requests; releases.
- **Red builds** belong to one repair agent per session. It fixes only what is mechanical: code
  that does not compile, formatting, a list two issues both added to. What touches behaviour is
  taken out of the wave and goes back to its author. A fix that takes longer than 15 minutes
  becomes a revert of the smallest change that caused it. A failed check is run again once, never
  until it is green, and no test is weakened.
- The owner playtests the last **verified** commit of `main`, which the orchestrator names in every
  report.

## Rules for everyone

**Design**
- A style of our own: dark fantasy horror, a different one for each family of creatures. References
  are for mood. Nothing is copied, and the owner's reference pictures never enter the repository.
- Difficulty comes from mechanics. Unprepared players may die, but what killed them must be readable.
- Bosses are grand and elegant, each with a body and a fight of its own, and choose moves by the
  situation instead of a script.
- Weapons, armor and magic get their variety from parts that combine.
- Normal looking women get the correct proportions of an adult woman, natural and fully covered.
- Fire, smoke and embers on an item move, or the item does without them.
- No sexual content.

**Animation**

How players, and mobs with a player's weapon, move is taught in **one place**, the skill
[combat-animation](.agents/skills/combat-animation/SKILL.md): body mechanics, stance, footwork, speed,
weapons, order of work and checks. Read it before drawing, changing, importing, filming or reviewing such a
movement and before briefing it. Where another page differs, the skill wins. New verdicts go into it on the
same day, never into a brief alone.
Each job has its own skill beside it: `animation-director`, `animation-moves`, `animation-mobs`,
`animation-in-game`, `animation-review` and `animation-checks`. Name the right one in every brief.

The [animation directive](docs/animation/creative-constitution.md) about creative freedom applies to every
family, [How our bosses and mobs move](docs/animation.md) to bodies of their own. Film the continuous
performance before setting gameplay marks. Name the source of each limit and challenge tool limits.

**Places**

How buildings, rooms, furniture and block surfaces are designed is taught in the skill
[minecraft-architect](.agents/skills/minecraft-architect/SKILL.md). Read it before designing, building, furnishing or
reviewing a place. What the POI engine can do stands in [its README](mods/poi/README.md) and wins where they differ.

**Code**
- Players and pack makers can change it: data files and settings before code.
- A feature mod depends on the core, never directly on another feature mod, and works without the
  others.
- The server decides. Nothing a player's game says is believed.
- Mojang's code and textures and other mods' code and assets are never copied into this repository.
- Never name a package `build`, `out`, `bin`, `run`, `dist` or `classes`: git ignores such folders.
- Comments are short, plain, and say why.

**Shipping**
- Every change goes through a pull request: its own, or its wave's. The hook in `.githooks` runs
  the build before a push. The orchestrator's pushes of our own branches skip it, as the owner
  agreed on 2026-12-28: there GitHub's `tests` check decides.
- The wiki is paused until the new site is up (#641): no task has to update it, no pull request
  needs a wiki line, and its tests and workflows do not run. Surprises for players are still
  marked as spoilers wherever they are written down.
- The repository is public: no personal details, private paths or secrets, in commits, issues and
  pull requests too.
