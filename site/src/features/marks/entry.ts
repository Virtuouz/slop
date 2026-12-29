import type { Feature } from '../../contracts/features.ts';
// @ts-ignore Plain tsc lacks Astro's component loader. astro check resolves the import.
import Icon from './Icon.astro';
// @ts-ignore Same loader for the private guide until 00 registers a specimen slot.
export { default as Specimens } from './Specimens.astro';

export default {
  issue: 2,
  providers: [{ slot: 'icon', view: Icon }],
} satisfies Feature;
