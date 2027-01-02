"""BossShots multiplayer supervisor. See README.md for the script and report."""
import asyncio
import contextlib
import json
import random
import shutil
import socket
import sys
import tempfile
from pathlib import Path

from baseline import CASES, STAND

HOST = "127.0.0.1"
SIDES = ("Red", "Blue")
OUT = Path("film/duel").resolve()


class Link:
    """One ordered direction. A lost segment holds up everything behind it until retry."""
    def __init__(self, seed):
        self.random = random.Random(seed)
        self.until = 0
        self.profile = None

    def arrival(self, now):
        if not self.profile:
            return now
        rtt, jitter, loss, stats = self.profile
        delay = max(0, rtt / 2 + self.random.uniform(-jitter, jitter))
        stats[0] += 1
        if self.random.random() * 100 < loss:
            stats[1] += 1
            delay += max(200, rtt)
        self.until = max(self.until, now + delay / 1000)
        return self.until

    async def pipe(self, reader, writer):
        queue = asyncio.Queue(1024)
        loop = asyncio.get_running_loop()

        async def receive():
            while data := await reader.read(1460):
                await queue.put((self.arrival(loop.time()), data))
            await queue.put(None)

        task = asyncio.create_task(receive())
        try:
            while item := await queue.get():
                when, data = item
                await asyncio.sleep(max(0, when - loop.time()))
                writer.write(data)
                await writer.drain()
        finally:
            task.cancel()
            writer.close()


async def bridge(port, links, reader, writer):
    server, upstream = await asyncio.open_connection(HOST, port)
    await asyncio.gather(links[0].pipe(reader, upstream), links[1].pipe(server, writer))


def cases(script):
    _, delays, jitter, losses, names = script.split()
    for delay in map(int, delays.split(",")):
        for loss in map(int, losses.split(",")):
            if min(delay, *map(int,jitter.split(",")), loss) < 0 or loss > 100:
                raise ValueError(script)
            for name in names.split(","):
                for amount in jitter.split(","):
                    yield delay, int(amount), loss, name


