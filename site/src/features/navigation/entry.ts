import type { Feature } from '../../contracts/features.ts';
// @ts-ignore Astro checks this view. Standalone tsc lacks a declaration for .astro imports.
import Bar from './Bar.astro';
// @ts-ignore Same boundary for the temporary branch menu.
import Menu from './Menu.astro';

export default {
  issue: 3,
  requires: ['index:bestiary', 'index:gear', 'index:world', 'index:guide', 'index:development',
    'home:home', 'search:search', 'guide:start'],
  providers: [
    { slot: 'header', view: Bar, client: { file: 'bar.ts', when: 'view' } },
    { slot: 'footer', view: Menu },
  ],
} satisfies Feature;
