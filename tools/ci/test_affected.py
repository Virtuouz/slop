"""Tests of affected.py. Run: python3 -m unittest discover -s tools/ci"""

import json
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import affected  # noqa: E402

MOD = "plugins { id 'slop.publish' }\n"
TEST_JSON = '{"entrypoints": {"fabric-gametest": [%s]}}'


def test_class(name, *tests):
    """A test class with tests given as 'method' or 'method@batch'."""
    body = ''
    for test in tests:
        method, _, batch = test.partition('@')
        options = 'template = EMPTY_STRUCTURE' + (f', batch = "{batch}"' if batch else '')
        body += f'    @GameTest({options})\n    public void {method}(GameTestHelper helper) {{}}\n'
    return f'package t;\npublic class {name} {{\n{body}}}\n'


class Sandbox:
    """A small repository shaped like ours: core, testbed and a few mods."""

    def __init__(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.git('init', '-q', '-b', 'main')
        self.write('core/build.gradle', "plugins { id 'slop.mod' }\n")
        self.write('core/src/main/java/Core.java', 'class Core {}\n')
        self.write(
            'testbed/build.gradle',
            "dependencies {\n  rootProject.subprojects.findAll { it.path.startsWith(':mods:') }.each { mod ->\n"
            "    implementation project(path: mod.path, configuration: 'namedElements')\n  }\n}\n",
        )
        self.write('testbed/src/main/java/Bed.java', 'class Bed {}\n')
        for name in ('alone', 'tips', 'facts', 'slow'):
            self.write(f'mods/{name}/build.gradle', MOD)
            self.write(f'mods/{name}/src/main/java/A.java', 'class A {}\n')
        # gear compiles against tips, wands builds on gear.
        self.write(
            'mods/gear/build.gradle',
            MOD + "def tips = evaluationDependsOn(':mods:tips')\ndependencies {\n"
            "  clientCompileOnly project(path: ':mods:tips', configuration: 'namedElements')\n}\n",
        )
        self.write('mods/gear/src/main/java/A.java', 'class A {}\n')
        self.write('mods/wands/build.gradle', MOD + "dependencies { gametestImplementation project(':mods:gear') }\n")
        self.write('mods/wands/src/main/java/A.java', 'class A {}\n')
        # A unit test of facts reads a file of the wiki.
        self.write(
            'mods/facts/src/test/java/FactsTest.java',
            'class FactsTest { String f = "../../../../../wiki/facts/facts.json"; }\n',
        )
        self.write('wiki/facts/facts.json', '{}\n')
        self.write('wiki/texts/page.txt', 'text\n')
        self.write('README.md', 'text\n')
        # slow runs its in-game tests in two halves.
        self.write('tools/ci/halves.json', json.dumps({':mods:slow': [['t.OneGameTest']]}))
        self.write('mods/slow/src/gametest/resources/fabric.mod.json', TEST_JSON % '"t.OneGameTest", "t.TwoGameTest"')
        self.write('mods/slow/src/gametest/java/t/OneGameTest.java', test_class('OneGameTest', 'first', 'second@fire'))
        self.write('mods/slow/src/gametest/java/t/TwoGameTest.java', test_class('TwoGameTest', 'third'))
        self.base = self.commit('start')

    def git(self, *args):
        return subprocess.run(
            ['git', '-C', str(self.root), '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', *args],
            check=True, capture_output=True, text=True,
        ).stdout.strip()

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text, encoding='utf-8')

    def commit(self, message):
        self.git('add', '-A')
        self.git('commit', '-q', '--allow-empty', '-m', message)
        return self.git('rev-parse', 'HEAD')

    def plan(self, event='pull_request', base=None):
        head = self.commit('change')
        return affected.plan_for(self.root, event, base or self.base, head)

    def close(self):
        self.temp.cleanup()


class Case(unittest.TestCase):
    def setUp(self):
        self.box = Sandbox()
        self.addCleanup(self.box.close)

    def parts(self, plan):
        return {p['part']: p['tasks'] for p in plan['parts']}


