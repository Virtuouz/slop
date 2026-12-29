import type { Island } from '../../contracts/features.ts';

export const mount: Island['mount'] = (root, _, signal) => {
  for (const tip of root.querySelectorAll<HTMLDetailsElement>('.folio-tip')) {
    const trigger = tip.querySelector('summary')!;
    let pointing = false;
    const close = () => { tip.open = false; };
    trigger.addEventListener('pointerdown', () => { pointing = true; }, { signal });
    trigger.addEventListener('pointercancel', () => { pointing = false; }, { signal });
    trigger.addEventListener('focus', () => {
      if (!pointing) tip.open = true;
      pointing = false;
    }, { signal });
    trigger.addEventListener('click', () => { pointing = false; }, { signal });
    tip.addEventListener('pointerleave', event => {
      if (event.pointerType === 'mouse' && !tip.matches(':focus-within')) close();
    }, { signal });
    trigger.addEventListener('blur', () => {
      pointing = false;
      if (!tip.matches(':hover')) close();
    }, { signal });
    document.addEventListener('pointerdown', event => {
      if (!tip.contains(event.target as Node)) close();
    }, { signal });
    document.addEventListener('keydown', event => {
      if (event.key === 'Escape') close();
    }, { signal });
  }
};
