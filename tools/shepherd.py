#!/usr/bin/env python3
"""Keeps an eye on issues, agents' worktrees, pull requests and CI.

  init --home DIR --base BRANCH   where worktrees go, and what new branches start from
       [--local] [--manifest FILE]   merge-first pilot: BRANCH exists only here; issues landed in FILE
  status                          everything at a glance, problems first
  sync [--apply]                  issues whose blockers are all closed become status:ready
  start N                         worktree and branch for issue N, label in-progress
  ci N                            why the checks of issue N's pull request failed
  watch [--minutes M]             wait until something happens, print it, and exit
  clean N                         remove the worktree of a merged issue

It never merges, pushes, closes or approves anything. Needs git and a signed-in gh.
"""

import argparse
import json
import re
import subprocess
import sys
import time
from pathlib import Path

STALLED_MINUTES = 40
FAILED = {"FAILURE", "ERROR"}
QUERY = """query($owner:String!,$name:String!,$after:String){repository(owner:$owner,name:$name){
 issues(first:100,after:$after,states:[OPEN,CLOSED],orderBy:{field:CREATED_AT,direction:ASC}){
  pageInfo{hasNextPage endCursor} nodes{number title state stateReason comments{totalCount}
  labels(first:20){nodes{name}} blockedBy(first:50){nodes{number state}}}}
 pullRequests(first:60,orderBy:{field:CREATED_AT,direction:DESC}){nodes{number title state isDraft
  headRefName baseRefName mergeable comments{totalCount} reviews{totalCount}
  commits(last:1){nodes{commit{oid statusCheckRollup{state}}}}}}}}"""


def run(*command, cwd=None, check=True):
    done = subprocess.run(command, cwd=cwd, capture_output=True, text=True)
    if check and done.returncode:
        sys.exit(f"{' '.join(command[:4])} failed: {(done.stderr or done.stdout).strip()[:600]}")
    return done.stdout.strip()


ROOT = Path(run("git", "rev-parse", "--path-format=absolute", "--git-common-dir")).parent
STORE = ROOT / ".git" / "shepherd.json"


def load():
    return json.loads(STORE.read_text()) if STORE.exists() else {}


def save(**changes):
    STORE.write_text(json.dumps({**load(), **changes}, indent=1))


def setting(name):
    value = load().get(name)
    return value or sys.exit("Run init first")


def repository():
    match = re.search(r"github\.com[:/](.+?)/(.+?)(?:\.git)?$", run("git", "remote", "get-url", "origin", cwd=ROOT))
    return match.groups()


def fetch():
    owner, name = repository()
    raw = run("gh", "api", "graphql", "-f", "query=" + QUERY, "-f", "owner=" + owner, "-f", "name=" + name)
    data = json.loads(raw)["data"]["repository"]
    page = data["issues"]["pageInfo"]
    while page["hasNextPage"]:
        more = run("gh", "api", "graphql", "-f", "query=" + QUERY, "-f", "owner=" + owner, "-f", "name=" + name,
                   "-f", "after=" + page["endCursor"])
        more = json.loads(more)["data"]["repository"]["issues"]
        data["issues"]["nodes"] += more["nodes"]
        page = more["pageInfo"]
    issues = {}
    landed = {n for n, row in manifest().items() if row["state"] in LANDED}
    for node in data["issues"]["nodes"]:
        labels = [label["name"] for label in node["labels"]["nodes"]]
        issues[node["number"]] = {
            "title": node["title"],
            "open": node["state"] == "OPEN",
            "labels": labels,
            "tracking": "type:tracking" in labels,
            "status": next((x[7:] for x in labels if x.startswith("status:")), ""),
            # In the pilot a blocker that is on next no longer blocks, though its issue is still open.
            "blockers": [b["number"] for b in node["blockedBy"]["nodes"] if b["state"] == "OPEN" and b["number"] not in landed],
            "talk": node["comments"]["totalCount"],
        }
    pulls = {}
    for node in data["pullRequests"]["nodes"]:
        commit = node["commits"]["nodes"][0]["commit"]
        pulls[node["number"]] = {
            "title": node["title"],
            "state": "DRAFT" if node["isDraft"] and node["state"] == "OPEN" else node["state"],
            "branch": node["headRefName"],
            "base": node["baseRefName"],
            "conflict": node["mergeable"] == "CONFLICTING",
            "commit": commit["oid"][:9],
            "checks": (commit["statusCheckRollup"] or {}).get("state", "NONE"),
            "talk": node["comments"]["totalCount"] + node["reviews"]["totalCount"],
        }
    return issues, pulls


