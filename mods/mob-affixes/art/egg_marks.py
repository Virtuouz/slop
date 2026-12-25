"""The small marks on the spawn eggs: 1 to 4 pips for Leather to Diamond, a crown for Netherite, a
star for Nether Star, and a skull for Slop Bosses. Run from anywhere; needs only Python."""

import struct
import zlib
from pathlib import Path

MODS = Path(__file__).resolve().parents[2]
OUTLINE = (12, 10, 14)


def png(path, pixels):
    rows = b"".join(
        b"\0" + b"".join(bytes(pixels.get((x, y), (0, 0, 0, 0))) for x in range(16))
        for y in range(16)
    )

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(rows, 9))
        + chunk(b"IEND", b"")
    )


def mark(path, shape, left, top, color, light):
    """Draws a shape of # and + (lighter) with a dark outline around it."""
    drawn = {
        (left + x, top + y): light if c == "+" else color
        for y, row in enumerate(shape)
        for x, c in enumerate(row)
        if c != "."
    }
    pixels = {}
    for x, y in drawn:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                    pixels[x + dx, y + dy] = (*OUTLINE, 255)
    pixels.update({at: (*rgb, 255) for at, rgb in drawn.items()})
    png(path, pixels)


def main():
    affixes = MODS / "mob-affixes/src/main/resources/assets/slop_mob_affixes/textures/item"
    # The name colors of the tiers.
    pips = [
        ("leather", (85, 255, 85), (190, 255, 190)),
        ("gold", (255, 255, 85), (255, 255, 200)),
        ("iron", (180, 180, 180), (240, 240, 240)),
        ("diamond", (85, 255, 255), (210, 255, 255)),
    ]
    for count, (tier, color, light) in enumerate(pips, start=1):
        shape = [".".join(["+#"] * count), ".".join(["##"] * count)]
        width = len(shape[0])
        mark(affixes / f"egg_mark_{tier}.png", shape, 15 - width, 13, color, light)
    crown = ["#..#..#", "##.#.##", "#+###+#", "#######"]
    mark(affixes / "egg_mark_netherite.png", crown, 8, 11, (190, 24, 24), (255, 130, 110))
    star = ["...#...", "...#...", "..#+#..", "##+++##", "..#+#..", "...#...", "...#..."]
    mark(affixes / "egg_mark_nether_star.png", star, 8, 8, (255, 85, 255), (255, 220, 255))
    skull = [".#####.", "#######", "#..#..#", "###.###", ".#.#.#."]
    bosses = MODS / "bosses/src/main/resources/assets/slop_bosses/textures/item"
    mark(bosses / "egg_mark_boss.png", skull, 8, 10, (232, 220, 190), (255, 250, 235))


main()