class ChooseTest(Case):
    def test_one_mod(self):
        self.box.write('mods/alone/src/main/java/A.java', 'class A { int x; }\n')
        plan = self.box.plan()
        self.assertEqual(plan['mode'], 'some')
        self.assertEqual(plan['modules'], [':mods:alone', ':testbed'])
        self.assertEqual(self.parts(plan), {'rest': ':mods:alone:build :testbed:build'})

    def test_a_mod_others_build_on(self):
        self.box.write('mods/tips/src/main/java/A.java', 'class A { int x; }\n')
        plan = self.box.plan()
        # gear builds on tips directly, wands through gear.
        self.assertEqual(plan['modules'], [':mods:gear', ':mods:tips', ':mods:wands', ':testbed'])
        self.assertIn(':mods:wands: builds on :mods:gear', plan['why'])

    def test_core_means_everything(self):
        self.box.write('core/src/main/java/Core.java', 'class Core { int x; }\n')
        plan = self.box.plan()
        self.assertEqual(plan['mode'], 'all')
        self.assertEqual(
            self.parts(plan),
            {
                'slow-1': ':mods:slow:build -PtestHalf=1',
                'slow-2': ':mods:slow:runGameTest -PtestHalf=2',
                'rest': 'build -x :mods:slow:build',
            },
        )

    def test_wiki_and_text_only_skip_the_tests(self):
        self.box.write('wiki/texts/page.txt', 'more\n')
        self.box.write('README.md', 'more\n')
        self.box.write('mods/alone/README.md', 'more\n')
        self.box.write('core/CHANGELOG.md', 'more\n')
        plan = self.box.plan()
        self.assertEqual(plan['mode'], 'none')
        self.assertEqual(plan['parts'], [])

    def test_a_wiki_file_that_a_test_reads(self):
        self.box.write('wiki/facts/facts.json', '{"a": 1}\n')
        plan = self.box.plan()
        self.assertEqual(plan['modules'], [':mods:facts', ':testbed'])

    def test_offline_art_and_docs(self):
        for path in ('mods/combat/art/kit/Preview.java', 'mods/weapons/art/drafts/models3d/a.json',
                     'mods/new/art/trial/pack.mcmeta', 'mods/alone/art/pose.py', 'docs/demo.json',
                     'tools/ci/README.MD', 'docs/example.gradle', 'core/a.markdown'):
            self.box.write(path, 'x')
        self.assertEqual(self.box.plan()['parts'], [])
        self.assertEqual(self.box.plan(event='push')['mode'], 'all')
        self.box.write('mods/alone/src/main/resources/assets/models/item.json', '{}')
        self.assertEqual(self.box.plan()['modules'], [':mods:alone', ':testbed'])

    def test_inputs_to_shipped_art(self):
        for name, path in [('combat', 'art/clips/slop_combat/sword.gltf'), ('graves', 'art/game/clip.json'),
                           ('weapons', 'src/main/resources/assets/weapon_models/axe.json')]:
            self.box.write(f'mods/{name}/build.gradle', MOD)
            self.assertEqual(affected.classify(affected.Repo(self.box.root), f'mods/{name}/{path}')[:2],
                             ('modules', {f':mods:{name}'}))

    def test_unknown_path_means_everything(self):
        for path in ('odd/file.txt', '.gitignore', 'mods/no-mod-yet/src/a.png', 'testworld/data/a.json'):
            with self.subTest(path):
                box = Sandbox()
                self.addCleanup(box.close)
                box.write(path, 'x\n')
                self.assertEqual(box.plan()['mode'], 'all')

    def test_build_files_workflow_and_script_mean_everything(self):
        for path in (
            'mods/alone/build.gradle', 'mods/alone/gradle.properties', 'gradle.properties', 'settings.gradle',
            'gradle/libs.versions.toml', 'build-logic/src/main/groovy/slop.mod.gradle',
            '.github/workflows/build.yml', 'tools/ci/affected.py', 'tools/ci/halves.json',
        ):
            with self.subTest(path):
                box = Sandbox()
                self.addCleanup(box.close)
                box.write(path, '// changed\n' if path.endswith('.gradle') else '{}\n')
                self.assertEqual(box.plan()['mode'], 'all')

    def test_new_mod(self):
        # The change that adds it has a build file, so everything runs, the new mod with it.
        self.box.write('mods/fresh/build.gradle', MOD + "dependencies { compileOnly project(path: ':mods:alone') }\n")
        self.box.write('mods/fresh/src/main/java/A.java', 'class A {}\n')
        plan = self.box.plan()
        self.assertEqual(plan['mode'], 'all')
        self.assertIn(':mods:fresh', plan['modules'])
        self.assertIn('build', self.parts(plan)['rest'].split())
        # Later changes find it and its links without a change to the script.
        added = self.box.git('rev-parse', 'HEAD')
        self.box.write('mods/fresh/src/main/java/A.java', 'class A { int x; }\n')
        plan = self.box.plan(base=added)
        self.assertEqual(self.parts(plan), {'rest': ':mods:fresh:build :testbed:build'})
        added = self.box.git('rev-parse', 'HEAD')
        self.box.write('mods/alone/src/main/java/A.java', 'class A { int y; }\n')
        plan = self.box.plan(base=added)
        self.assertEqual(plan['modules'], [':mods:alone', ':mods:fresh', ':testbed'])

    def test_deleted_file(self):
        (self.box.root / 'mods/tips/src/main/java/A.java').unlink()
        plan = self.box.plan()
        self.assertEqual(plan['modules'], [':mods:gear', ':mods:tips', ':mods:wands', ':testbed'])

    def test_renamed_file_counts_at_both_places(self):
        self.box.git('mv', 'mods/alone/src/main/java/A.java', 'mods/facts/src/main/java/B.java')
        plan = self.box.plan()
        self.assertEqual(plan['modules'], [':mods:alone', ':mods:facts', ':testbed'])

    def test_file_renamed_out_of_the_core(self):
        self.box.git('mv', 'core/src/main/java/Core.java', 'mods/alone/src/main/java/Core.java')
        self.assertEqual(self.box.plan()['mode'], 'all')

    def test_deleted_mod_means_everything(self):
        self.box.git('rm', '-rq', 'mods/alone')
        self.assertEqual(self.box.plan()['mode'], 'all')

    def test_split_mod_runs_in_both_halves(self):
        self.box.write('mods/slow/src/main/java/A.java', 'class A { int x; }\n')
        plan = self.box.plan()
        self.assertEqual(
            self.parts(plan),
            {
                'slow-1': ':mods:slow:build -PtestHalf=1',
                'slow-2': ':mods:slow:runGameTest -PtestHalf=2',
                'rest': ':testbed:build',
            },
        )

    def test_only_the_testbed(self):
        self.box.write('testbed/src/main/java/Bed.java', 'class Bed { int x; }\n')
        self.assertEqual(self.box.plan()['modules'], [':testbed'])

    def test_files_taken_from_another_mod_are_a_link(self):
        self.box.write(
            'mods/gear/build.gradle',
            MOD + "tasks.named('processGametestResources') { from(rootProject.file('mods/alone/src/main/resources')) }\n",
        )
        base = self.box.commit('link')
        self.box.write('mods/alone/src/main/java/A.java', 'class A { int x; }\n')
        self.assertEqual(self.box.plan(base=base)['modules'], [':mods:alone', ':mods:gear', ':mods:wands', ':testbed'])

    def test_a_link_that_cannot_be_read_may_be_any_module(self):
        self.box.write('mods/gear/build.gradle', MOD + 'dependencies { implementation project(path: other) }\n')
        base = self.box.commit('link')
        self.box.write('mods/alone/src/main/java/A.java', 'class A { int x; }\n')
        self.assertIn(':mods:gear', self.box.plan(base=base)['modules'])

    def test_main_always_gets_everything(self):
        self.box.write('README.md', 'more\n')
        self.assertEqual(self.box.plan(event='push')['mode'], 'all')
        self.assertEqual(self.box.plan(event='')['mode'], 'all')

    def test_no_changes_means_everything(self):
        self.assertEqual(self.box.plan()['mode'], 'all')


