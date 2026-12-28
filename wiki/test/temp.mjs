// The folders the tests build in. A project copy and a site in each take hundreds of megabytes, so they must go even
// when a run is stopped, which the test runner's after() doesn't see to.
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

// Only ever these: what mkdtemp makes of the names below.
const NAME = /^wiki-(gear|reference|test)-[A-Za-z0-9]{6}$/;
const DAY = 24 * 60 * 60 * 1000;

// A signal's listener would wait for the tests, which don't yield, and keep them from stopping. So a small process of
// its own, out of reach of Ctrl+C, waits for this one to be gone, however it went: its input ends then.
const WATCH = 'process.stdin.on("end", () => require("node:fs").rmSync(process.argv[1], { recursive: true, force: true, maxRetries: 5 })).resume();';

function watch(place) {
  const watcher = spawn(process.execPath, ['-e', WATCH, place], { detached: true, stdio: ['pipe', 'ignore', 'ignore'] });
  watcher.unref();
  watcher.stdin.unref();
}

/** Removes what runs of over a day ago left behind, of this user. */
export function sweep(tmp = os.tmpdir(), now = Date.now()) {
  for (const name of fs.readdirSync(tmp)) {
    if (!NAME.test(name)) continue;
    const place = path.join(tmp, name);
    try {
      const is = fs.lstatSync(place);
      if (is.isDirectory() && is.uid === process.getuid?.() && now - is.mtimeMs > DAY) fs.rmSync(place, { recursive: true, force: true });
    } catch {
      // Gone already, or not ours to remove.
    }
  }
}

/** A new folder for one test file: kind is gear, reference or test. */
export function folder(kind) {
  sweep();
  const place = fs.mkdtempSync(path.join(os.tmpdir(), `wiki-${kind}-`));
  watch(place);
  process.once('exit', () => fs.rmSync(place, { recursive: true, force: true }));
  return place;
}

// Pictures and models are four fifths of the project's size, and no test writes into them.
const LINKED = /\.png$|[\\/]assets[\\/][^\\/]+[\\/](geo|animations|looks)[\\/]/;
const originals = new Map();

function copy(from, to) {
  const is = fs.statSync(from);
  if (is.isDirectory()) {
    fs.mkdirSync(to, { recursive: true });
    for (const name of fs.readdirSync(from)) copy(path.join(from, name), path.join(to, name));
    return;
  }
  if (LINKED.test(from)) {
    try {
      fs.linkSync(from, to);
      originals.set(from, is.mtimeMs);
      return;
    } catch {
      // The temporary folder is on another disk.
    }
  }
  fs.copyFileSync(from, to);
}

/** Copies what the wiki reads of the project at root. Linked files may be read and copied, never written. */
export function copyProject(root, to) {
  for (const mod of ['core', 'testbed', ...fs.readdirSync(path.join(root, 'mods')).map(m => `mods/${m}`)]) {
    for (const part of ['src', 'sample-config.json', 'build.gradle', 'gradle.properties']) {
      if (fs.existsSync(path.join(root, mod, part))) copy(path.join(root, mod, part), path.join(to, mod, part));
    }
  }
  for (const part of ['facts', 'site', 'spoilers.json']) copy(path.join(root, 'wiki', part), path.join(to, 'wiki', part));
}

/** The project's own files that a test wrote into through a link, which none may. */
export const written = () => [...originals].filter(([file, time]) => fs.statSync(file).mtimeMs !== time).map(([file]) => file);
