#!/usr/bin/env python3
"""Writes the data packs of families of places from their family.py.

    python3 tools/poi/build.py [name ...]     all of mods/poi/src/test/resources/families without a name
    python3 tools/poi/build.py --check        only says whether the packs are what the sources give

Each file of a pack is listed with its SHA-256 in manifest.json. A file that somebody changed by hand stops the build
with K-204: move the change to the source, or delete the file.
"""

import json
import runpy
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
import poi_kit as kit  # noqa: E402


def build(folder, check):
    family = runpy.run_path(str(folder / "family.py"), init_globals={"FOLDER": folder})["family"]
    family.raw("pack.mcmeta", {"pack": {"pack_format": 48, "description": family.brief["title"]}})
    pack, listed = folder / "pack", folder / "manifest.json"
    old = json.loads(listed.read_text())["files"] if listed.exists() else {}
    found = {f.relative_to(pack).as_posix() for f in pack.rglob("*") if f.is_file()} if pack.exists() else set()
    touched = [f for f in sorted(found) if old.get(f) != kit.sha((pack / f).read_bytes())]
    if touched:
        raise kit.KitError("K-204", f"{folder.name}: changed by hand, not by family.py: {', '.join(touched)}")
    new = {path: kit.sha(data) for path, data in sorted(family.files.items())}
    manifest = (json.dumps({"kit": kit.VERSION, "source": kit.sha((folder / "family.py").read_bytes()),
                            "files": new}, indent=2) + "\n").encode()
    if check:
        if not listed.exists() or listed.read_bytes() != manifest or found != set(new):
            raise kit.KitError("K-207", f"{folder.name}: the pack isn't what family.py gives; run build.py")
        return
    for path in found - set(new):
        (pack / path).unlink()
    for path, data in family.files.items():
        (pack / path).parent.mkdir(parents=True, exist_ok=True)
        (pack / path).write_bytes(data)
    listed.write_bytes(manifest)
    print(f"{folder.name}: {len(new)} files")


def main():
    names = [a for a in sys.argv[1:] if a != "--check"]
    folders = [kit.FAMILIES / n for n in names] or sorted(f.parent for f in kit.FAMILIES.glob("*/family.py"))
    try:
        for folder in folders:
            build(folder, "--check" in sys.argv)
    except kit.KitError as error:
        sys.exit(str(error))


if __name__ == "__main__":
    main()
