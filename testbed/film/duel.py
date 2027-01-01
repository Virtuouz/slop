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
            if min(delay, int(jitter), loss) < 0 or loss > 100:
                raise ValueError(script)
            for name in names.split(","):
                yield delay, int(jitter), loss, name


def prepare(n, name):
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
    sword = STAND["moves"]["sword_rare"]["main"]
    dagger = STAND["moves"]["dagger"]["main"]
    weapon, _, attacks = CASES["ultra" if name == "ultra" else "sword"]
    defence = {"guard": "5 press key.use 16", "roll": "5 press key.slop_combat.roll 1",
               "ultra": "", "sword": "", "hammer": ""}[name]
    blue = dagger if name == "roll" else sword
    commands = ["gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon",
                "fill -10 -61 -10 10 -61 10 stone_bricks", "tp Red 0.5 -60 0.5 0 6",
                "tp Blue 0.5 -60 2.4 180 6", "effect give @a instant_health 1 6 true",
                "item replace entity Red weapon.mainhand with " + STAND["moves"][weapon]["main"],
                "item replace entity Blue weapon.mainhand with " + blue,
                "item replace entity Blue weapon.offhand with " + (dagger if name == "roll" else "air")]
    if clock:
        # Clear the striking path. Blue looks across it from the side.
        commands.append("tp Blue 4.5 -60 1.5 90 6")
    if name == "hammer":
        commands.append("item replace entity Red weapon.mainhand with minecraft:mace")
        attacks = [0, 8, 22]
    (OUT / f"{n}.commands").write_text("\n".join(commands))
    presses = attacks if name in ("sword", "hammer") else attacks[:1]
    (OUT / f"{n}.Red").write_text("\n".join(
        f"{t-attacks[0]} press key.attack {0 if clock else 1}" for t in presses))
    (OUT / f"{n}.Blue").write_text(defence)


async def run(script, java, args):
    rows = list(cases(script))
    pickup = any(name == "pickup" for _, _, _, name in rows)
    clock = all(name.startswith("clock_") for _, _, _, name in rows)
    if not clock and any(name.startswith("clock_") for _, _, _, name in rows):
        raise ValueError("Film clock cases separately")
    hammer = any(name == "clock_hammer" for _, _, _, name in rows)
    OUT.mkdir(parents=True, exist_ok=True)
    if (OUT / "request").exists():
        raise FileExistsError("Archive film/duel before running again")
    processes = []
    with tempfile.TemporaryDirectory(dir=".") as temp, contextlib.ExitStack() as stack:
        async def launch(side, port):
            work = Path(temp) / side
            work.mkdir()
            server = side == "server"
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
                    "renderDistance:3\nguiScale:1\nenableVsync:false\nmaxFps:30\n"
                    "pauseOnLostFocus:false\ngraphicsMode:0\ntutorialStep:none\n"
                    + ('resourcePacks:["vanilla","file/sketch"]\n' if hammer else ""))
                options = args.copy()
                for option, value in [("--username", side), ("--width", "640" if clock else "480"),
                                      ("--height", "360" if clock else "270")]:
                    options[options.index(option)+1] = value
                options.extend(["--quickPlayMultiplayer", f"{HOST}:{port}"])
            kind = "Server" if server else "Client"
            log = stack.enter_context((OUT / f"{side}.log").open("w"))
            processes.append(await asyncio.create_subprocess_exec(
                *java, "-Xmx1350m", "-XX:ActiveProcessorCount=3",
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
                    link.profile = delay, jitter, loss, counts
                (OUT / "request").write_text(str(n))
                await wait(f"{n}.start")
                await asyncio.sleep(5.4)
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