LANDED = {"integrated", "merged", "verified"}


def base_ref():
    """What worktrees start from: origin/<base>, or the local branch if it is never pushed (next)."""
    return setting("base") if load().get("local") else "origin/" + setting("base")


def manifest():
    """Issue number to its line in the pilot's manifest. Empty outside the pilot."""
    path = load().get("manifest")
    if not path or not Path(path).exists():
        return {}
    head, *lines = Path(path).read_text().splitlines()
    return {int(row[0]): dict(zip(head.split("\t"), row)) for row in (line.split("\t") for line in lines)}


def issue_of(branch):
    match = re.match(r"issue-(\d+)(?:-|$)", branch)
    return int(match[1]) if match else None


def folder(number):
    return Path(setting("home")) / f"issue-{number}"


def work(number):
    """What is in the worktree: commits ahead, unsaved files and minutes since the last change."""
    if not load().get("home"):
        return None
    path = folder(number)
    if not (path / ".git").exists():
        return None
    base = base_ref()
    changed = [line[3:].split(" -> ")[-1].strip('"') for line in run("git", "status", "--short", "-uall", cwd=path).splitlines()]
    times = [int(run("git", "log", "-1", "--format=%ct", cwd=path)), (path / ".git").stat().st_mtime]
    times += [(path / f).stat().st_mtime for f in changed if (path / f).exists()]
    return {
        "ahead": int(run("git", "rev-list", "--count", base + "..HEAD", cwd=path)),
        "dirty": len(changed),
        "idle": int((time.time() - max(times)) / 60),
    }


def snapshot():
    issues, pulls = fetch()
    for number, issue in issues.items():
        issue["work"] = work(number) if issue["open"] else None
        mine = [n for n, p in pulls.items() if issue_of(p["branch"]) == number]
        issue["pull"] = max(mine) if mine else None
    return issues, pulls


def problems(issues, pulls):
    """Things someone should act on, as (key, text). A key stays the same while its problem does."""
    found = []
    for n, p in pulls.items():
        if p["state"] not in ("OPEN", "DRAFT"):
            continue
        if p["checks"] in FAILED:
            found.append((f"ci{n}{p['commit']}", f"PR #{n} CI FAILED: {p['title']}"))
        if p["conflict"]:
            found.append((f"conflict{n}{p['commit']}", f"PR #{n} has merge conflicts with {p['base']}"))
        number = issue_of(p["branch"])
        labels = issues.get(number, {}).get("labels", [])
        if p["branch"].startswith("wave/"):  # a wave needs the owner if any issue in it does
            wave = p["branch"][5:]
            labels = [x for n, row in manifest().items() if row["wave"] == wave for x in issues.get(n, {}).get("labels", [])]
        if p["checks"] == "SUCCESS" and not p["conflict"] and p["state"] == "OPEN":
            who = "OWNER must approve" if "needs:owner-approval" in labels else "ready for review"
            found.append((f"green{n}{p['commit']}", f"PR #{n} is green, {who}: {p['title']}"))
    for n, issue in issues.items():
        if not issue["open"] or issue["tracking"]:
            continue
        if issue["status"] == "blocked" and not issue["blockers"]:
            found.append((f"free{n}", f"Issue #{n} is no longer blocked, run sync: {issue['title']}"))
        if issue["status"] == "ready" and issue["blockers"]:
            found.append((f"early{n}", f"Issue #{n} says ready but waits for {issue['blockers']}"))
        pull = pulls.get(issue["pull"])
        if issue["status"] == "in-progress" and not (pull and pull["state"] == "OPEN"):
            if issue["work"] is None:
                found.append((f"lost{n}", f"Issue #{n} is in progress but has no worktree here"))
            elif issue["work"]["ahead"] and not issue["work"]["dirty"]:
                pass  # everything committed: finished, and waiting for the owner or for other work
            elif issue["work"]["idle"] >= STALLED_MINUTES:
                found.append((f"stalled{n}", f"Issue #{n}: no change for {STALLED_MINUTES} minutes or more"))
    return found


