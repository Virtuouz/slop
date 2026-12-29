import type { Theme } from '../../contracts/data.ts';
import { choices, fields } from './schema.ts';

const names: Record<string, string> = {
  background: 'canvas', primary: 'copy', muted: 'support', heading: 'theme-heading',
  action: 'accent', onAction: 'on-accent', linkHover: 'link-hover', focusBase: 'focus-base',
  boundary: 'border', control: 'raised', accent: 'theme-accent', border: 'theme-border',
};

// Only themes from the current projection belong in the page.
export function themeCSS(theme: Theme): string {
  if (!/^[a-z0-9_-]+$/.test(theme.id)) throw Error('Invalid theme root');
  const root = `[data-theme="${theme.id}"]`;
  const phases = new Set<string>();
  for (const key of Object.keys(theme.tokens)) {
    const phase = key.match(/^(phase-[1-9]\d*)\./)?.[1];
    if (phase) phases.add(phase);
  }
  function rule(phase: string) {
    const selector = phase ? root + `[data-phase="${phase}"]` : root;
    const declarations = fields.flatMap(field => {
      const value = theme.tokens[phase ? phase + '.' + field : field];
      if (value === undefined) return [];
      const options: readonly string[] | undefined = choices[field as keyof typeof choices];
      if (!(options ? options.includes(value) : /^#[\da-f]{6}([\da-f]{2})?$/i.test(value))) {
        throw Error('Invalid theme token ' + field);
      }
      return ['--' + (names[field] ?? field) + ':' + value];
    });
    return selector + '{' + declarations.join(';') + '}';
  }
  return ['', ...Array.from(phases).sort()].map(rule).join('\n');
}
