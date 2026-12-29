import type { Level } from './data.ts';
export const storage = {
  preferences: 'slop.preferences.v1', recent: 'slop.recent.v1', defeated: 'slop.defeated.v1'
} as const;
export const changed = 'slop:preferences';
export interface Preferences { level: Level; effects: boolean; fieldGuide: boolean }
export const defaults: Preferences = Object.freeze({ level: 'blind', effects: true, fieldGuide: false });
export function parse(value: string | null): Preferences {
  try {
    const { level, effects, fieldGuide } = JSON.parse(value || 'null');
    if (['blind', 'guided', 'complete'].includes(level) && typeof effects === 'boolean' &&
      typeof fieldGuide === 'boolean') return { level, effects, fieldGuide };
  } catch { /* A blocked store or invalid JSON starts blind. */ }
  return defaults;
}
let session: Preferences | undefined;
export function read(): Preferences {
  if (session) return session;
  try { return parse(localStorage.getItem(storage.preferences)); } catch { return defaults; }
}
export const motion = (prefs: Preferences, reduced: boolean) => prefs.effects && !prefs.fieldGuide && !reduced;
export function apply(prefs: Preferences) {
  const root = document.documentElement.dataset;
  root.level = prefs.level;
  root.effects = motion(prefs, matchMedia('(prefers-reduced-motion: reduce)').matches) ? 'on' : 'off';
  root.fieldGuide = String(prefs.fieldGuide);
  document.dispatchEvent(new CustomEvent<Preferences>(changed, { detail: prefs }));
}
export function write(next: Preferences) {
  const prefs = parse(JSON.stringify(next));
  try { localStorage.setItem(storage.preferences, JSON.stringify(prefs)); session = undefined; }
  catch { session = prefs; }
  apply(prefs);
}
export function observe(signal: AbortSignal) {
  const update = () => apply(read());
  addEventListener('storage', event => {
    if (!event.key || event.key === storage.preferences) { session = undefined; update(); }
  }, { signal });
  addEventListener('pageshow', update, { signal });
  matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', update, { signal });
  update();
}
