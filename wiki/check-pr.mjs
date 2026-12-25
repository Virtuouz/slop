#!/usr/bin/env node
// Checks that a pull request that changes the game also changes the wiki, or says why it doesn't.
// The text of the pull request comes in PR_BODY: it is data from anyone and never part of a command.
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

/** Code and data that end up in a player's game. */
const GAME = /^(mods\/[^/]+|core)\/src\/(main|client)\//;
// Looks alone: their pictures on the wiki are drawn again by themselves.
const ART = /\.(png|ogg|bbmodel|md)$|\/(geo|animations|textures|sounds|looks)\//;

export const changesGame = files => files.filter(f => GAME.test(f) && !ART.test(f));
/** Facts are written by the tests, so they alone don't mean that somebody looked at the texts. */
export const changesWiki = files => files.some(f => f.startsWith('wiki/') && !f.startsWith('wiki/facts/'));

/** The reason in a line such as `Wiki: nothing to change, because only the log is different`. */
export function reason(body) {
  const line = /^[\s>*_`-]*wiki:[*_\s]*nothing to change,?\s+because\s+(.+)$/im.exec(body.replace(/<!--[\s\S]*?-->/g, ''));
  const text = line ? line[1].replace(/[`*_]/g, '').trim() : '';
  // Not the empty line of a template.
  return (text.match(/\p{L}{2,}/gu) || []).length >= 2 ? text : null;
}

export function judge(files, body) {
  const game = changesGame(files);
  if (!game.length) return { ok: true, say: 'Nothing here changes the game, so the wiki needs nothing.' };
  if (changesWiki(files)) return { ok: true, say: 'The wiki is updated too.' };
  if (reason(body)) return { ok: true, say: 'The pull request says why the wiki stays as it is.' };
  return {
    ok: false,
    say: `This changes the game, but not the wiki:\n${game.slice(0, 10).map(f => `  ${f}`).join('\n')}${game.length > 10 ? `\n  and ${game.length - 10} more` : ''}

Either bring the texts in wiki/texts up to date (wiki/README.md says how), or add a line to the
description of the pull request:

  Wiki: nothing to change, because <why players notice nothing>`,
  };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const base = process.env.BASE_SHA || '';
  if (!/^[0-9a-f]{40}$/.test(base)) {
    console.error('BASE_SHA has to be the commit the pull request starts from.');
    process.exit(1);
  }
  const files = execFileSync('git', ['diff', '--name-only', '--no-renames', '-z', `${base}...HEAD`], { encoding: 'utf8', maxBuffer: 1 << 26 }).split('\0').filter(Boolean);
  const { ok, say } = judge(files, process.env.PR_BODY || '');
  // One write for each line, none of which can be a command to the workflow: file names are quoted.
  console.log(say.replace(/::/g, ': :'));
  process.exitCode = ok ? 0 : 1;
}
