import type { Feature } from '../../contracts/features.ts';
// @ts-ignore Astro checks component props, standalone tsc has no .astro loader.
import Effects from './Effects.astro';
// @ts-ignore Same standalone tsc limitation.
import Atmosphere from './Atmosphere.astro';

export default {
  issue: 6,
  providers: [
    { slot: 'preferences', order: 6, view: Effects, client: { file: 'effects.ts', when: 'view' } },
    { slot: 'motion', view: Atmosphere, client: { file: 'ambient.ts', when: 'view' } },
  ],
} satisfies Feature;