class DoubtTest(Case):
    def test_bad_commits_mean_everything(self):
        self.box.write('README.md', 'more\n')
        head = self.box.commit('change')
        for base in ('', 'main', '$(touch x)', '0' * 40):
            with self.subTest(base):
                plan = affected.plan_for(self.box.root, 'pull_request', base, head)
                self.assertEqual(plan['mode'], 'all')
                self.assertIn('the script failed', plan['why'][0])
                self.assertIn('rest', self.parts(plan))

    def test_history_without_a_merge_base_means_everything(self):
        # As in a shallow checkout: the two commits have nothing in common.
        self.box.write('README.md', 'more\n')
        head = self.box.commit('change')
        self.box.git('checkout', '-q', '--orphan', 'other')
        other = self.box.commit('other')
        self.assertEqual(affected.plan_for(self.box.root, 'pull_request', other, head)['mode'], 'all')

    def test_broken_build_files_mean_everything_in_one_job(self):
        self.box.git('rm', '-rq', 'testbed')
        plan = self.box.plan()
        self.assertEqual(plan['parts'], affected.LAST_RESORT)

    def test_odd_folder_name_never_reaches_the_shell(self):
        self.box.write('mods/a;b/build.gradle', MOD)
        plan = self.box.plan()
        self.assertEqual(plan['parts'], affected.LAST_RESORT)

    def test_broken_halves_file_means_everything_in_one_job(self):
        self.box.write('tools/ci/halves.json', '{"oops')
        self.assertEqual(self.box.plan()['parts'], affected.LAST_RESORT)


