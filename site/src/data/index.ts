import fs from 'node:fs';
import type { Level, Projection, Site, Snapshot } from '../contracts/data.ts';
import { freeze, project } from './project.ts';

let current: { version: number; site: Site } | undefined;
export function getSite(): Site {
  if (typeof window !== 'undefined') throw new Error('getSite is server-only');
  const file = process.env.SLOP_TEST_CATALOG || '.private/catalog.json';
  const version = fs.statSync(file).mtimeMs;
  if (current?.version === version) return current.site;
  const snapshot: Snapshot = freeze(JSON.parse(fs.readFileSync(file, 'utf8')));
  const cache = new Map<Level, Projection>();
  const site = Object.freeze({
    project(level: Level = 'blind') {
      if (!cache.has(level)) cache.set(level, project(snapshot, level));
      return cache.get(level)!;
    },
  });
  current = { version, site };
  return site;
}
