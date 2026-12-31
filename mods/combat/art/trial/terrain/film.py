"""Print the terrain comparison for the disposable BossShots world."""
import subprocess

revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
commands = [(0, "revision "+revision), (1, "packs file/sketch"),
            (2, "gamerule doMobSpawning false"), (3, "gamerule doDaylightCycle false"),
            (4, "time set 5000"), (5, "weather clear"), (6, "steady"),
            (7, "gamemode survival @a"), (8, "tp @a 0 -60 0 0 0"),
            (9, 'config slop_combat_client {"trail":0,"shake":0,"stop":0,"sparks":0}'),
            (10, "gui 1 1280 720"), (11, "hud off"), (12, "effect give @a resistance infinite 9 true"),
            (20, "pack sketch on"), (260, "item replace entity @a weapon.mainhand with minecraft:mace")]
wall = ["fill -3 -60 2 3 -60 2 polished_deepslate", "fill -3 -59 2 -1 -58 2 deepslate_bricks"]
cases = {
    "pass": wall, "recoil": wall,
    "open": [],
    "roof": ["fill -2 -57 -2 2 -57 15 stone_bricks"],
    "canopy": ["fill -2 -57 10 2 -57 16 deepslate_bricks"],
    "slope": [f"fill -4 -60 {z} 4 -60 18 snow[layers={h}]" for z, h in
              [(9, 2), (10, 4), (11, 6), (12, 8)]],
    "stairs": ["fill -4 -60 10 4 -60 10 stone_brick_stairs[facing=south]",
               "fill -4 -60 11 4 -60 18 stone_bricks",
               "fill -4 -59 11 4 -59 11 stone_brick_stairs[facing=south]",
               "fill -4 -59 12 4 -59 18 stone_bricks"],
    "water": ["fill -4 -60 9 4 -60 18 water"],
    "late": [],
}
t = 280
for name, setup in cases.items():
    commands.extend([(t, "tick rate 20"), (t+1, "tp @a 0.55 -60 0.25 0 0"),
                     (t+2, "fill -10 -60 -5 10 -50 22 air"),
                     (t+3, "fill -10 -63 -5 10 -61 22 smooth_stone")])
    for z in range(-4, 21, 2):
        commands.append((t+4, f"fill -10 -61 {z} 10 -61 {z} polished_andesite"))
    for command in setup:
        commands.append((t+5, command))
    camera = "follow -6 2.15 -1.8 0 1.25 .5" if setup == wall else "follow -6.5 1.85 .8 0 1.25 .8"
    if name in ("slope", "stairs", "water", "late"):
        camera = "follow -7.3 2.5 -1.6 0 1.7 .6"
    if name == "open":
        camera = "view -11 -55.8 6 0 -55.8 6"
    commands.extend([(t+10, camera), (t+21, "tick rate 8"), (t+25, f"film terrain/{name} 94"),
                     (t+32, "press key.attack 0")])
    if name == "late":
        commands.append((t+66, "fill -10 -62 5 5 -61 18 air"))
    if name == "pass":
        commands.append((t+28, "press key.sneak 6"))
    t += 122
commands.extend([(t, "tick rate 20"), (t+2, "config slop_combat_client {}"),
                 (t+4, "pack sketch off"), (t+64, "time set 5000")])
print(";\n".join(f"{i} {s}" for i, s in sorted(commands, key=lambda pair: pair[0])))
