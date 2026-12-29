// The destination needs this listener before the first reveal, before island intersection.
const key = 'slop.portrait';
let selected: HTMLImageElement | undefined;
let current: ViewTransition | null = null;

function eligible() {
  return document.documentElement.dataset.effects === 'on' && !matchMedia('(prefers-reduced-motion: reduce)').matches;
}
function permitted(image: HTMLImageElement) {
  return image.complete && image.naturalWidth && image.getClientRects().length &&
    !image.closest('[hidden],[inert],[data-veil],[aria-hidden="true"]');
}
function carry(image: HTMLImageElement, transition: ViewTransition) {
  current = transition;
  image.style.viewTransitionName = 'portrait';
  transition.finished.finally(() => {
    image.style.removeProperty('view-transition-name');
    current = null;
  });
}

// A key or tap while waiting for artwork also dismisses the introduction.
for (const type of ['keydown', 'pointerdown', 'pagehide', 'scroll']) {
  addEventListener(type, () => document.documentElement.setAttribute('data-skip-intro', ''),
    { once: true, passive: true, capture: true });
}

if ('onpageswap' in window && 'onpagereveal' in window) {
  document.addEventListener('slop:preferences', () => {
    if (!eligible()) current?.skipTransition();
  });
  document.addEventListener('click', event => {
    selected = undefined;
    if (!(event.target instanceof Element) || event.button || event.ctrlKey || event.metaKey ||
        event.altKey || event.shiftKey || !eligible()) return;
    const link = event.target.closest('a[href]');
    const images = link?.querySelectorAll<HTMLImageElement>('img[data-portrait]');
    if (images?.length === 1 && permitted(images[0])) selected = images[0];
  }, true);
  addEventListener('pageswap', event => {
    const transition = event.viewTransition;
    const image = selected;
    selected = undefined;
    if (!transition) return;
    const link = image?.closest('a');
    if (image && link && !link.hash && link.href === event.activation?.entry.url &&
        event.activation.navigationType === 'push' && eligible() && permitted(image)) {
      try {
        sessionStorage.setItem(key, JSON.stringify([link.href, image.dataset.portrait]));
        carry(image, transition);
        return;
      } catch { /* Storage is optional. */ }
    }
    transition.skipTransition();
  });
  addEventListener('pagereveal', event => {
    const transition = event.viewTransition;
    try {
      const pending = sessionStorage.getItem(key);
      sessionStorage.removeItem(key);
      const share = document.querySelector<HTMLElement>('.effects-switch')?.dataset.subject;
      const heroes = document.querySelectorAll<HTMLImageElement>('img[data-hero]');
      if (transition && eligible() && share && pending === JSON.stringify([location.href, share]) &&
          heroes.length === 1 && heroes[0].dataset.hero === share && permitted(heroes[0])) {
        heroes[0].dataset.carried = '';
        carry(heroes[0], transition);
        return;
      }
    } catch { /* Leave navigation alone. */ }
    transition?.skipTransition();
  });
}
