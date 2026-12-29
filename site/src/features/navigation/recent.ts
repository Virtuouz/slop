import { changed, storage } from '../../contracts/preferences.ts';
import type { Island } from '../../contracts/features.ts';

export const mount: Island['mount'] = (bar, _scope, signal) => {
  const template = document.querySelector<HTMLTemplateElement>('[data-visits]')!;
  const entries: string[][] = JSON.parse(template.content.textContent!);
  const refresh = () => {
    let list;
    try { list = JSON.parse(localStorage.getItem(storage.recent) || '[]'); } catch { list = []; }
    const links: HTMLAnchorElement[] = [];
    for (const id of new Set(Array.isArray(list) ? list : [])) {
      const entry = entries.find(([key]) => key === id);
      if (!entry || id === template.dataset.current) continue;
      const a = document.createElement('a');
      a.href = entry[1];
      a.textContent = entry[2];
      links.push(a);
      if (links.length === 3) break;
    }
    for (const group of bar.querySelectorAll<HTMLElement>('[data-recent]')) {
      group.replaceChildren(group.firstElementChild!, ...links.map(a => a.cloneNode(true)));
      group.hidden = !links.length;
    }
  };
  refresh();
  document.addEventListener(changed, refresh, { signal });
  addEventListener('storage', refresh, { signal });
  bar.addEventListener('toggle', refresh, { capture: true, signal });
};
