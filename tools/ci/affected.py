#!/usr/bin/env python3
"""Chooses what GitHub builds and tests for a change, and judges the result.

  affected.py choose     which parts a pull request needs (EVENT, BASE and HEAD come from GitHub)
  affected.py check      the halves in halves.json are sound
  affected.py collect    gathers what one part ran, for the verdict (PART, STATUS)
  affected.py verdict    green only if every chosen part succeeded and no test was lost (NEEDS)
  affected.py history N  what it would have chosen for the last N merges of main
  affected.py balance MODULE FILE...   proposes halves from a run's test reports and server logs

A change is tested in the modules it touches and in all that build on them. The links come from
the build files, so a new mod needs no change here. Whenever something is unclear or goes wrong,
everything is tested: never less.
"""

import json
import os
import re
import subprocess
import sys
import tarfile
import tempfile
import xml.etree.ElementTree as ElementTree
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HALVES = 'tools/ci/halves.json'

# Modules that share one job. Those in halves.json get two jobs each, all others share "rest".
GROUPS = {'combat': [':mods:combat'], 'poi-affixes': [':mods:poi', ':mods:mob-affixes']}
REST = 'rest'
# What is tested if even the build files can't be read: the same as ./gradlew build.
LAST_RESORT = [{'part': 'all', 'tasks': 'build'}]

NAME = re.compile(r'[a-z0-9][a-z0-9_-]*')
SHA = re.compile(r'[0-9a-f]{40}')
TESTBED = ':testbed'
CORE = ':core'


