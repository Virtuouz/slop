import type { Color, Problems, Sources, Values } from './schema.ts';

// Composite in sRGB before linearizing the visible channels.
function over(hex: string, backing: number[] = []) {
  const alpha = hex.length === 9 ? parseInt(hex.slice(7), 16) / 255 : 1;
  return [1, 3, 5].map((start, i) =>
    alpha * parseInt(hex.slice(start, start + 2), 16) / 255 + (1 - alpha) * (backing[i] ?? 0));
}

function luminance(rgb: number[]) {
  const [r, g, b] = rgb.map(c => c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

export function contrast(file: string, values: Values, sources: Sources, problems: Problems) {
  function check(ink: Color, base: Color, minimum: number, state?: Color) {
    const backing = over(values[base]);
    const bg = state ? over(values[state], backing) : backing;
    const a = luminance(over(values[ink], bg)), b = luminance(bg);
    const ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    if (ratio < minimum) {
      const pair = [sources[ink], state && sources[state], sources[base]].filter(Boolean).join(' over ');
      problems.add(file, `${pair} gives ${ratio.toFixed(3)}:1, require ${minimum}:1`);
    }
  }
  check('focus', 'focusBase', 3);
  for (const base of ['background', 'surface'] as const) {
    for (const action of ['link', 'linkHover', 'action'] as const) {
      check(action, base, 4.5);
      check('onAction', base, 4.5, action);
    }
    check('linkHover', base, 4.5, 'control');
    check('primary', base, 4.5);
    check('muted', base, 4.5);
    check('heading', base, 3);
    check('boundary', base, 3);
    check('focus', base, 3);
    for (const state of ['control', 'hover', 'selected'] as const) {
      check('primary', base, 4.5, state);
      check('boundary', base, 3, state);
      check('focus', base, 3, state);
    }
  }
}