class HalvesTest(Case):
    def repo(self):
        return affected.Repo(self.box.root)

    def test_sound(self):
        self.assertEqual(affected.check_halves(self.repo()), [])

    def test_incomplete_or_duplicate_plan_is_rejected(self):
        plan = affected.full(self.repo(), {})
        for parts in (plan['parts'][1:], plan['parts'][::2], plan['parts'] + [plan['parts'][0]]):
            with patch.object(affected, 'full', return_value={'parts': parts}):
                self.assertTrue(affected.check_halves(self.repo()))

    def test_batch_in_both_halves(self):
        self.box.write('mods/slow/src/gametest/java/t/TwoGameTest.java', test_class('TwoGameTest', 'third@fire'))
        self.assertIn('the batch "fire" is in multiple parts', '\n'.join(affected.check_halves(self.repo())))

    def test_batch_named_by_a_constant(self):
        source = test_class('TwoGameTest', 'third').replace(
            'EMPTY_STRUCTURE)', 'EMPTY_STRUCTURE, batch = BATCH)'
        ).replace('{\n', '{\n    private static final String BATCH = "fire";\n', 1)
        self.box.write('mods/slow/src/gametest/java/t/TwoGameTest.java', source)
        self.assertIn('the batch "fire" is in multiple parts', '\n'.join(affected.check_halves(self.repo())))

    def test_class_that_is_gone(self):
        self.box.write('tools/ci/halves.json', json.dumps({':mods:slow': [['t.OneGameTest', 't.Gone']]}))
        self.assertIn('t.Gone', '\n'.join(affected.check_halves(self.repo())))

    def test_empty_half(self):
        self.box.write('tools/ci/halves.json', json.dumps({':mods:slow': [[]]}))
        self.assertIn('one part has no tests', '\n'.join(affected.check_halves(self.repo())))

    def test_class_that_the_game_is_not_told_about(self):
        self.box.write('mods/slow/src/gametest/java/t/NewGameTest.java', test_class('NewGameTest', 'fourth'))
        self.assertIn('never run', '\n'.join(affected.check_halves(self.repo())))

    def test_reads_tests_however_they_are_written(self):
        self.box.write(
            'mods/slow/src/gametest/java/t/TwoGameTest.java',
            'package t;\npublic class TwoGameTest {\n'
            '    // @GameTest in a comment is none\n'
            '    @GameTest(\n            template = EMPTY_STRUCTURE,\n            timeoutTicks = 20 * (2 + 1))\n'
            '    public void manyLines(GameTestHelper helper) {}\n'
            '    @GameTest\n    @Deprecated\n    public static void twoMarks(GameTestHelper helper) {}\n'
            '    @GameTest(template = "a)b", batch = "x")\n    void text(GameTestHelper helper) {}\n}\n',
        )
        found = self.repo().test_classes(':mods:slow')['t.TwoGameTest']
        self.assertEqual(found['tests'], ['twogametest.manylines', 'twogametest.twomarks', 'twogametest.text'])
        self.assertEqual(found['batches'], {'x'})