class Repo:
    """The build files and sources of one state of the repository."""

    def __init__(self, root):
        self.root = Path(root)
        self._modules = None
        self._texts = {}
        self._links = None

    def modules(self):
        """Project path to folder, as settings.gradle finds them."""
        if self._modules is None:
            found = {}
            for name in ('core', 'testbed'):
                if (self.root / name / 'build.gradle').exists():
                    found[':' + name] = name
            mods = self.root / 'mods'
            for folder in sorted(mods.iterdir()) if mods.is_dir() else []:
                if (folder / 'build.gradle').exists():
                    if not NAME.fullmatch(folder.name):
                        raise ValueError(f'a mod folder with a name that is no project name: {folder.name!r}')
                    found[':mods:' + folder.name] = 'mods/' + folder.name
            if CORE not in found or TESTBED not in found:
                raise ValueError('core or testbed is missing')
            self._modules = found
        return self._modules

    def text(self, module):
        """The build file and all Java sources of a module, as one text."""
        if module not in self._texts:
            folder = self.root / self.modules()[module]
            parts = [(folder / 'build.gradle').read_text(encoding='utf-8', errors='replace')]
            for file in sorted(folder.rglob('*.java')):
                if 'build' not in file.relative_to(folder).parts[:1]:
                    parts.append(file.read_text(encoding='utf-8', errors='replace'))
            self._texts[module] = '\n'.join(parts)
        return self._texts[module]

    def links(self):
        """Module to the modules it builds on directly."""
        if self._links is None:
            modules = self.modules()
            everything = set(modules)
            links = {}
            for module, folder in modules.items():
                build = (self.root / folder / 'build.gradle').read_text(encoding='utf-8', errors='replace')
                needs = set()
                # slop.mod.gradle links every module to the core.
                if module != CORE:
                    needs.add(CORE)
                # project(':x'), project(path: ':x', ...), evaluationDependsOn(':x'), in any configuration.
                for call in re.finditer(r'\b(?:project|evaluationDependsOn)\s*\(([^)]*)\)', build):
                    named = [n for n in re.findall(r'''['"](:[^'"]*)['"]''', call.group(1)) if n in modules]
                    # A link through a variable can't be read, so it may be any module.
                    needs |= set(named) if named else everything
                # A loop over the projects, as the testbed has.
                if re.search(r'\b(?:sub|all)projects\b', build):
                    needs |= everything
                # Any other mention of a project or of one of its tasks, such as dependsOn ':x:jar'.
                for quoted in re.findall(r'''['"](:[\w:-]+)['"]''', build):
                    needs |= {m for m in modules if quoted == m or quoted.startswith(m + ':')}
                # Files taken straight from another module's folder, by the build file or by a test.
                text = self.text(module)
                for other, other_folder in modules.items():
                    if other not in (module, CORE) and re.search(r'(?<![\w.-])' + re.escape(other_folder) + '/', text):
                        needs.add(other)
                needs.discard(module)
                links[module] = needs
            self._links = links
        return self._links

    def builds_on(self, changed):
        """The changed modules and all that build on them, directly or not."""
        links = self.links()
        chosen = set(changed)
        grew = True
        while grew:
            grew = False
            for module, needs in links.items():
                if module not in chosen and needs & chosen:
                    chosen.add(module)
                    grew = True
        return chosen

    def readers(self, path):
        """Modules whose build file or sources name a file outside the modules, or its folder."""
        found = set()
        folders = []
        parts = path.split('/')
        for depth in range(2, len(parts)):
            folders.append('/'.join(parts[:depth]))
        for module in self.modules():
            text = self.text(module)
            if path in text:
                found.add(module)
                continue
            for folder in folders:
                # The folder as a whole: not followed by the name of another file in it.
                if re.search(re.escape(folder) + r'(?:/?(?![\w./-]))', text):
                    found.add(module)
                    break
        return found

    def halves(self):
        """Module to the test classes of its first half."""
        file = self.root / HALVES
        if not file.exists():
            return {}
        plan = json.loads(file.read_text(encoding='utf-8'))
        if not isinstance(plan, dict) or not all(
            isinstance(v, list) and all(isinstance(c, str) for c in v) for v in plan.values()
        ):
            raise ValueError(f'{HALVES} is not a list of classes for each module')
        return plan

    # --- in-game tests ---

    def test_folder(self, module):
        return self.root / self.modules()[module] / 'src/gametest'

    def registered(self, module):
        """The test classes that the game is told about."""
        file = self.test_folder(module) / 'resources/fabric.mod.json'
        if not file.exists():
            return []
        entries = json.loads(file.read_text(encoding='utf-8')).get('entrypoints', {}).get('fabric-gametest', [])
        return [e if isinstance(e, str) else e['value'] for e in entries]

    def test_classes(self, module):
        """Class to its tests and the batches it names, read from the sources."""
        classes = {}
        java = self.test_folder(module) / 'java'
        for file in sorted(java.rglob('*.java')) if java.is_dir() else []:
            source = file.read_text(encoding='utf-8', errors='replace')
            code = strip_comments(source)
            marks = len(re.findall(r'@GameTest\b(?!\w)', code))
            batch_marks = len(re.findall(r'@(?:Before|After)Batch\b', code))
            if not marks and not batch_marks:
                continue
            name = '.'.join(file.relative_to(java).with_suffix('').parts)
            tests = []
            batches = set()
            batch_of = {}
            for found in TEST_METHOD.finditer(code):
                test = f'{file.stem.lower()}.{found.group("method").lower()}'
                tests.append(test)
                named = re.search(r'\bbatch\s*=\s*([^,)\s]+)', found.group('options') or '')
                if named:
                    batch_of[test] = constant(named.group(1), code, file.relative_to(self.root))
            if len(tests) != marks:
                raise ValueError(f'{file.relative_to(self.root)}: {marks} times @GameTest, but {len(tests)} tests could be read')
            for value in re.findall(r'\bbatch\s*=\s*([^,)\s]+)', code):
                batches.add(constant(value, code, file.relative_to(self.root)))
            classes[name] = {'tests': tests, 'batches': batches, 'batch_of': batch_of}
        return classes


# What an annotation has in its brackets: texts, and brackets one level deep.
_ARGS = r'\((?:[^()"]|"(?:[^"\\]|\\.)*"|\([^()]*\))*\)'
TEST_METHOD = re.compile(
    r'@GameTest\b(?!\w)\s*(?P<options>' + _ARGS + r')?'  # the annotation
    r'(?:\s*@\w+(?:' + _ARGS + r')?)*'  # others after it
    r'\s*(?:(?:public|protected|private|static|final|synchronized)\s+)*'
    r'[\w.<>\[\]?, ]+?\s+(?P<method>\w+)\s*\('
)


