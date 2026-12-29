import type { Island } from '../../contracts/features.ts';
import { changed, storage } from '../../contracts/preferences.ts';

export const mount: Island['mount'] = (root, scope, signal) => {
  const bar = root.querySelector<HTMLElement>('.folio')!;
  if (bar.hasAttribute('data-scene-bar')) {
    const edge = document.querySelector('[data-scene], main > section:first-child, main > h1');
    const update = () => bar.toggleAttribute('data-compact', !!edge && edge.getBoundingClientRect().bottom <= 64);
    update();
    addEventListener('scroll', update, { passive: true, signal });
    addEventListener('resize', update, { signal });
  }

  const template = document.querySelector<HTMLTemplateElement>('[data-visits]')!;
  const entries: string[][] = JSON.parse(template.content.textContent!);
  const allowed = new Set(entries.map(([id]) => id));
  const remember = () => {
    const visit = entries.find(([, link]) => link === location.pathname + location.hash)?.[0] || template.dataset.current;
    try {
      let prior;
      try { prior = JSON.parse(localStorage.getItem(storage.recent) || '[]'); } catch { prior = []; }
      const ids = new Set([visit, ...(Array.isArray(prior) ? prior : [])]);
      const current = [...ids].filter(id => allowed.has(id)).slice(0, 5);
      localStorage.setItem(storage.recent, JSON.stringify(current));
    } catch { /* Private browsing can deny storage. */ }
  };
  remember();
  document.addEventListener(changed, remember, { signal });
  addEventListener('hashchange', remember, { signal });

  const activate = async () => {
    const { mount } = await import('./menu.ts');
    if (!signal.aborted) mount(bar, scope, signal);
  };

  if (bar.querySelector('details[open]')) void activate();
  else bar.addEventListener('toggle', activate, { capture: true, once: true, signal });
  bar.dataset.ready = '';
};
