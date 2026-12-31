"""Give the staged hammer the same boxes as the kit's study model."""
import argparse
import json
from pathlib import Path


def volumes(study, slam):
    length = study["length"]
    head_start = study["head"][0] / study["head"][1]
    for start, end, width, depth, _, across in study["parts"]:
        box = dict(min=[-depth*length/2, (across-width/2)*length, start*length],
                   max=[depth*length/2, (across+width/2)*length, end*length])
        if end <= head_start:
            box["power"] = .35
        elif slam:
            box["slam"] = dict(radius=2, height=.5, power=.5)
        yield box


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("study", type=Path)
    parser.add_argument("profile", type=Path)
    args = parser.parse_args()
    study = json.loads(args.study.read_text())
    profile = json.loads(args.profile.read_text())
    if study["item"] != "mace":
        parser.error("expected the hammer study")
    for node in profile["rules"]["nodes"].values():
        for name, stroke in node["blows"].items():
            if stroke["surface"] == "head" and stroke["solid"] == "haft":
                stroke["volumes"] = list(volumes(study, name == "slam"))
    args.profile.write_text(json.dumps(profile, indent=2)+"\n")


if __name__ == "__main__":
    main()