class BalanceTest(Case):
    def test_heavy_classes_part_and_batches_stay_together(self):
        box = self.box
        box.write('mods/slow/src/gametest/java/t/TwoGameTest.java', test_class('TwoGameTest', 'third@fire', 'fourth'))
        box.write('mods/slow/src/gametest/java/t/ThreeGameTest.java', test_class('ThreeGameTest', 'fifth@ice'))
        box.write(
            'mods/slow/src/gametest/resources/fabric.mod.json',
            TEST_JSON % '"t.OneGameTest", "t.TwoGameTest", "t.ThreeGameTest"',
        )
        cases = ''.join(
            f'<testcase name="{name}" time="{time}"/>'
            for name, time in (
                ('onegametest.first', 1), ('onegametest.second', 20), ('twogametest.third', 30),
                ('twogametest.fourth', 3), ('threegametest.fifth', 40),
            )
        )
        box.write('tests.xml', f'<testsuite>{cases}</testsuite>')
        repo = affected.Repo(box.root)
        # One and Two share the batch "fire": 1 + 3 alone, 30 for the batch. Three takes 40.
        first, sums = affected.balance(repo, ':mods:slow', [box.root / 'tests.xml'])
        self.assertEqual(first, ['t.ThreeGameTest'])
        self.assertEqual(sums, [40, 34])
        # The log knows how long the batches really took.
        box.write(
            'latest.log',
            "[23:59:50] [Server thread/INFO] (Minecraft) Running test batch 'fire:0' (2 tests)...\n"
            "[00:00:40] [Server thread/INFO] (Minecraft) Running test batch 'defaultBatch:0' (2 tests)...\n"
            "[00:00:48] [Server thread/INFO] (Minecraft) Running test batch 'ice:0' (1 tests)...\n"
            '[00:00:58] [Server thread/INFO] (Minecraft) ========= 5 GAME TESTS COMPLETE IN 1.1 min ====\n',
        )
        first, sums = affected.balance(repo, ':mods:slow', [box.root / 'tests.xml', box.root / 'latest.log'])
        self.assertEqual(first, ['t.OneGameTest', 't.TwoGameTest'])
        self.assertEqual(sums, [58, 10])


