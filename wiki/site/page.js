// What a page does by itself: surprises, the 3D view, clips, search and the filter of the progress.
const calm = matchMedia('(prefers-reduced-motion: reduce)');
let stage = null;

async function start(root) {
  const found = root.querySelector('[data-viewer]');
  if (found) {
    const { view } = await import('./viewer.js');
    stage = { box: found, ...view(found) };
  }
  if (calm.matches) return;
  // Clips play while they can be seen.
  const seen = new IntersectionObserver(list => list.forEach(e => (e.isIntersecting ? e.target.play().catch(() => {}) : e.target.pause())), { threshold: 0.6 });
  root.querySelectorAll('.clip video').forEach(v => seen.observe(v));
}

document.addEventListener('click', e => {
  const veil = e.target.closest('.veil button')?.closest('.veil');
  if (veil) {
    const box = document.createElement(veil.localName);
    box.className = veil.className.replace(/\b(veil|card)\b/g, '').trim();
    box.innerHTML = new TextDecoder().decode(Uint8Array.from(atob(veil.dataset.veil), c => c.charCodeAt(0)));
    veil.replaceWith(box);
    // The button is gone, so the keyboard goes on from what it showed.
    const next = box.querySelector('h1, h2, h3, a') || box;
    if (!next.matches('a')) next.tabIndex = -1;
    next.focus({ preventScroll: true });
    start(box);
  }
  const see = e.target.closest('[data-play], [data-choose]');
  if (see && stage) {
    if (see.dataset.choose) stage.choose(see.dataset.choose, see.dataset.value);
    else stage.play(+see.dataset.model, see.dataset.play);
    stage.box.scrollIntoView({ behavior: calm.matches ? 'auto' : 'smooth', block: 'center' });
    stage.box.querySelector('canvas').focus({ preventScroll: true });
  }
});

const filter = document.querySelector('[data-filter]');
if (filter) {
  filter.parentElement.hidden = false;
  filter.onchange = () => {
    document.querySelectorAll('.issues > li').forEach(li => { li.hidden = !!filter.value && !(li.dataset.areas || '').split(' ').includes(filter.value); });
    document.querySelectorAll('.part').forEach(p => {
      const left = p.querySelectorAll('.issues > li:not([hidden])').length;
      p.hidden = !left;
      p.querySelector('h2 .soft').textContent = left;
    });
  };
  // A browser may remember the choice of the last visit.
  if (filter.value) filter.onchange();
}

const search = document.querySelector('[data-search]');
if (search) find(search);

async function find(box) {
  const field = box.querySelector('input'), status = box.querySelector('[role=status]'), results = box.querySelector('.results');
  const simple = s => s.normalize('NFD').replace(/\p{M}/gu, '').replace(/’/g, "'").toLowerCase();
  field.value = new URLSearchParams(location.search).get('q') || '';
  let all;
  try {
    all = (await (await fetch(box.dataset.search)).json()).map(e => ({ ...e, title: simple(e.t), text: ` ${simple(`${e.t} ${e.k} ${e.x}`).replace(/[^\p{L}\p{N}]+/gu, ' ')}` }));
  } catch {
    status.textContent = 'The list to search in could not be loaded. Reload the page to try again.';
    return;
  }
  const look = () => {
    const words = simple(field.value).split(/[^\p{L}\p{N}]+/u).filter(Boolean);
    const rank = e => (e.title === words.join(' ') ? 0 : words.every(w => e.title.includes(w)) ? 1 : 2) + (e.k.startsWith('Page') ? 0 : 0.5);
    const hits = words.length ? all.filter(e => words.every(w => e.text.includes(` ${w}`))).sort((a, b) => rank(a) - rank(b)) : [];
    status.textContent = !words.length ? '' : hits.length ? `${hits.length} found` : 'Nothing found. Surprises are never part of the results.';
    results.replaceChildren(...hits.slice(0, 60).map(e => {
      const li = document.createElement('li'), a = document.createElement('a'), kind = document.createElement('span'), p = document.createElement('p');
      a.href = document.body.dataset.base + e.u;
      a.textContent = e.t;
      kind.className = 'soft';
      kind.textContent = ` ${e.k}`;
      p.textContent = e.x.length > 160 ? `${e.x.slice(0, 157)}…` : e.x;
      li.append(a, kind, p);
      return li;
    }));
  };
  field.oninput = () => { history.replaceState(null, '', `?q=${encodeURIComponent(field.value)}`); look(); };
  box.querySelector('form').onsubmit = e => { e.preventDefault(); look(); };
  look();
  field.focus();
}

start(document);
