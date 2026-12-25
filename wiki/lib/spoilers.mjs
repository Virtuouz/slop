// Surprises. What they are about is only in the page in a coded form until someone asks for it, so
// that neither the search of a browser nor a search engine nor a link preview gives it away.
import crypto from 'node:crypto';
import fs from 'node:fs';
import { escape } from './html.mjs';

export const code = html => Buffer.from(html, 'utf8').toString('base64');

/** An address that says nothing. */
export const hiddenName = id => crypto.createHash('sha256').update(`slop-wiki:${id}`).digest('hex').slice(0, 10);

/** @param tag the element, which keeps its place in a list or grid */
export const veil = (html, { teaser = 'A surprise', tag = 'div', kind = '' } = {}) =>
  `<${tag} class="veil ${kind}" data-veil="${code(html)}"><p><b>${escape(teaser)}</b><span>Hidden, as finding out is half the fun.</span></p><button type="button">Show it</button></${tag}>`;

export function readSpoilers(file) {
  const { issues, words } = JSON.parse(fs.readFileSync(file, 'utf8'));
  return {
    issues: new Set(issues),
    words,
    /** Also hides an issue that nobody marked, if its title names a surprise. */
    hides(issue) {
      return this.issues.has(issue.number) || leaks(issue.title, words).length > 0;
    },
  };
}

/** The secrets that can be read in a text without a click. */
export function leaks(text, secrets) {
  const open = text.replace(/data-veil="[^"]*"/g, '');
  return secrets.filter(s => {
    const safe = s.trim().replace(/[.*+?^${}()|[\]\\]/g, '\\$&').replace(/['’]/g, "(?:'|’|&#39;)");
    return new RegExp(`(?<![\\p{L}\\p{N}])${safe}(?![\\p{L}\\p{N}])`, 'iu').test(open);
  });
}
