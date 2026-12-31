"""Write the two branches from each angle in one BossShots session."""
import subprocess

revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
commands = [(0, "revision "+revision), (1, "packs file/sketch"),
            (2, "gamerule doMobSpawning false"), (3, "gamerule doDaylightCycle false"),
            (4, "time set 5000"), (5, "weather clear"), (6, "steady"),
            (7, "gamemode survival @a"), (8, "tp @a 0 -60 0 0 0"),
            (9, 'config slop_combat_client {"trail":0,"shake":0,"stop":0,"sparks":0}'),
            (10, "fill -14 -61 -10 14 -61 14 smooth_stone"), (11, "hud off"),
            (20, "pack sketch on"), (260, "item replace entity @a weapon.mainhand with minecraft:mace"),
            (290, "tick rate 8")]
t = 300
for view, camera in (("side", "-4.5 1.35 0.45 0 1.6 0.45"),
                     ("shoulder", "-2.6 2.6 -3.6 0 1.45 0.6")):
    commands.append((t, "follow "+camera))
    for branch in ("attack", "idle"):
        commands.extend([(t+4, f"film recover/{view}/{branch} 104"),
                         (t+10, "press key.attack 0")])
        if branch == "attack":
            commands.append((t+43, "press key.attack 0"))
        t += 116
commands.extend([(t, "tick rate 20"), (t+2, "config slop_combat_client {}"),
                 (t+4, "pack sketch off"), (t+64, "time set 5000")])
print(";\n".join(f"{i} {s}" for i, s in commands))
