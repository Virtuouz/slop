"""Write three local edit lists next to numbered take directories and RGBA plates."""
from pathlib import Path
import sys


def write(root, name, rows):
    with (root / (name + ".tsv")).open("x", encoding="utf-8") as stream:
        for row in rows:
            print(*row, sep="\t", file=stream)


def recipes(root):
    # Take starts at 640. Resume on timeline time, not the next captured sample.
    write(root, "hold", (
        (f, f"rain/{0 if f < 655 else 15:05}.png", "-", 0, "-", "-", "caption.png")
        for f in range(640, 656)))
    # Both handles begin at 859. Half exposure at 865, fully incoming on 873.
    write(root, "blend", (
        (f, f"stone/{f-859:05}.png", f"grass/{f-859:05}.png",
         round(500 + 500 * (f-865) / (7 if f <= 865 else 8)), "-", "-", "title.png")
        for f in range(859, 873)))
    write(root, "spill", (
        (f, f"court/{f-2546:05}.png", "-", 0, "bars.png",
         f"rim/{f-2546:05}.png" if f in (2548, 2549) else "-", "-")
        for f in range(2546, 2551)))


if __name__ == "__main__":
    recipes(Path(sys.argv[1]))
