import type { Island } from '../../contracts/features.ts';
import { apply, changed, read, write } from '../../contracts/preferences.ts';
import { emit } from '../../contracts/events.ts';

export const mount: Island['mount'] = (root, scope, signal) => {
  const button = root.querySelector<HTMLButtonElement>('.effects-switch')!;
  function sync() {
    const on = document.documentElement.dataset.effects === 'on';
    // Bootstrap has a separate in-memory store when storage is denied.
    if (on && !read().effects) return apply(read());
    button.setAttribute('aria-checked', String(on));
    button.disabled = read().fieldGuide || matchMedia('(prefers-reduced-motion: reduce)').matches;
  }
  sync();
  document.addEventListener(changed, sync, { signal });
  button.addEventListener('click', () => {
    const prefs = read(), enabled = !prefs.effects;
    write({ ...prefs, effects: enabled });
    emit('effects', { ...scope, source: 'user', enabled });
  }, { signal });
};
