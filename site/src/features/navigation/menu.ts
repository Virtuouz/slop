import type { Island } from '../../contracts/features.ts';

export const mount: Island['mount'] = (bar, scope, signal) => {
  const outer = bar.querySelector<HTMLDetailsElement>('details.folio-sections')!;
  const inner = () => bar.querySelector<HTMLDetailsElement>('[name=sections][open]');
  function close(panel: HTMLDetailsElement, focus = true) {
    panel.open = false;
    if (focus) panel.querySelector('summary')!.focus({ preventScroll: true });
  }
  function dismiss(focus: boolean) {
    const active = inner();
    if (active) close(active, focus && !outer.open);
    if (outer.open) close(outer, focus);
  }
  document.addEventListener('keydown', event => {
    if (event.key !== 'Escape') return;
    const active = inner() || (outer.open && outer);
    if (active) {
      event.preventDefault();
      close(active);
    }
  }, { signal });
  document.addEventListener('click', event => {
    const target = event.target as Element;
    if (!target.closest('.folio-sections')) dismiss(!target.closest('a,button,input,summary'));
    else if (target.closest('a')) dismiss(false);
  }, { signal });
  outer.addEventListener('toggle', () => {
    const active = inner();
    if (!outer.open && active) close(active, false);
  }, { signal });
  matchMedia('(max-width: 72rem)').addEventListener('change', () => dismiss(false), { signal });
  signal.addEventListener('abort', () => dismiss(false), { once: true });
  outer.dataset.menuReady = '';
  void import('./recent.ts').then(({ mount }) => {
    if (!signal.aborted) mount(bar, scope, signal);
  });
};
