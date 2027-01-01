---
name: animation-checks
description: Building and maintaining the measuring scripts that look for faults in Slop animation (gate.py, body, shake, tremble, pulse). Read when your task is to add, tune or test a check, or when the owner found a fault that the checks let through.
---

# Maintaining the checks

First read [combat-animation](../combat-animation/SKILL.md) and [checking](../combat-animation/references/checking.md). The scripts
live in `combat-animation/scripts`.

The measure is the **owner's eye**: a check is good if it names, in the versions that were sent back, the reason they were
sent back for, and leaves the approved ones alone. A check that cries wolf gets ignored.

- **Stop** only for what is broken whatever the style: missing data, trembling, jumping joints, sliding planted feet, a
  weapon that leaves the hand. Everything that depends on the move is a **look**: the author answers it in one line.
- Start from a fault someone saw. Take the rejected version as the test that must fail and an approved one of the same
  weapon as the test that must pass.
- Report four numbers: right reason, wrong reason, missed, false alarm. "Flagged" alone says nothing.
- Keep some verdicts aside before you choose limits, and judge them once. Afterwards they are ordinary tests.
- A limit needs a physical reason or an approved measurement. Never move it to let one take through.
- Spoil a good take on purpose (shift a joint, slide a foot) and see that the check finds it.
- No data, no takes or a crash is a failure, never a pass.
- Say in [checking](../combat-animation/references/checking.md) what is still not measured.