def news(before, after):
    """What changed between two snapshots, apart from new problems."""
    told = []
    for n, p in after[1].items():
        old = before[1].get(n)
        if old is None:
            told.append(f"PR #{n} opened: {p['title']} ({p['branch']} -> {p['base']})")
            continue
        if old["state"] != p["state"]:
            told.append(f"PR #{n} is now {p['state']}: {p['title']}")
        if p["talk"] > old["talk"]:
            told.append(f"PR #{n} has {p['talk'] - old['talk']} new comments or reviews")
    for n, issue in after[0].items():
        old = before[0].get(n)
        if old is None:
            told.append(f"Issue #{n} is new: {issue['title']}")
            continue
        if old["open"] != issue["open"]:
            told.append(f"Issue #{n} was {'reopened' if issue['open'] else 'closed'}: {issue['title']}")
        if issue["talk"] > old["talk"]:
            told.append(f"Issue #{n} has {issue['talk'] - old['talk']} new comments")
    return told


def status(_):
    issues, pulls = snapshot()
    found = problems(issues, pulls)
    print("NEEDS ATTENTION" if found else "Nothing needs attention")
    for _, text in found:
        print("  !", text)
    print("\nIN PROGRESS")
    for n, issue in issues.items():
        if issue["open"] and (issue["work"] or issue["status"] == "in-progress"):
            w, p = issue["work"], pulls.get(issue["pull"])
            tree = f"{w['ahead']} commits, {w['dirty']} unsaved files, changed {w['idle']} min ago" if w else "no worktree"
            pull = f"PR #{issue['pull']} {p['state']} checks {p['checks']}" if p else "no PR"
            print(f"  #{n} {issue['title'][:56]:56} | {tree} | {pull}")
    other = [(n, p) for n, p in pulls.items() if p["state"] in ("OPEN", "DRAFT") and issue_of(p["branch"]) is None]
    for n, p in other:
        print(f"  PR #{n} {p['title'][:56]} | checks {p['checks']} -> {p['base']}")
    real = [i for i in issues.values() if not i["tracking"]]
    print("\nREADY")
    for n, issue in issues.items():
        if issue["open"] and issue["status"] == "ready" and not issue["blockers"]:
            print(f"  #{n} {issue['title']}")
    waiting = [f"#{n}<-{','.join(map(str, i['blockers']))}" for n, i in issues.items() if i["open"] and i["blockers"]]
    print("\nWAITING  " + "  ".join(waiting))
    print(f"\nDONE {sum(not i['open'] for i in real)} of {len(real)}")


def relabel(number, old, new):
    run("gh", "issue", "edit", str(number), "--remove-label", "status:" + old, "--add-label", "status:" + new, cwd=ROOT)


def sync(args):
    issues, _ = fetch()
    free = [n for n, i in issues.items() if i["open"] and i["status"] == "blocked" and not i["blockers"]]
    for n in free:
        if args.apply:
            relabel(n, "blocked", "ready")
        print(f"#{n} {'is now' if args.apply else 'can become'} ready: {issues[n]['title']}")
    if not free:
        print("Nothing to change")


def start(args):
    issues, _ = fetch()
    issue = issues.get(args.number) or sys.exit("No such issue")
    if not issue["open"] or issue["blockers"] or issue["status"] != "ready":
        sys.exit(f"#{args.number} can't start: open={issue['open']} status={issue['status']} blockers={issue['blockers']}")
    path = folder(args.number)
    if path.exists():
        sys.exit(f"{path} already exists")
    slug = "-".join(re.sub(r"[^a-z0-9 ]", " ", issue["title"].lower()).split()[:5])
    branch = f"issue-{args.number}-{slug}"
    run("git", "fetch", "origin", cwd=ROOT)
    run("git", "worktree", "add", "--no-track", "-b", branch, str(path), base_ref(), cwd=ROOT)
    relabel(args.number, "ready", "in-progress")
    print(f"{path}\n{branch}")


def ci(args):
    _, pulls = fetch()
    mine = [(n, p) for n, p in pulls.items() if n == args.number or issue_of(p["branch"]) == args.number]
    if not mine:
        sys.exit("No pull request for that number")
    number, pull = mine[0]
    print(f"PR #{number} {pull['commit']} checks: {pull['checks']}")
    runs = json.loads(run("gh", "run", "list", "--branch", pull["branch"], "--limit", "5", "--json", "databaseId,conclusion,status,workflowName,headSha", cwd=ROOT))
    for r in runs:
        if not r["headSha"].startswith(pull["commit"]):
            continue
        print(f"{r['workflowName']}: {r['status']} {r['conclusion']} (run {r['databaseId']})")
        if r["conclusion"] == "failure":
            lines = run("gh", "run", "view", str(r["databaseId"]), "--log-failed", cwd=ROOT, check=False).splitlines()
            key = re.compile(r"error:|FAILED|failed at|went wrong|Exception|required tests|BUILD", re.I)
            hits = [line.split("\t")[-1][:260] for line in lines if key.search(line)]
            print("\n".join(hits[:40]) or "\n".join(line[-260:] for line in lines[-40:]))


