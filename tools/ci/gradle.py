"""Run the chosen Gradle tasks, backing off if a repository refuses a download."""

import re
import subprocess
import sys
import time

RATE_LIMIT = re.compile(
    r'Received status code 429 from server|Server returned HTTP response code: 429 for URL',
    re.I,
)


def run(tasks):
    for delay in (0, 30, 90):
        if delay:
            print(f'Download rate limited. Retrying in {delay} seconds.', flush=True)
            time.sleep(delay)
        limited = False
        with subprocess.Popen(['./gradlew', *tasks], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                              text=True, errors='replace') as process:
            for line in process.stdout:
                print(line, end='', flush=True)
                if RATE_LIMIT.search(line):
                    limited = True
        if process.returncode == 0 or not limited:
            break
    return process.returncode


if __name__ == '__main__':
    sys.exit(run(sys.argv[1:]))