def prepare(n, name):
    if name in ("motion", "live_motion"):
        commands = ["tick rate 5" if name == "motion" else "tick rate 20", "gamerule doMobSpawning false", "time set noon",
                    "fill -12 -61 -10 12 -61 14 stone_bricks",
                    "tp Red 0.5 -60 0.5 0 4", "tp Blue 4.5 -60 3 90 0",
                    "difficulty normal", "kill @e[tag=pin]",
                    'summon husk 0.5 -60 6.5 {Tags:["pin"],NoAI:1b,Silent:1b,PersistenceRequired:1b}',
                    "effect give @e[tag=pin] resistance infinite 4 true",
                    "attribute @e[tag=pin,limit=1] minecraft:generic.knockback_resistance base set 1",
                    "effect give @a resistance infinite 4 true",
                    "item replace entity Red weapon.mainhand with slop_testbed:rope_dart"]
        (OUT / f"{n}.commands").write_text("\n".join(commands))
        keys = [(t, "attack") for t in (10,17,22,29,33,75,84,93,102,134,143)]
        keys.extend([(51,"slop_combat.ability.1"), (141,"use")])
        (OUT / f"{n}.Red").write_text("\n".join(f"{t} press key.{k} 1" for t,k in sorted(keys)))
        (OUT / f"{n}.Blue").write_text("")
        return
    if name == "pickup":
        commands = ["difficulty normal", "gamerule doMobSpawning false", "gamerule doMobLoot true",
                    "time set midnight", "fill -10 -61 -10 10 -61 10 stone_bricks",
                    "tp Red 0.5 -60 0.5 0 20", "tp Blue 0.5 -60 6.5 180 20",
                    "execute positioned 0.5 -60 3.5 run affix spawn zombie leather swift",
                    "data merge entity @e[type=zombie,limit=1] {NoAI:1b}",
                    'execute as @a at @s run summon item ~ ~ ~ {PickupDelay:45s,Item:{id:"minecraft:rotten_flesh",count:1}}']
        (OUT / f"{n}.commands").write_text("\n".join(commands))
        for side in SIDES:
            (OUT / f"{n}.{side}").write_text("")
        return
    clock = name.startswith("clock_")
    name = name.removeprefix("clock_")
    if clock and name in ("wheel", "vault", "wheel_late", "vault_late"):
        vault = name.startswith("vault")
        jump = 6 if vault else 2
        attack = jump + (9 if name.endswith("_late") else 3)
        # Separate consecutive touchdowns so a prior crater cannot mark the next take.
        z = 12 * (n % 2)
        commands = ["gamerule doMobSpawning false", "gamerule doDaylightCycle false",
                    "time set noon", "fill -12 -61 -12 12 -61 30 stone",
                    f"tp Red 0.5 -60 {z+.5} 0 0",
                    f"tp Blue 5 -60 {z+(5 if vault else 1.25)} 90 6",
                    "item replace entity Red weapon.mainhand with minecraft:mace"]
        keys = ["0 press key.forward 18", "0 press key.sprint 18"] if vault else []
        keys += [f"{jump} press key.jump 1", f"{attack} press key.attack 0"]
        (OUT / f"{n}.commands").write_text("\n".join(commands))
        (OUT / f"{n}.Red").write_text("\n".join(keys))
        (OUT / f"{n}.Blue").write_text("")
        return
    sword = STAND["moves"]["sword_rare"]["main"]
    dagger = STAND["moves"]["dagger"]["main"]
    weapon, _, attacks = CASES["ultra" if name == "ultra" else "sword"]
    defence = {"carry": "0 press key.use 26\n8 press key.slop_combat.ability.2 1",
               "charge": "0 press key.use 26\n6 press key.sprint 6\n8 press key.attack 0",
               "ram": "0 press key.use 50\n8 press key.slop_combat.ability.2 1",
               "wall": "0 press key.use 67\n8 press key.slop_combat.ability.3 1",
               "brace": "0 press key.use 62\n8 press key.forward 12\n23 press key.left 14\n40 press key.back 15",
               "knight": "4 press key.use 20", "guard": "5 press key.use 16", "roll": "5 press key.slop_combat.roll 1",
               "ultra": "", "sword": "", "hammer": "", "dart": "", "hook": "", "closing": "", "shield": "", "staff": "", "recoil": "", "advance": "", "retreat": "", "channel": "", "staff_field": "24 press key.forward 46"}[name]
    blue = dagger if name == "roll" else sword
    commands = ["gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon",
                "fill -10 -61 -10 10 -61 10 stone_bricks", "tp Red 0.5 -60 0.5 0 6",
                "tp Blue 0.5 -60 2.4 180 6", "effect give @a instant_health 1 6 true",
                "item replace entity Red weapon.mainhand with " + STAND["moves"][weapon]["main"],
                "item replace entity Blue weapon.mainhand with " + blue,
                "item replace entity Blue weapon.offhand with " + (dagger if name == "roll" else "air")]
    if name in ("brace", "knight","wall","ram","carry","charge"):
        commands.append("item replace entity Blue weapon.offhand with shield[custom_data={slop_knight:1b}]")
    if name in ("carry", "charge"):
        commands.extend(["difficulty normal", "gamerule doMobLoot false", "kill @e[type=zombie]",
                         'summon zombie 0.5 -60 0.4 {NoAI:1b,IsBaby:0b,PersistenceRequired:1b,ArmorItems:[{},{},{},{id:"minecraft:stone_button",count:1}]}'])
    if name == "wall":
        commands.extend(["tp Red 1.5 -60 4 180 0", "team add cover", "team join cover @a"])
    if name in ("brace","ram","carry","charge"):
        commands.append("tp Red 6 -60 0 0 0")
    if clock:
        # Clear the striking path. Blue looks across it from the side.
        commands.append("tp Blue 4.5 -60 1.5 90 6")
    if name in ("dart", "closing"):
        commands.extend(["item replace entity Red weapon.mainhand with slop_testbed:rope_dart",
                         "tp Blue 0.5 -60 5.5 180 0"])
    if name == "hook":
        commands.extend(["item replace entity Red weapon.mainhand with slop_testbed:rope_dart",
                         "tp Red 0.5 -60 0.5 0 0", "tp Blue 5 -60 5 90 5",
                         "fill -1 -60 10 1 -57 10 stone_bricks"])
    if name in ("staff", "staff_field", "recoil", "advance", "retreat", "channel"):
        commands.extend(["tp Blue 0.5 -60 8.5 180 6",
                         "item replace entity Red weapon.mainhand with slop_magic:staff[minecraft:custom_data={slop_staff_trial:1b}]"])
    if name == "shield":
        commands.extend(["tag Red add shield_test", "team add guards", "team add raiders",
                         "team join guards Red", "team join raiders Blue",
                         "item replace entity Red weapon.mainhand with slop_magic:staff[minecraft:custom_data={slop_staff_trial:1b}]"])
    if name == "staff_field":
        commands.extend(["team add helpers", "team join helpers @a", "tp Blue 1.0 -60 2.75 180 6",
                         "fill -3 -60 6 3 -57 6 polished_deepslate"])
    if name == "hammer":
        commands.append("item replace entity Red weapon.mainhand with minecraft:mace")
        attacks = [0, 8, 22]
    (OUT / f"{n}.case").write_text(name)
    (OUT / f"{n}.commands").write_text("\n".join(commands))
    presses = attacks if name in ("sword", "hammer") else attacks[:1]
    (OUT / f"{n}.Red").write_text("\n".join(
        f"{t-attacks[0]} press key.attack {0 if clock else 1}" for t in presses))
    if name in ("ram","wall","carry","charge"): (OUT / f"{n}.Red").write_text("")
    (OUT / f"{n}.Blue").write_text(defence)
    if name == "hook":
        (OUT / f"{n}.Red").write_text("0 press key.use 1\n7 press key.jump 1")
    if name == "dart":
        (OUT / f"{n}.Red").write_text("0 press key.slop_combat.ability.1 1\n12 press key.attack 1\n23 press key.attack 1")
    if name == "closing":
        (OUT / f"{n}.Red").write_text("26 press key.slop_combat.ability.1 1\n33 press key.use 1\n35 press key.left 2")
    if name == "staff_field":
        (OUT / f"{n}.Red").write_text("0 press key.slop_combat.ability.3 1\n"
                                      "7 press key.slop_combat.ability.2 1\n35 press key.attack 1")
    if name in ("recoil","advance","retreat","channel"):
        action = "0 press key.slop_combat.ability.2 1" if name == "channel" else "0 press key.attack 1"
        if name in ("advance","retreat"):
            key = "forward" if name == "advance" else "back"
            action += "".join(f"\n{at} press key.{key} 9" for at in (10,30,50))
        (OUT / f"{n}.Red").write_text(action)
    if name == "shield":
        (OUT / f"{n}.Red").write_text("0 press key.use 58")
    if name == "staff":
        (OUT / f"{n}.Red").write_text("0 press key.attack 60\n2 press key.forward 13\n"
                                      "16 press key.back 13\n30 press key.left 13\n44 press key.right 13")