def strip_comments(source):
    """Java without comments. Strings stay as they are."""
    return re.sub(
        r'("(?:[^"\\\n]|\\.)*")|/\*.*?\*/|//[^\n]*',
        lambda m: m.group(1) or ' ',
        source,
        flags=re.S,
    )


def constant(value, code, file):
    """The text of a batch name, which is a string or a constant of the same file."""
    if value.startswith('"'):
        return value.strip('"')
    found = re.search(r'\bString\s+' + re.escape(value) + r'\s*=\s*"([^"]*)"\s*;', code)
    if not found:
        raise ValueError(f'{file}: the batch {value} is neither a text nor a constant of this file')
    return found.group(1)


# --- what a change needs ---


def git(root, *args):
    return subprocess.run(
        ['git', '-C', str(root), *args], check=True, capture_output=True, text=True
    ).stdout


def changed_files(root, base, head):
    """Paths that differ between the merge base and the head. A renamed file counts at both places."""
    for sha in (base, head):
        if not SHA.fullmatch(sha or ''):
            raise ValueError(f'not a commit: {sha!r}')
    start = git(root, 'merge-base', base, head).strip()
    if not SHA.fullmatch(start):
        raise ValueError('no merge base')
    out = git(root, 'diff', '--name-only', '--no-renames', '-z', start, head)
    return [p for p in out.split('\0') if p]


def classify(repo, path):
    """('all' | 'modules' | 'none', the modules, why)."""
    modules = repo.modules()
    name = path.rsplit('/', 1)[-1]
    top = path.split('/', 1)[0]
    if path == '.github/workflows/build.yml':
        return 'all', set(), 'the workflow changed'
    if path.startswith('tools/ci/'):
        return 'all', set(), 'the script that chooses changed'
    if (
        name.endswith('.gradle')
        or name.endswith('.gradle.kts')
        or name == 'gradle.properties'
        or top in ('gradle', 'build-logic', 'gradlew', 'gradlew.bat')
    ):
        return 'all', set(), 'a build file changed'
    if top == 'testworld':
        return 'all', set(), 'the world of all in-game tests changed'
    if name.endswith('.md'):
        return 'none', set(), 'text'
    if top == 'core':
        return 'all', set(), 'the core changed'
    for module, folder in modules.items():
        if path.startswith(folder + '/'):
            return 'modules', {module}, 'changed'
    if top in ('wiki', 'docs'):
        readers = repo.readers(path)
        if readers:
            return 'modules', readers, 'reads a changed file of the wiki or the docs'
        return 'none', set(), 'wiki or docs'
    return 'all', set(), 'a path that the script does not know'


def choose(repo, paths):
    """The plan for a list of changed paths."""
    if not paths:
        return full(repo, {'no changed files were found': []})
    everything = {}
    changed = {}
    skipped = 0
    for path in paths:
        kind, modules, why = classify(repo, path)
        if kind == 'all':
            everything.setdefault(why, []).append(path)
        elif kind == 'modules':
            for module in modules:
                changed.setdefault(module, {}).setdefault(why, []).append(path)
        else:
            skipped += 1
    if everything:
        return full(repo, everything)
    if not changed:
        return {
            'mode': 'none',
            'why': [f'only text, wiki or docs changed ({skipped} files): no in-game tests'],
            'modules': [],
            'parts': [],
        }
    chosen = repo.builds_on(changed)
    links = repo.links()
    why = []
    for module in sorted(chosen | {TESTBED}):
        if module in changed:
            for reason, files in sorted(changed[module].items()):
                why.append(f'{module}: {reason} ({count(files)})')
        elif module in chosen:
            on = sorted(links[module] & chosen)
            why.append(f'{module}: builds on {", ".join(on)}')
        else:
            why.append(f'{module}: all mods together, for every change of code')
    chosen.add(TESTBED)
    return {'mode': 'some', 'why': why, 'modules': sorted(chosen), 'parts': parts(repo, chosen, False)}


