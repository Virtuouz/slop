import { levels } from '../contracts/data.ts';
import type { Entry, Key, Kind, Level, Model, Projection, SearchDocument, Snapshot } from '../contracts/data.ts';

export function freeze<T>(value: T): T {
  if (value && typeof value === 'object' && !Object.isFrozen(value)) {
    Object.freeze(value);
    Object.values(value).forEach(freeze);
  }
  return value;
}

export function project(snapshot: Snapshot, requested: Level = 'blind'): Projection {
  const level = levels.includes(requested) ? requested : 'blind';
  const allowed = (v: Level) => levels.includes(v) && levels.indexOf(v) <= levels.indexOf(level);
  const complete = level === 'complete';
  const issues = snapshot.issues.filter(i => allowed(i.visibility));
  const numbers = new Set(issues.map(i => i.number));
  const known = new Set(snapshot.records.map(r => r.key));
  const visible = new Set(snapshot.records.filter(r => allowed(r.visibility)).map(r => r.key));
  const clips = new Set<string>();
  const model = (m: Model) => level === 'blind' ? { ...m, forms: m.forms.slice(0, 1) } : m;
  const records = snapshot.records.map((original): Entry => {
    if (!visible.has(original.key)) return {
      kind: 'veil', id: original.share, key: `veil:${original.share}`, share: original.share,
      title: 'A surprise', summary: 'Open this entry to reveal what lies behind it.', source: '',
      state: 'unknown', blocks: [], links: [], related: [], issues: [], visibility: 'blind',
      anchors: [], clips: [], detail: null,
    };
    const r = structuredClone(original);
    r.issues = r.issues.filter(n => numbers.has(n));
    r.related = r.related.filter(k => visible.has(k));
    r.links = r.links.filter(l => !('key' in l) || visible.has(l.key));
    r.clips.forEach(id => clips.add(id));
    const hidden = new Set<string>();
    if (r.kind === 'command' || r.kind === 'settings') {
      for (const row of r.detail.entries) if (row.secret && !complete) hidden.add(row.id);
      if (r.kind === 'settings') r.detail.entries = r.detail.entries.filter(e => !hidden.has(e.id));
      else r.detail.entries = r.detail.entries.filter(e => !hidden.has(e.id));
    }
    if (r.kind === 'boss' || r.kind === 'tier' || r.kind === 'follower') {
      const d = r.detail;
      d.followers = d.followers.filter(k => visible.has(k));
      if (d.order.some(k => !visible.has(k))) delete d.gate;
      d.order = d.order.filter(k => visible.has(k));
      const excluded = new Set<string>();
      for (const a of d.attacks) {
        if (allowed(a.visibility)) {
          if (a.clipId) clips.add(a.clipId);
        } else {
          hidden.add(a.id);
          if (a.model && a.model !== d.models[0]?.id) excluded.add(a.model);
        }
      }
      d.attacks = d.attacks.filter(a => !hidden.has(a.id));
      d.models = d.models.filter(m => !excluded.has(m.id)).map(model);
      for (const p of d.phases) {
        p.attackIds = p.attackIds?.filter(id => !hidden.has(id));
        if (level === 'blind') delete p.form;
      }
      for (const g of d.loot) {
        g.entries = g.entries.filter(e => {
          const key = `item:${e.item.split(':').at(-1)}` as const;
          return !known.has(key) || visible.has(key);
        });
        for (const e of g.entries) if (e.named && !visible.has(`item:${e.named.id.split(':').at(-1)}`)) delete e.named;
      }
    }
    r.anchors = r.anchors.filter(id => !hidden.has(id));
    return r;
  });
  const lookup = new Map<Key, Entry>(records.map(r => [r.key, r]));
  const cards = records.map(({ kind, id, key, title, share, summary, state }) => ({ kind, id, key, title, share, summary, state }));
  const search: SearchDocument[] = [];
  for (const r of records) {
    if (['veil', '404', 'search'].includes(r.kind)) continue;
    const text = r.blocks.flatMap(b => 'text' in b ? [b.text] : b.type === 'list' ? b.items : b.type === 'table' ? b.rows.flat() : []).join(' ');
    search.push({ key: r.key, title: r.title, text: text || r.summary });
    if (r.kind === 'settings' || r.kind === 'command') {
      for (const e of r.detail.entries) search.push({ key: r.key, title: e.key, fragment: e.id, text: e.text });
    }
    if (r.kind === 'boss' || r.kind === 'tier' || r.kind === 'follower') {
      for (const a of r.detail.attacks) search.push({ key: r.key, title: a.name, fragment: a.id, text: a.text });
    }
  }
  const select = <T>(map: Record<string, T>) => Object.fromEntries(Object.entries(map).filter(([key]) => visible.has(key as Key)));
  return freeze<Projection>({
    minecraft: snapshot.minecraft, release: snapshot.release, repository: snapshot.repository,
    saved: snapshot.saved, date: snapshot.date, records, issues, cards, level, search,
    clips: snapshot.clips.filter(c => clips.has(c.id)), themes: select(snapshot.themes), media: select(snapshot.media),
    get: <K extends Kind>(key: Key<K>) => lookup.get(key) as Entry<K> | undefined,
    all: <K extends Kind>(kind: K) => records.filter(r => r.kind === kind) as Entry<K>[],
  });
}
