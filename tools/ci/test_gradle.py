"""Exercise retries with a local stand-in for the Gradle wrapper."""

from contextlib import chdir
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import gradle

LIMIT = "Could not GET 'https://example.invalid/a.jar'. Received status code 429 from server: Too Many Requests"


class RetryTest(unittest.TestCase):
    def run_tasks(self, *failures):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            wrapper = root / 'gradlew'
            wrapper.write_text('''#!/bin/sh
echo "$@" >> calls
n=$(wc -l < calls)
if test -f "$n"; then
    cat "$n" >&2
    exit 7
fi
''')
            wrapper.chmod(0o755)
            for n, failure in enumerate(failures, 1):
                (root / str(n)).write_text(failure)
            with chdir(root), patch('gradle.time.sleep') as sleep, patch('builtins.print'):
                result = gradle.run([':mods:slow:build', '-PtestHalf=1'])
            delays = [call.args[0] for call in sleep.call_args_list]
            self.assertEqual((root / 'calls').read_text().splitlines(),
                             [':mods:slow:build -PtestHalf=1'] * (1 + len(delays)))
            return result, delays

    def test_rate_limit_then_success(self):
        self.assertEqual(self.run_tasks(LIMIT), (0, [30]))

    def test_persistent_rate_limit_still_fails(self):
        self.assertEqual(self.run_tasks(LIMIT, LIMIT, LIMIT), (7, [30, 90]))

    def test_failure_after_retry_is_final(self):
        self.assertEqual(self.run_tasks(LIMIT, 'There were failing tests.'), (7, [30]))

    def test_no_retry_for_other_errors(self):
        for error in ('429 tests completed, 1 failed', 'HTTP 429 Too Many Requests in test',
                      LIMIT.replace('429', '404')):
            self.assertEqual(self.run_tasks(error), (7, []))
