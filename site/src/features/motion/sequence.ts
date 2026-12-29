import type { Motion } from '../../contracts/features.ts';
// The ambient client only needs the event name, not the storage module.
export const changed: typeof import('../../contracts/preferences.ts').changed = 'slop:preferences';

const seen = new Set<string>();
type Sequence = (input: Motion) => () => void;

// Only decorative layers participate. The title, artwork and controls stay at rest.
export const sequence: Sequence = ({ root, signal, enabled }) => {
  const layers = [...root.querySelectorAll<HTMLElement>('[data-beat]')];
  const stop = new AbortController();
  let timeline: gsap.core.Timeline | undefined;
  function finish() {
    stop.abort();
    timeline?.kill();
    for (const layer of layers) {
      layer.style.removeProperty('--light');
      layer.style.removeProperty('--trace');
    }
  }
  const id = 'slop.intro.' + location.pathname;
  const navigation = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming;
  if (!enabled || document.documentElement.hasAttribute('data-skip-intro') || signal.aborted || document.hidden || location.hash || scrollY ||
      navigation?.type !== 'navigate' || root.querySelector('[data-carried]') ||
      document.documentElement.dataset.effects !== 'on' || seen.has(id) || layers.length < 2) return () => {};
  seen.add(id);
  try {
    if (sessionStorage.getItem(id)) return () => {};
    sessionStorage.setItem(id, '1');
  } catch { /* The document still remembers. */ }

  const options = { signal: stop.signal, capture: true, passive: true };
  for (const event of ['pointerdown', 'keydown', 'focusin', 'scroll', 'wheel', 'pagehide', 'blur'])
    window.addEventListener(event, finish, options);
  document.addEventListener('visibilitychange', finish, options);
  document.addEventListener(changed, finish, options);
  signal.addEventListener('abort', finish, options);
  void import('gsap').then(({ gsap }) => {
    if (stop.signal.aborted) return;
    timeline = gsap.timeline({ onComplete: finish });
    const step = .6 / (layers.length - 1);
    layers.forEach((layer, index) => {
      layer.style.setProperty('--light', '0');
      const light = { value: 0 };
      timeline!.to(light, {
        value: 1, duration: .36, ease: 'power1.out',
        onUpdate() {
          layer.style.setProperty('--light', String(light.value));
          layer.style.setProperty('--trace', (1 - light.value) * 100 + '%');
        },
      }, step * index);
    });
  }).catch(finish);
  return finish;
};