class VerdictTest(Case):
    def setUp(self):
        super().setUp()
        self.box.write('mods/slow/src/main/java/A.java', 'class A { int x; }\n')
        self.plan = self.box.plan()
        self.ran = self.box.root / 'ci'
        for part in ('slow-1', 'slow-2', 'rest'):
            self.status(part, 'success')
        self.report('1', 'onegametest.first', 'onegametest.second')
        self.report('2', 'twogametest.third')

    def status(self, part, status, attempt=1):
        self.box.write(f'ci/ci-{attempt}-{part}/status', status + '\n')

    def report(self, half, *tests, attempt=1):
        cases = ''.join(f'<testcase name="{t}" time="1.5"/>' for t in tests)
        self.box.write(f'ci/ci-{attempt}-slow-{half}/mods_slow/tests-{half}.xml', f'<testsuite>{cases}</testsuite>')

    def verdict(self, build='success', choose='success', plan=None):
        needs = {
            'choose': {'result': choose, 'outputs': {'plan': json.dumps(plan or self.plan)}},
            'part': {'result': build, 'outputs': {}},
        }
        green, lines = affected.verdict(self.box.root, needs, self.ran)
        return green, '\n'.join(lines)

    def test_green(self):
        green, text = self.verdict()
        self.assertTrue(green, text)
        self.assertIn('`slow-1`, `slow-2`, `rest`', text)
        self.assertIn(':mods:slow: changed', text)
        self.assertIn('2 + 1 tests ran, 3 exist', text)

    def test_latest_duration_and_failure_details(self):
        self.box.write('ci/ci-1-rest/elapsed', '600')
        self.status('rest', 'failure', attempt=2)
        self.box.write('ci/ci-2-rest/elapsed', '151')
        self.box.write('ci/ci-2-rest/gradle', '101')
        self.box.write('ci/ci-2-rest/failures', 'core failed at 22')
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('| `rest` | failure | 2m 31s | 1m 41s |', text)
        self.assertIn('core failed at 22', text)

    def test_failed_assertion_from_xml(self):
        self.box.write('core/build/reports/gametest/tests.xml',
                       '<testsuite><testcase name="broken" time="3"><failure message="(1,2,3) late"/></testcase></testsuite>')
        with patch('builtins.print') as log:
            affected.collect(self.box.root, 'rest', 'failure', self.box.root / 'out')
            log.assert_called_once()
        self.assertIn(':core broken (3s) (1,2,3) late', (self.box.root / 'out/rest/failures').read_text())

    def test_three_parts_including_remainder(self):
        self.box.write('tools/ci/halves.json', json.dumps({':mods:slow': [['t.OneGameTest'], ['t.TwoGameTest']]}))
        self.box.write('mods/slow/src/gametest/resources/fabric.mod.json',
                       TEST_JSON % '"t.OneGameTest", "t.TwoGameTest", "t.ThreeGameTest"')
        self.box.write('mods/slow/src/gametest/java/t/ThreeGameTest.java', test_class('ThreeGameTest', 'last'))
        repo = affected.Repo(self.box.root)
        self.assertEqual(affected.check_halves(repo), [])
        self.plan = affected.choose(repo, ['mods/slow/src/main/java/A.java'])
        self.status('slow-3', 'success')
        self.assertFalse(self.verdict()[0])
        self.report('3', 'threegametest.last')
        self.assertTrue(self.verdict()[0])
        self.report('3', 'onegametest.first', 'threegametest.last')
        self.assertIn('ran in multiple parts', self.verdict()[1])

    def test_only_the_failed_half_reran(self):
        self.status('slow-1', 'failure', attempt=9)
        self.report('1', 'twogametest.third', attempt=9)
        self.assertFalse(self.verdict()[0])
        self.status('slow-1', 'success', attempt=10)
        self.report('1', 'onegametest.first', 'onegametest.second', attempt=10)
        green, text = self.verdict()
        self.assertTrue(green, text)

    def test_newer_failure_overrides_success_even_if_matrix_says_success(self):
        self.status('rest', 'failure', attempt=2)
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('`rest` reported failure', text)

    def test_rerun_cannot_borrow_a_report_or_status(self):
        self.status('slow-2', 'success', attempt=2)
        self.assertIn('part 2 left no list', self.verdict()[1])
        self.report('2', 'twogametest.third', attempt=3)
        self.assertIn('`slow-2` reported nothing', self.verdict()[1])

    def test_failed_cancelled_or_skipped_parts_are_red(self):
        for result in ('failure', 'cancelled', 'skipped', None):
            with self.subTest(result):
                self.assertFalse(self.verdict(build=result)[0])

    def test_choosing_failed_is_red(self):
        for result in ('failure', 'cancelled', 'skipped'):
            with self.subTest(result):
                self.assertFalse(self.verdict(choose=result)[0])

    def test_a_part_that_did_not_report_is_red(self):
        (self.ran / 'ci-1-rest/status').unlink()
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('`rest` reported nothing', text)

    def test_a_part_that_reported_failure_is_red(self):
        self.status('slow-2', 'failure')
        self.assertFalse(self.verdict()[0])

    def test_nothing_chosen_is_green_when_nothing_ran(self):
        nothing = {'mode': 'none', 'why': ['only text'], 'modules': [], 'parts': []}
        self.assertTrue(self.verdict(build='skipped', plan=nothing)[0])
        self.assertFalse(self.verdict(build='failure', plan=nothing)[0])
        self.assertFalse(self.verdict(build='cancelled', plan=nothing)[0])

    def test_unreadable_plan_is_red(self):
        needs = {'choose': {'result': 'success', 'outputs': {}}, 'part': {'result': 'skipped'}}
        self.assertFalse(affected.verdict(self.box.root, needs, self.ran)[0])
        needs['choose']['outputs']['plan'] = '{"parts": '
        self.assertFalse(affected.verdict(self.box.root, needs, self.ran)[0])

    def test_a_test_that_ran_in_neither_half_is_red(self):
        self.report('1', 'onegametest.first')
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('ran in no part: onegametest.second', text)

    def test_a_new_test_in_no_half_is_red(self):
        # The class exists, but neither half ran it.
        self.box.write('mods/slow/src/gametest/java/t/NewGameTest.java', test_class('NewGameTest', 'fourth'))
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('newgametest.fourth', text)

    def test_a_missing_half_is_red(self):
        (self.ran / 'ci-1-slow-2/mods_slow/tests-2.xml').unlink()
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('part 2 left no list', text)

    def test_the_same_tests_in_both_halves_are_red(self):
        self.report('2', 'onegametest.first', 'onegametest.second', 'twogametest.third')
        green, text = self.verdict()
        self.assertFalse(green)
        self.assertIn('ran in multiple parts', text)

    def test_collect(self):
        self.box.write('mods/slow/build/reports/gametest/tests-1.xml', '<testsuite/>')
        affected.collect(self.box.root, 'slow-1', 'failure', self.box.root / 'out')
        self.assertEqual((self.box.root / 'out/slow-1/status').read_text(), 'failure\n')
        self.assertTrue((self.box.root / 'out/slow-1/mods_slow/tests-1.xml').exists())