async def run(script, java, args):
    rows = list(cases(script))
    motion = all(row[3] in ("motion", "live_motion") for row in rows)
    if motion and all(row[3] == "motion" for row in rows):
        # Also sample at normal server speed with the actual unscaled proxy.
        rows += [(delay, jitter, loss, "live_motion") for delay, jitter, loss, _ in rows]
    pickup = any(name == "pickup" for _, _, _, name in rows)
    clock = all(name.startswith("clock_") for _, _, _, name in rows)
    if not clock and any(name.startswith("clock_") for _, _, _, name in rows):
        raise ValueError("Film clock cases separately")
    hammer = any(name.startswith(("clock_hammer", "clock_wheel", "clock_vault")) for _, _, _, name in rows)
    rush = any(name in ("carry", "charge") for _, _, _, name in rows)
    OUT.mkdir(parents=True, exist_ok=True)
    if (OUT / "request").exists():
        raise FileExistsError("Archive film/duel before running again")
    processes = []
    with tempfile.TemporaryDirectory(dir=".") as temp, contextlib.ExitStack() as stack:
        async def launch(side, port):
            work = Path(temp) / side
            work.mkdir()
            server = side == "server"
            if rush:
                (work / "config").mkdir()
                (work / "config/slop_mob_affixes.json").write_text('{"enabled":false}')
            if hammer:
                packs = "datapacks" if server else "resourcepacks"
                target = work / "world" if server else work
                shutil.copytree(Path(packs)/"sketch", target/packs/"sketch")
            if server:
                (work / "eula.txt").write_text("eula=true\n")
                (work / "server.properties").write_text(
                    f"server-ip={HOST}\nserver-port={port}\nonline-mode=false\nlevel-type=minecraft:flat\n"
                    "level-seed=908\nspawn-protection=0\nview-distance=3\nsimulation-distance=3\n"
                    "difficulty=peaceful\ngenerate-structures=false\nsync-chunk-writes=false\n")
                options = ["nogui"]
            else:
                (work / "options.txt").write_text(
                    "version:3955\nonboardAccessibility:false\nskipMultiplayerWarning:true\n"
                    f"renderDistance:3\nguiScale:1\nenableVsync:false\nmaxFps:{60 if hammer or rush else 30}\n"
                    "pauseOnLostFocus:false\ngraphicsMode:0\ntutorialStep:none\n"
                    + ('resourcePacks:["vanilla","file/sketch"]\n' if hammer else ""))
                if motion:
                    opts = work / "options.txt"
                    opts.write_text(opts.read_text().replace("maxFps:30", "maxFps:90"))
                options = args.copy()
                for option, value in [("--username", side), ("--width", "640" if clock else "480"),
                                      ("--height", "360" if clock else "270")]:
                    options[options.index(option)+1] = value
                options.extend(["--quickPlayMultiplayer", f"{HOST}:{port}"])
            kind = "Server" if server else "Client"
            log = stack.enter_context((OUT / f"{side}.log").open("w"))
            processes.append(await asyncio.create_subprocess_exec(
                *java, "-Xmx1350m", "-XX:ActiveProcessorCount=3",
                "-Dslop.dartTrial=" + str(any(row[3] in ("dart", "hook", "closing", "motion", "live_motion") for row in rows)).lower(),
                f"-Dslop.duel.motion={str(motion).lower()}",
                f"-Dslop.duel.pickup={str(pickup).lower()}",
                f"-Dslop.duel.clock={str(clock).lower()}",
                f"-Dslop.duel.side={side}", f"-Dslop.duel.dir={OUT}",
                "-Dfabric.dli.env="+kind.lower(),
                "-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.Knot"+kind,
                "net.fabricmc.devlaunchinjector.Main", *options, cwd=work,
                stdout=log, stderr=asyncio.subprocess.STDOUT, stdin=asyncio.subprocess.DEVNULL))

        async def wait(file):
            for _ in range(900):
                if any(p.returncode is not None for p in processes):
                    raise RuntimeError(f"Game exited waiting for {file}")
                if (OUT / file).exists() and (OUT / file).read_text():
                    return
                await asyncio.sleep(.2)
            raise TimeoutError(file)

        try:
            with socket.socket() as sock:
                sock.bind((HOST, 0))
                port = sock.getsockname()[1]
            await launch("server", port)
            await wait("listening")
            links = [Link(908+i) for i in range(4)]
            for i, side in enumerate(SIDES):
                pair = links[2*i:2*i+2]
                proxy = await asyncio.start_server(
                    lambda r, w, pair=pair: bridge(port, pair, r, w), HOST, 0)
                stack.callback(proxy.close)
                await launch(side, proxy.sockets[0].getsockname()[1])
                if clock:
                    await wait(side+".ready")
            for side in SIDES:
                await wait(side+".ready")
            for n, (delay, jitter, loss, name) in enumerate(rows, 1):
                print(n, name, delay, jitter, loss, flush=True)
                prepare(n, name)
                stats = [[0, 0] for _ in links]
                for link, counts in zip(links, stats):
                    scale = 4 if name == "motion" else 1
                    link.profile = delay*scale, jitter*scale, loss, counts
                (OUT / "request").write_text(str(n))
                await wait(f"{n}.start")
                await asyncio.sleep(38 if name == "motion" else 11 if name == "live_motion" else 2.55 if name in ("carry", "charge") else 5.4)
                if name == "pickup":
                    for side in SIDES:
                        events = (OUT / f"{side}.tsv").read_text().splitlines()
                        if not any(e.startswith(f"{n}\t") and "\tpickup\t" in e for e in events):
                            raise AssertionError(f"{side} did not render a colliding pickup")
                (OUT / f"{n}.json").write_text(json.dumps([delay, jitter, loss, name, stats]))
            (OUT / "stop").touch()
            await asyncio.wait_for(asyncio.gather(*(p.wait() for p in processes)), 45)
            if any(p.returncode for p in processes):
                raise RuntimeError("Game failed during shutdown")
        finally:
            for p in processes:
                if p.returncode is None:
                    p.kill()
                    await p.wait()


if __name__ == "__main__":
    split = sys.argv.index("--")
    asyncio.run(run(sys.argv[1], sys.argv[2:split], sys.argv[split+1:]))