def watch(args):
    end = time.time() + args.minutes * 60
    before = snapshot()
    known = set(load().get("told", []))
    current = problems(*before)
    fresh = [text for key, text in current if key not in known]
    while not fresh and time.time() < end:
        time.sleep(args.every)
        try:
            after = snapshot()
        except SystemExit as error:  # the network or GitHub, try again
            print("skipped a check:", error, file=sys.stderr)
            continue
        current = problems(*after)
        fresh = news(before, after) + [text for key, text in current if key not in known]
        before = after
    save(told=[key for key, _ in current])
    print("\n".join(fresh) or f"Nothing happened in {args.minutes} minutes")


def clean_landed(number, row):
    """A pilot row has no pull request of its own: it may go once its one commit is in main."""
    path = folder(number)
    if row["state"] not in ("merged", "verified"):
        sys.exit(f"#{number} is '{row['state']}': its work is not in main, so the worktree stays")
    left = run("git", "status", "--short", "-uall", cwd=path)
    if left:
        sys.exit("Unsaved files, so the worktree stays:\n" + left)
    if not run("git", "rev-parse", "HEAD", cwd=path).startswith(row["source"]):
        sys.exit(f"The worktree has commits after {row['source']}, which are in no wave, so it stays")
    run("git", "fetch", "origin", cwd=ROOT)
    if subprocess.run(["git", "merge-base", "--is-ancestor", row["integrated"], "origin/main"], cwd=ROOT).returncode:
        sys.exit(f"{row['integrated']} is not in main, so the worktree stays")
    full = run("git", "rev-parse", row["integrated"], cwd=ROOT)
    if run("git", "log", "origin/main", "--format=%h", "--grep", "This reverts commit " + full, cwd=ROOT):
        sys.exit(f"{row['integrated']} was reverted on main, so the worktree stays")
    # The branch stays: it holds the agent's own commits, which a wave does not carry into main.
    run("git", "worktree", "remove", str(path), cwd=ROOT)
    print(f"Removed {path}; its branch stays")


def clean(args):
    row = manifest().get(args.number)
    if row:
        return clean_landed(args.number, row)
    _, pulls = fetch()
    merged = [p for p in pulls.values() if issue_of(p["branch"]) == args.number and p["state"] == "MERGED"]
    path = folder(args.number)
    if not merged:
        sys.exit("Its pull request isn't merged, so the worktree stays")
    left = run("git", "status", "--short", "-uall", cwd=path)
    if left:
        sys.exit("Unsaved files, so the worktree stays:\n" + left)
    if not run("git", "rev-parse", "HEAD", cwd=path).startswith(merged[0]["commit"]):
        sys.exit("The worktree has commits that were not in the merged pull request, so it stays")
    run("git", "worktree", "remove", str(path), cwd=ROOT)
    run("git", "branch", "-D", merged[0]["branch"], cwd=ROOT)
    print(f"Removed {path} and its local branch")


def init(args):
    home = Path(args.home).resolve()
    if ROOT == home or ROOT in home.parents:
        sys.exit("Put the worktrees outside the repository")
    home.mkdir(parents=True, exist_ok=True)
    save(home=str(home), base=args.base, local=args.local, manifest=args.manifest)
    print(f"Worktrees in {home}, starting from {base_ref()}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(required=True)
    for action in (init, status, sync, start, ci, watch, clean):
        command = commands.add_parser(action.__name__)
        command.set_defaults(action=action)
        if action in (start, ci, clean):
            command.add_argument("number", type=int)
        if action is init:
            command.add_argument("--home", required=True)
            command.add_argument("--base", required=True)
            command.add_argument("--local", action="store_true")
            command.add_argument("--manifest")
        if action is sync:
            command.add_argument("--apply", action="store_true")
        if action is watch:
            command.add_argument("--minutes", type=float, default=50)
            command.add_argument("--every", type=float, default=60)
    args = parser.parse_args()
    args.action(args)


if __name__ == "__main__":
    main()