def full(repo, reasons):
    why = [f'everything: {reason}' + (f' ({count(files)})' if files else '') for reason, files in sorted(reasons.items())]
    return {'mode': 'all', 'why': why, 'modules': sorted(repo.modules()), 'parts': parts(repo, set(repo.modules()), True)}


def count(files):
    shown = ', '.join(files[:3])
    return shown if len(files) <= 3 else f'{shown} and {len(files) - 3} more'


def parts(repo, chosen, everything):
    """The jobs for the chosen modules. Together they do what ./gradlew build does for them."""
    modules = repo.modules()
    halves = [m for m in sorted(repo.halves()) if m in modules]
    grouped = {m: part for part, members in GROUPS.items() for m in members if m in modules}
    if set(halves) & set(grouped):
        raise ValueError('a module is in a group and in halves.json')
    result = []
    for module in halves:
        if module in chosen:
            short = module.rsplit(':', 1)[-1]
            # The first half also builds the jar and runs the unit tests.
            result.append({'part': f'{short}-1', 'tasks': f'{module}:build -PtestHalf=1'})
            result.append({'part': f'{short}-2', 'tasks': f'{module}:runGameTest -PtestHalf=2'})
    for part, members in GROUPS.items():
        tasks = [f'{m}:build' for m in members if m in chosen and m in modules]
        if tasks:
            result.append({'part': part, 'tasks': ' '.join(tasks)})
    apart = set(halves) | set(grouped)
    if everything:
        # Takes all that the others don't, so that nothing is forgotten.
        result.append({'part': REST, 'tasks': ' '.join(['build'] + [f'-x {m}:check' for m in sorted(apart)])})
    else:
        tasks = [f'{m}:build' for m in sorted(chosen - apart)]
        if tasks:
            result.append({'part': REST, 'tasks': ' '.join(tasks)})
    for part in result:
        if not re.fullmatch(r'[\w:. =-]+', part['tasks']) or not NAME.fullmatch(part['part']):
            raise ValueError(f'not a list of tasks: {part}')
    return result


def plan_for(root, event, base, head):
    """The plan for an event on GitHub. Any error means everything."""
    try:
        repo = Repo(root)
        if event != 'pull_request':
            return full(repo, {f'not a pull request ({event or "no event"}): main always gets the full test': []})
        return choose(repo, changed_files(root, base, head))
    except Exception as error:  # noqa: BLE001 - whatever went wrong, test everything
        return fallback(root, f'{type(error).__name__}: {error}')


def fallback(root, error):
    why = [f'everything: the script failed ({error})']
    try:
        repo = Repo(root)
        return {'mode': 'all', 'why': why, 'modules': sorted(repo.modules()), 'parts': parts(repo, set(repo.modules()), True)}
    except Exception as again:  # noqa: BLE001
        why.append(f'in one job, as the parts could not be read either ({type(again).__name__}: {again})')
        return {'mode': 'all', 'why': why, 'modules': [], 'parts': LAST_RESORT}


# --- the halves ---


def check_halves(repo):
    """Problems with halves.json: an empty list means it is sound."""
    problems = []
    modules = repo.modules()
    for module, first in sorted(repo.halves().items()):
        if module not in modules:
            problems.append(f'{module} is in {HALVES}, but is no module')
            continue
        classes = repo.test_classes(module)
        registered = repo.registered(module)
        for name in sorted(set(classes) - set(registered)):
            if classes[name]['tests']:
                problems.append(f'{module}: {name} has tests, but fabric.mod.json does not list it, so they never run')
        for name in sorted(set(first) - set(registered)):
            problems.append(f'{module}: {HALVES} names {name}, which fabric.mod.json does not list')
        if len(set(first)) != len(first):
            problems.append(f'{module}: {HALVES} names a class twice')
        second = [name for name in registered if name not in first]
        if not set(first) & set(registered) or not second:
            problems.append(f'{module}: one half has no tests')
        where = {}
        for name, found in classes.items():
            for batch in found['batches']:
                where.setdefault(batch, set()).add(1 if name in first else 2)
        for batch, sides in sorted(where.items()):
            if len(sides) > 1:
                problems.append(f'{module}: the batch "{batch}" is in both halves, but its tests must run together')
    return problems


