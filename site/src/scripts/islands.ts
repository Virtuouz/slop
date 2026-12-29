import type { Island } from '../contracts/features.ts';
import type { Key } from '../contracts/data.ts';
import { changed } from '../contracts/preferences.ts';
import { emit } from '../contracts/events.ts';

function start() {
  const lifetime = new AbortController(), { signal } = lifetime;
  const loaded = new WeakSet<HTMLElement>();
  const scope = (root: HTMLElement) => ({
    record: root.dataset.record as Key, instance: root.dataset.instance!,
  });
  async function launch(root: HTMLElement) {
    if (loaded.has(root)) return;
    loaded.add(root);
    try {
      const island: Island = await import(root.dataset.client!);
      if (signal.aborted || !root.isConnected) return;
      const dispose = island.mount(root, scope(root), signal);
      if (dispose) signal.addEventListener('abort', dispose, { once: true });
    } catch {
      loaded.delete(root);
      root.dataset.unavailable = 'true';
    }
  }
  const observer = new IntersectionObserver(entries => {
    for (const entry of entries) if (entry.isIntersecting) {
      observer.unobserve(entry.target);
      void launch(entry.target as HTMLElement);
    }
  });
  document.querySelectorAll<HTMLElement>('[data-client]').forEach(root => {
    if (root.dataset.when === 'click') root.addEventListener('click', () => launch(root), { signal });
    else observer.observe(root);
  });
  document.querySelectorAll<HTMLButtonElement>('button[data-veil]').forEach(button => {
    const content = button.nextElementSibling!;
    const close = () => {
      content.replaceChildren();
      button.textContent = 'Show it';
      button.setAttribute('aria-expanded', 'false');
    };
    button.addEventListener('click', () => {
      const open = !content.hasChildNodes();
      if (open) {
        const bytes = Uint8Array.from(atob(button.dataset.veil!), c => c.charCodeAt(0));
        const lines: string[] = JSON.parse(new TextDecoder().decode(bytes));
        for (const text of lines) {
          const p = document.createElement('p');
          p.textContent = text;
          content.append(p);
        }
        button.textContent = 'Hide it';
        button.setAttribute('aria-expanded', 'true');
      } else close();
      emit('reveal', { ...scope(button), open, level: 'blind', source: 'user' });
    }, { signal });
    document.addEventListener(changed, close, { signal });
    signal.addEventListener('abort', close, { once: true });
  });
  addEventListener('pagehide', () => { observer.disconnect(); lifetime.abort(); }, { once: true });
}
start();
addEventListener('pageshow', event => { if (event.persisted) start(); });