class RealRepoTest(unittest.TestCase):
    """The repository as it is."""

    def setUp(self):
        self.repo = affected.Repo(affected.ROOT)

    def test_links(self):
        links = self.repo.links()
        self.assertIn(':mods:tooltips', links[':mods:armor'])  # clientCompileOnly
        self.assertIn(':mods:weapons', links[':mods:magic'])  # implementation
        self.assertIn(':mods:graves', links[':mods:packs'])  # compileOnly
        self.assertIn(':mods:bosses', links[':mods:combat'])  # files for its in-game tests
        self.assertEqual(links[':testbed'], set(self.repo.modules()) - {':testbed'})
        for module, needs in links.items():
            self.assertNotIn(':testbed', needs, module)
            if module != ':core':
                self.assertIn(':core', needs)

    def test_a_mod_that_others_build_on(self):
        chosen = self.repo.builds_on({':mods:tooltips'})
        # Places looks for weapons in its chests, and Slop POI's unit tests read the families of places.
        self.assertEqual(chosen, {
            ':mods:tooltips', ':mods:armor', ':mods:weapons', ':mods:magic', ':mods:places', ':mods:poi', ':testbed',
        })

    def test_wiki_facts_reach_the_tests_that_read_them(self):
        self.assertEqual(affected.classify(self.repo, 'wiki/facts/armor.json')[1], {':mods:armor', ':testbed'})
        self.assertEqual(affected.classify(self.repo, 'wiki/texts/armor.md')[0], 'none')
        self.assertEqual(affected.classify(self.repo, 'docs/combat-moves/data/sword.json')[0], 'none')

    def test_large_batch(self):
        paths = [f'{folder}/src/{i}.java' for folder in self.repo.modules().values()
                 if folder.startswith('mods/') for i in range(500)]
        plan = affected.choose(self.repo, paths)
        self.assertEqual(plan['mode'], 'some')
        self.assertEqual(set(plan['modules']), set(self.repo.modules()) - {':core'})
        self.assertLess(len(json.dumps(plan)), 32000)
        self.assertEqual([p['part'] for p in plan['parts']],
                         [p['part'] for p in affected.full(self.repo, {})['parts']])

    def test_everything_covers_every_module_once(self):
        modules = set(self.repo.modules())
        plan = affected.full(self.repo, {})
        rest = next(p['tasks'] for p in plan['parts'] if p['part'] == 'rest').split()
        self.assertEqual(rest[0], 'build')
        left_out = {task[: -len(':build')] for task in rest[1:] if task != '-x'}
        elsewhere = set()
        for part in plan['parts']:
            if part['part'] != 'rest':
                for task in part['tasks'].split():
                    if task.endswith(':build'):
                        self.assertNotIn(task[: -len(':build')], elsewhere)
                        elsewhere.add(task[: -len(':build')])
        self.assertEqual(left_out, elsewhere)
        self.assertLessEqual(elsewhere, modules)
        for module in self.repo.halves():
            tasks = [p['tasks'] for p in plan['parts'] if module + ':' in p['tasks'] and p['part'] != 'rest']
            expected = [f'{module}:build -PtestHalf=1', f'{module}:runGameTest -PtestHalf=2']
            if module in (':mods:bosses', ':mods:biomes'):
                expected.append(f'{module}:runGameTest -PtestHalf=3')
            self.assertEqual(tasks, expected)

    def test_halves_are_sound(self):
        self.assertEqual(affected.check_halves(self.repo), [])

    def test_weapon_tests_are_found_without_being_listed(self):
        file = self.repo.test_folder(':testbed') / 'resources/fabric.mod.json'
        name = 'io.github.virtuouz.slop.testbed.BattleAxeFightsGameTest'
        self.assertNotIn(name, file.read_text(encoding='utf-8'))
        self.assertEqual(self.repo.registered(':testbed').count(name), 1)
        self.assertEqual(self.repo.discovered(':mods:combat'), [])

    def test_every_test_class_is_registered(self):
        for module in self.repo.modules():
            classes = self.repo.test_classes(module)
            self.assertEqual(set(classes) - set(self.repo.registered(module)), set(), module)


if __name__ == '__main__':
    unittest.main()