def existing_tests(repo, module):
    return {test for found in repo.test_classes(module).values() for test in found['tests']}


def report_tests(file):
    """Test name to seconds, from a report that the test server wrote."""
    tests = {}
    for case in ElementTree.parse(file).getroot().iter('testcase'):
        tests[case.get('name').lower()] = float(case.get('time') or 0)
    return tests


def folder_name(module):
    return module.strip(':').replace(':', '_')


def collect(root, part, status, target):
    """Puts the test reports of a part and how it ended where the verdict finds them."""
    repo = Repo(root)
    out = Path(target) / part
    out.mkdir(parents=True, exist_ok=True)
    for module, folder in repo.modules().items():
        reports = root / folder / 'build/reports/gametest'
        for report in sorted(reports.glob('*.xml')) if reports.is_dir() else []:
            to = out / folder_name(module)
            to.mkdir(exist_ok=True)
            (to / report.name).write_bytes(report.read_bytes())
    (out / 'status').write_text(status + '\n', encoding='utf-8')


def latest_attempt(ran, part):
    """Keep the status and reports together, even when the latest upload is incomplete."""
    attempts = {}
    for folder in Path(ran).glob(f'ci-*-{part}'):
        match = re.fullmatch(r'ci-([1-9][0-9]*)-' + re.escape(part), folder.name)
        if match:
            attempts[int(match[1])] = folder
    return attempts[max(attempts)] if attempts else None


def lost_tests(repo, plan, attempts):
    """Problems with the tests of modules that ran in halves."""
    problems = []
    notes = []
    for module in sorted(repo.halves()):
        if module not in plan.get('modules', []):
            continue
        short = module.rsplit(':', 1)[-1]
        sides = []
        for half in ('1', '2'):
            folder = attempts.get(f'{short}-{half}')
            file = folder and folder / folder_name(module) / f'tests-{half}.xml'
            if not file or not file.is_file():
                problems.append(f'{module}: half {half} left no list of the tests it ran')
                continue
            sides.append(set(report_tests(file)))
        if len(sides) < 2:
            continue
        exist = existing_tests(repo, module)
        both = sides[0] & sides[1]
        missing = exist - sides[0] - sides[1]
        unknown = (sides[0] | sides[1]) - exist
        if missing:
            problems.append(f'{module}: {len(missing)} tests ran in neither half: {count(sorted(missing))}')
        if both:
            problems.append(f'{module}: {len(both)} tests ran in both halves: {count(sorted(both))}')
        if unknown:
            problems.append(f'{module}: {len(unknown)} tests ran that the sources do not have: {count(sorted(unknown))}')
        notes.append(f'{module}: {len(sides[0])} + {len(sides[1])} tests ran, {len(exist)} exist')
    return problems, notes


def verdict(root, needs, ran):
    """(green, lines for the summary)."""
    lines = []
    problems = []
    chose = needs.get('choose', {})
    build = needs.get('part', {})
    if chose.get('result') != 'success':
        return False, [f'**Failed:** the job that chooses ended with `{chose.get("result")}`.']
    try:
        plan = json.loads(chose.get('outputs', {}).get('plan') or 'null')
        chosen = [p['part'] for p in plan['parts']]
        why = list(plan['why'])
    except (ValueError, TypeError, KeyError) as error:
        return False, [f'**Failed:** the plan could not be read ({type(error).__name__}).']
    lines.append('**Chosen:** ' + (', '.join(f'`{p}`' for p in chosen) if chosen else 'no part'))
    lines.append('')
    lines += [f'- {clean(reason)}' for reason in why]
    lines.append('')
    result = build.get('result')
    if chosen:
        if result != 'success':
            problems.append(f'the chosen parts ended with `{result}`')
        attempts = {part: latest_attempt(ran, part) for part in chosen}
        for part, folder in attempts.items():
            file = folder and folder / 'status'
            status = file.read_text(encoding='utf-8').strip() if file and file.is_file() else 'nothing'
            if status != 'success':
                problems.append(f'`{part}` reported {clean(status)}')
        try:
            lost, notes = lost_tests(Repo(root), plan, attempts)
        except Exception as error:  # noqa: BLE001
            lost, notes = [f'the tests of the halves could not be compared ({type(error).__name__}: {error})'], []
        problems += [clean(p) for p in lost]
        lines += [f'- {clean(n)}' for n in notes]
    elif result not in ('skipped', 'success'):
        problems.append(f'no part was chosen, but the parts ended with `{result}`')
    lines.append('')
    if problems:
        lines.append('**Failed:**')
        lines += [f'- {p}' for p in problems]
    else:
        lines.append('**Passed:** every chosen part succeeded.' if chosen else '**Passed:** nothing to test.')
    return not problems, lines


