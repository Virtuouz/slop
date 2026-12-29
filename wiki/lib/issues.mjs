// The project's issues, from GitHub or from the saved sample.
import fs from 'node:fs';

// Anyone can open an issue. Only maintainers can give it one of these labels.
const OURS = /^(mod|type|area|size|status|mob|needs):[a-z0-9 -]+$/;

/** Keeps what the wiki shows, of issues that carry a label of ours. */
export function pick(raw) {
  return raw
    .filter(i => !i.pull_request)
    .map(i => ({
      number: Number(i.number),
      title: String(i.title),
      ...(i.created_at ? { created: i.created_at } : {}),
      ...(i.updated_at ? { updated: i.updated_at } : {}),
      ...(i.closed_at ? { closed: i.closed_at } : {}),
      state: i.state === 'open' ? 'open' : i.state_reason === 'not_planned' || i.state_reason === 'duplicate' ? 'dropped' : 'done',
      labels: i.labels.map(l => (typeof l === 'string' ? l : l.name)).filter(l => OURS.test(l)).sort(),
    }))
    .filter(i => Number.isInteger(i.number) && i.labels.length)
    .sort((a, b) => a.number - b.number);
}

export async function fetchIssues(repository, token) {
  const all = [];
  for (let page = 1; ; page++) {
    const answer = await fetch(`https://api.github.com/repos/${repository}/issues?state=all&per_page=100&page=${page}`, {
      headers: { accept: 'application/vnd.github+json', 'user-agent': 'wiki-build', 'x-github-api-version': '2022-11-28', ...(token ? { authorization: `Bearer ${token}` } : {}) },
      signal: AbortSignal.timeout(30_000),
    });
    if (!answer.ok) throw new Error(`GitHub answered ${answer.status} when asked for the issues`);
    const list = await answer.json();
    all.push(...list);
    if (list.length < 100) return pick(all);
  }
}

export const readSample = file => JSON.parse(fs.readFileSync(file, 'utf8'));

/** One of `done`, `work`, `ready`, `waiting`, `planned` or `dropped`. */
export function stateOf(issue) {
  if (issue.state !== 'open') return issue.state;
  if (issue.labels.includes('status:in-progress')) return 'work';
  if (issue.labels.includes('status:ready')) return 'ready';
  return issue.labels.includes('status:blocked') ? 'waiting' : 'planned';
}

/** The state of something that several issues build. */
export function together(issues) {
  const states = issues.map(stateOf).filter(s => s !== 'dropped');
  if (states.length && states.every(s => s === 'done')) return 'done';
  return states.some(s => s === 'work' || s === 'done') ? 'work' : 'planned';
}
