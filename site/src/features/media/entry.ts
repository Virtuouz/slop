import type { Feature } from '../../contracts/features.ts';
// @ts-ignore Astro checks this component separately. Plain tsc has no .astro declaration.
import Picture from './Picture.astro';

export default {
  issue: 5,
  providers: [{ slot: 'media', view: Picture, client: { file: 'fallback.ts', when: 'view' } }],
} satisfies Feature;