def clean(text):
    """Text from file names, safe to show in a summary."""
    return re.sub(r'[^\w .,:;()+\-=/"\'%]', '?', str(text))[:500]


# --- for people ---


def history(root, number):
    """What would have been chosen for the last merges of main, each with the build files it had."""
    merges = git(root, 'log', 'origin/main', '--first-parent', f'-{number}', '--format=%H %P').splitlines()
    rows = []
    for line in merges:
        commit, *parents = line.split()
        base, head = (parents[0], parents[1]) if len(parents) > 1 else (parents[0], commit)
        title = git(root, 'log', '-1', '--format=%s', commit).strip()
        with tempfile.TemporaryDirectory() as folder:
            archive = subprocess.run(
                ['git', '-C', str(root), 'archive', head, '--',
                 ':(glob)**/*.gradle', ':(glob)**/*.java', ':(glob)**/fabric.mod.json'],
                check=True, capture_output=True,
            ).stdout
            tar = Path(folder) / 'a.tar'
            tar.write_bytes(archive)
            with tarfile.open(tar) as opened:
                opened.extractall(folder, filter='data')
            # The halves and groups are today's: the question is what today's script would do.
            (Path(folder) / 'tools/ci').mkdir(parents=True, exist_ok=True)
            (Path(folder) / HALVES).write_text((root / HALVES).read_text(encoding='utf-8'), encoding='utf-8')
            try:
                plan = choose(Repo(folder), changed_files(root, base, head))
            except Exception as error:  # noqa: BLE001
                plan = fallback(folder, f'{type(error).__name__}: {error}')
        rows.append((commit[:9], title, plan))
    return rows


def batch_seconds(log):
    """Batch to the seconds it took, from the log of one test server."""
    events = []
    for line in log.splitlines():
        found = re.match(r"\[(\d\d):(\d\d):(\d\d)\].*(?:Running test batch '(.+):\d+' \(|GAME TESTS COMPLETE)", line)
        if found:
            hours, minutes, seconds, batch = found.groups()
            events.append((int(hours) * 3600 + int(minutes) * 60 + int(seconds), batch))
    took = {}
    for (start, batch), (end, _) in zip(events, events[1:]):
        if batch is not None:
            took[batch] = took.get(batch, 0) + (end - start) % 86400
    return took


def balance(repo, module, files):
    """Proposes a first half from a run's reports (.xml) and server logs (.log).

    The heaviest classes go first, each to the lighter half. Classes that share a batch stay
    together. A named batch counts with the time the log gives it, or else with its slowest test,
    as its tests run at the same time. Tests without a batch count with their own times, scaled to
    what the log says they took together. Measure both halves afterwards.
    """
    times = {}
    took = {}
    for file in files:
        if str(file).endswith('.xml'):
            times.update(report_tests(file))
        else:
            for batch, seconds in batch_seconds(Path(file).read_text(encoding='utf-8', errors='replace')).items():
                took[batch] = took.get(batch, 0) + seconds
    classes = repo.test_classes(module)
    group = {name: name for name in classes}

    def top(name):
        while group[name] != name:
            name = group[name]
        return name

    owner = {}
    for name, found in sorted(classes.items()):
        for batch in sorted(found['batches']):
            if batch in owner:
                group[top(name)] = top(owner[batch])
            else:
                owner[batch] = name
    slowest = {}
    plain = {}
    for name, found in classes.items():
        for test in found['tests']:
            batch = found['batch_of'].get(test)
            if batch is None:
                plain[name] = plain.get(name, 0.0) + times.get(test, 0)
            else:
                slowest[batch] = max(slowest.get(batch, 0), times.get(test, 0))
    scale = took['defaultBatch'] / sum(plain.values()) if took.get('defaultBatch') and sum(plain.values()) else 1
    weight = {top(name): 0.0 for name in classes}
    for name, seconds in plain.items():
        weight[top(name)] += seconds * scale
    for batch, name in owner.items():
        weight[top(name)] += took.get(batch, slowest.get(batch, 0))
    first = set()
    sums = [0.0, 0.0]
    for leader, seconds in sorted(weight.items(), key=lambda item: (-item[1], item[0])):
        side = 0 if sums[0] <= sums[1] else 1
        sums[side] += seconds
        if side == 0:
            first |= {n for n in classes if top(n) == leader}
    return [n for n in repo.registered(module) if n in first], sums


def summary(lines):
    text = '\n'.join(lines) + '\n'
    print(text)
    target = os.environ.get('GITHUB_STEP_SUMMARY')
    if target:
        with open(target, 'a', encoding='utf-8') as file:
            file.write(text)


def main(args):
    command = args[0] if args else ''
    if command == 'choose':
        plan = plan_for(ROOT, os.environ.get('EVENT', ''), os.environ.get('BASE', ''), os.environ.get('HEAD', ''))
        chosen = [p['part'] for p in plan['parts']]
        summary(['### What is tested', '', '**Chosen:** ' + (', '.join(f'`{p}`' for p in chosen) or 'no part'), '']
                + [f'- {clean(reason)}' for reason in plan['why']])
        output = os.environ.get('GITHUB_OUTPUT')
        if output:
            with open(output, 'a', encoding='utf-8') as file:
                file.write('matrix=' + json.dumps({'include': plan['parts']}) + '\n')
                file.write('any=' + ('true' if plan['parts'] else 'false') + '\n')
                file.write('plan=' + json.dumps(plan) + '\n')
        return 0
    if command == 'check':
        problems = check_halves(Repo(ROOT))
        for problem in problems:
            print(problem)
        return 1 if problems else 0
    if command == 'collect':
        part = os.environ.get('PART', '')
        if not NAME.fullmatch(part):
            print(f'not a part: {part!r}')
            return 1
        collect(ROOT, part, os.environ.get('STATUS', ''), ROOT / 'build/ci')
        return 0
    if command == 'verdict':
        try:
            green, lines = verdict(ROOT, json.loads(os.environ.get('NEEDS', '')), os.environ.get('RAN', 'ci'))
        except Exception as error:  # noqa: BLE001 - a verdict that can't be reached is red
            green, lines = False, [f'**Failed:** the verdict itself failed ({type(error).__name__}: {clean(error)}).']
        summary(['### Tests', ''] + lines)
        return 0 if green else 1
    if command == 'history':
        rows = history(ROOT, int(args[1]) if len(args) > 1 else 60)
        for commit, title, plan in rows:
            chosen = ' '.join(p['part'] for p in plan['parts']) or '-'
            print(f'{commit} {plan["mode"]:4} {len(plan["parts"]):2}  {chosen}\n          {title[:100]}\n          {plan["why"][0][:160]}')
        modes = [plan['mode'] for _, _, plan in rows]
        jobs = sum(len(plan['parts']) for _, _, plan in rows)
        print(f'\n{len(rows)} merges: everything {modes.count("all")}, some {modes.count("some")}, '
              f'no in-game tests {modes.count("none")}; {jobs} jobs in all')
        return 0
    if command == 'balance':
        repo = Repo(ROOT)
        first, sums = balance(repo, args[1], args[2:])
        print(json.dumps(first, indent=2))
        print(f'first half {sums[0]:.0f} s, second half {sums[1]:.0f} s of test time', file=sys.stderr)
        return 0
    print(__doc__)
    return 2


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
