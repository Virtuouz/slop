// Draws the wiki's diagrams as SVG. They are 400 wide, so that their writing is large enough on a
// phone, and take their colors from the page's styles, which know light and dark.
import { escape } from './html.mjs';

const W = 400;
const round = n => +n.toFixed(1);
const svg = (height, says, inside, width = W) => `<svg viewBox="0 0 ${round(width)} ${round(height)}" role="img" aria-label="${escape(says)}">${inside}</svg>`;
const text = (x, y, words, kind = '') => `<text x="${round(x)}" y="${round(y)}"${kind ? ` class="${kind}"` : ''}>${escape(words)}</text>`;
const rect = (x, y, w, h, kind, more = '') => `<rect x="${round(x)}" y="${round(y)}" width="${round(w)}" height="${round(h)}" class="${kind}"${more}/>`;
const line = (points, kind) => `<path d="M${points.map(p => p.map(round).join(' ')).join('L')}" class="${kind}"/>`;

/** Lines of at most so many letters. */
function lines(words, most) {
  const out = [''];
  for (const w of words.split(' ')) {
    if (out.at(-1) && `${out.at(-1)} ${w}`.length > most) out.push(w);
    else out[out.length - 1] = `${out.at(-1)} ${w}`.trim();
  }
  return out;
}

/** An arrow that ends at the second point. */
function arrow([x1, y1], [x2, y2], kind = 'way') {
  const a = Math.atan2(y2 - y1, x2 - x1), at = (turn, far) => [x2 - Math.cos(a + turn) * far, y2 - Math.sin(a + turn) * far];
  return line([[x1, y1], at(0, 7)], kind) + `<path d="M${[[x2, y2], at(0.45, 11), at(-0.45, 11)].map(p => p.map(round).join(' ')).join('L')}Z" class="tip"/>`;
}

/** A box with a bold name and a few words. */
function box(x, y, w, name, words = '', kind = 'box') {
  const rows = words ? lines(words, Math.floor((w - 20) / 7.8)) : [];
  const on = kind === 'strong' ? ' on' : '';
  const height = 34 + rows.length * 19 + (rows.length ? 2 : 0);
  return { height, html: rect(x, y, w, height, kind, ' rx="4"') + text(x + 11, y + 22, name, `name${on}`) + rows.map((r, i) => text(x + 11, y + 42 + i * 19, r, on.trim())).join('') };
}

/** Boxes one below the other. A step that is a list stands side by side. */
export function flow(says, steps) {
  let y = 2, inside = '';
  steps.forEach((step, i) => {
    const row = Array.isArray(step[0]) ? step : [step], gap = 10, w = (W - 4 - gap * (row.length - 1)) / row.length;
    const boxes = row.map(([name, words, kind], n) => box(2 + n * (w + gap), y, w, name, words, kind));
    const height = Math.max(...boxes.map(b => b.height));
    if (i) row.forEach((_, n) => { const x = 2 + n * (w + gap) + w / 2; inside += arrow([x, y - 24], [x, y - 2]); });
    inside += boxes.map(b => b.html).join('');
    y += height + 26;
  });
  return svg(y - 24, says, inside);
}

/** A roll, from the settings: how long nothing hits, how long it takes, and when the next may start. */
export function roll(c) {
  const end = c.roll_seconds + c.roll_rest_seconds, x = s => 10 + (s / end) * 380;
  const part = (from, to, y, kind, words) => rect(x(from), y, x(to) - x(from), 30, kind) + text(x(from) + 8, y + 20, words, kind === 'strong' ? 'on' : '');
  const marks = [...new Set([0, c.roll_protection_seconds, c.roll_seconds, end])].map((s, i, all) => line([[x(s), 12], [x(s), 122]], 'thin') + `<text x="${round(x(s))}" y="142" text-anchor="${i === 0 ? 'start' : i === all.length - 1 ? 'end' : 'middle'}">${s} s</text>`);
  return svg(150, `A roll takes ${c.roll_seconds} seconds. Nothing hits you in the first ${c.roll_protection_seconds}. The next can start after ${round(end)}.`,
    marks.join('') + part(0, c.roll_protection_seconds, 14, 'strong', 'Nothing hits you') + part(0, c.roll_seconds, 50, 'box', 'You roll') + part(c.roll_seconds, end, 86, 'faint', 'No new roll yet'));
}

/** What a full bar of stamina pays for. */
export function stamina(c) {
  const x = n => (n / c.stamina_max) * 396;
  const costs = [['Heavy attack', c.heavy_cost], ['Roll', c.roll_cost], ['Block, at least', c.block.cost_base], ['Block, at most', c.block.cost_max]];
  return svg(40 + 52 * costs.length, `Of ${c.stamina_max} stamina, ${costs.map(([n, k]) => `${n.toLowerCase()} costs ${k}`).join(', ')}.`,
    text(2, 16, `All you have: ${c.stamina_max}`, 'name') + rect(2, 24, 396, 14, 'strong')
    + costs.map(([name, cost], i) => text(2, 68 + i * 52, `${name}: ${cost}`) + rect(2, 76 + i * 52, 396, 14, 'faint') + rect(2, 76 + i * 52, x(cost), 14, 'strong')).join(''));
}

/** A slice of a circle, upward from its point. */
function slice(cx, cy, r, angle, kind) {
  if (angle >= 360) return `<circle cx="${round(cx)}" cy="${round(cy)}" r="${round(r)}" class="${kind}"/>`;
  const a = (angle * Math.PI) / 360, at = s => `${round(cx + Math.sin(s * a) * r)} ${round(cy - Math.cos(a) * r)}`;
  return `<path d="M${round(cx)} ${round(cy)}L${at(-1)}A${round(r)} ${round(r)} 0 ${angle > 180 ? 1 : 0} 1 ${at(1)}Z" class="${kind}"/>`;
}
const player = (x, y) => `<circle cx="${round(x)}" cy="${round(y)}" r="5" class="you"/>`;

/** From how far around a block works. */
export function block(weapon, shield) {
  const one = (cx, angle, name) => slice(cx, 118, 88, angle, 'strong') + player(cx, 118) + `<text x="${cx}" y="146" text-anchor="middle" class="name">${name}</text><text x="${cx}" y="166" text-anchor="middle">${angle}° in front</text>`;
  return svg(174, `Seen from above: a weapon blocks ${weapon} degrees in front, a shield ${shield}.`, one(100, weapon, 'Weapon') + one(300, shield, 'Shield'));
}

/** The attacks of each kind of weapon, seen from above, from their movesets. */
export function swings(movesets) {
  const all = movesets.flatMap(m => [...m.light, ...(m.heavy ? [m.heavy] : [])]).map(a => a.shape);
  const most = Math.max(...movesets.map(m => m.light.length)) + 1, wide = W / most;
  const half = ({ type, reach, angle, width, radius }) => (type === 'arc' ? reach * (angle >= 180 ? 1 : Math.sin((angle * Math.PI) / 360)) : type === 'line' ? width / 2 : radius);
  const unit = Math.min(21, (wide / 2 - 2) / Math.max(...all.map(half)));
  const up = Math.max(...all.map(s => s.reach || s.length || s.radius + (s.offset || 0))) * unit + 4, high = up + 34;
  const says = movesets.map(m => `${m.name}: ${m.light.length} light attacks${m.heavy ? ' and a heavy one' : ''}`).join('. ');
  const one = (attack, x, y, name, kind) => {
    const { type, reach, angle, length, width, radius, offset = 0 } = attack.shape, cx = x + wide / 2, cy = y + up;
    const shape = type === 'arc' ? slice(cx, cy, reach * unit, angle, kind)
      : type === 'line' ? rect(cx - (width * unit) / 2, cy - length * unit, width * unit, length * unit, kind)
        : slice(cx, cy - offset * unit, radius * unit, 360, kind);
    return shape + player(cx, cy) + `<text x="${round(cx)}" y="${round(cy + 22)}" text-anchor="middle">${name}</text>`;
  };
  return svg(movesets.length * (high + 26), `Seen from above. ${says}.`, movesets.map((m, r) => {
    const y = r * (high + 26) + 22;
    return text(2, y - 5, m.name, 'name') + m.light.map((a, i) => one(a, i * wide, y, `Light ${i + 1}`, 'box')).join('') + (m.heavy ? one(m.heavy, (most - 1) * wide, y, 'Heavy', 'strong') : '');
  }).join(''));
}

/** How many of each fill a boss's bar. */
export function stagger(size, ways) {
  return svg(ways.length * 54, `What fills a stagger bar of ${size}: ${ways.map(([n, p]) => `${Math.ceil(size / p)} times ${n}`).join(', ')}.`, ways.map(([name, points], i) => {
    const y = i * 54, count = Math.ceil(size / points);
    let bars = '';
    for (let k = 0; k < count; k++) bars += rect(2 + ((k * points) / size) * 396, y + 24, (Math.min(points, size - k * points) / size) * 396 - 2, 16, 'strong');
    return text(2, y + 16, `${name}: ${count} of them`) + bars;
  }).join(''));
}

/** A job's three steps beside the server's ticks. */
export function jobs() {
  const tick = (i, kind = 'faint', name = '') => rect(2 + i * 80, 30, 74, 34, kind) + (name ? text(12 + i * 80, 52, name, 'on') : '');
  return svg(214, 'The server copies what is needed in one tick, another thread calculates while the ticks go on, and the server applies the result in a later tick.',
    text(2, 18, 'The server, tick by tick', 'name') + tick(0, 'strong', 'Copy') + [1, 2, 3].map(i => tick(i)).join('') + tick(4, 'strong', 'Apply')
    + arrow([39, 68], [80, 120]) + rect(42, 122, 316, 40, 'box', ' rx="4"') + text(54, 147, 'Calculate, away from the world') + arrow([320, 120], [360, 68])
    + text(42, 186, 'A thread of the core', 'name') + text(42, 206, 'The game goes on meanwhile.'));
}

/** What the core can draw. */
export function shapes() {
  const dot = (x, y, r = 4) => `<circle cx="${round(x)}" cy="${round(y)}" r="${r}" class="dot"/>`;
  const cells = [
    ['Dot', [[66, 50]]], ['Fling', []], ['Cloud', [[40, 40], [60, 26], [84, 34], [96, 54], [70, 48], [50, 62], [80, 70]]],
    ['Line', [0, 1, 2, 3, 4, 5].map(i => [22 + i * 18, 70 - i * 8])], ['Arc', Array.from({ length: 16 }, (_, i) => [66 + Math.cos((i / 16) * 2 * Math.PI) * 34, 50 + Math.sin((i / 16) * 2 * Math.PI) * 34])],
  ];
  return svg(236, 'The shapes: one dot, a dot that is flung, a cloud, a line of dots, and an arc or ring of dots.', cells.map(([name, dots], i) => {
    const x = (i % 3) * 134, y = Math.floor(i / 3) * 118;
    const inside = name === 'Fling' ? dot(30, 70) + arrow([40, 62], [96, 24]) : dots.map(d => dot(...d)).join('');
    return `<g transform="translate(${x} ${y})">${rect(2, 2, 128, 90, 'faint', ' rx="4"')}${inside}<text x="66" y="110" text-anchor="middle" class="name">${name}</text></g>`;
  }).join(''));
}

/** A scene's steps on their timeline, from its file. */
export function scene(steps, words) {
  const rows = steps.map(s => [s.at, lines(words(s), 42)]), high = rows.map(([, l]) => 12 + l.length * 19);
  let y = 4;
  const inside = rows.map(([at, l], i) => {
    const here = y;
    y += high[i];
    return `<circle cx="66" cy="${here + 10}" r="6" class="dot"/><text x="50" y="${here + 15}" text-anchor="end" class="name">${at} s</text>${l.map((w, k) => text(84, here + 15 + k * 19, w)).join('')}`;
  }).join('');
  return svg(y, `The steps of the scene in order: ${steps.map(s => `${words(s)} at ${s.at} seconds`).join('; ')}.`, line([[66, 14], [66, y - high.at(-1) + 10]], 'way') + inside);
}

/** Pairs of numbers, such as before and after. */
export function bars(unit, names, rows) {
  const most = Math.max(...rows.flatMap(r => r.values)), x = n => (n / most) * 270;
  const high = r => 24 + r.values.length * 26;
  let y = 0;
  const inside = rows.map(r => {
    const top = y;
    y += high(r) + 8;
    return text(2, top + 16, r.name, 'name') + r.values.map((v, i) => rect(2, top + 24 + i * 26, Math.max(x(v), 2), 20, i || r.values.length === 1 ? 'strong' : 'box') + text(8 + x(v), top + 39 + i * 26, `${v} ${unit}${r.values.length > 1 ? ` ${names[i]}` : ''}`)).join('');
  }).join('');
  return svg(y, rows.map(r => `${r.name}: ${r.values.map((v, i) => `${v} ${unit}${r.values.length > 1 ? ` ${names[i]}` : ''}`).join(', ')}`).join('. '), inside);
}

/** The core and the mods around it. */
export function family(inCore, alone) {
  const row = (list, y, kind) => list.map((name, i) => { const w = (W - 4 - 8 * 2) / 3; return rect(2 + (i % 3) * (w + 8), y + Math.floor(i / 3) * 44, w, 36, kind, ' rx="4"') + `<text x="${round(2 + (i % 3) * (w + 8) + w / 2)}" y="${y + Math.floor(i / 3) * 44 + 23}" text-anchor="middle">${escape(name)}</text>`; }).join('');
  const down = Math.ceil(inCore.length / 3) * 44;
  return svg(down + 156, `${inCore.join(', ')} are built on Slop Core. ${alone.join(' and ')} stand alone.`,
    row(inCore, 2, 'box') + arrow([200, down + 22], [200, down]) + rect(2, down + 24, 396, 38, 'strong', ' rx="4"') + `<text x="200" y="${down + 48}" text-anchor="middle" class="on name">Slop Core</text>`
    + text(2, down + 94, 'Also without the core:', 'name') + row(alone, down + 104, 'faint'));
}

// Generated places

const ZONES = { entrance: 'the entrance', public: 'where everybody goes', private: 'where few go', core: 'the innermost part' };
const inside = (y, [, y0, , , h]) => y >= y0 && y < y0 + h;

/** One storey seen from above, all storeys at the same scale. */
export function floorPlan(place, floor) {
  const rooms = place.rooms.filter(r => r.floor === floor), y = rooms[0].box[1], U = 10;
  const volumes = place.volumes.filter(v => inside(y, v.box)).map(v => v.box);
  const doors = place.doors.filter(d => d.box[1] === y), passages = doors.flatMap(d => d.passage).map(p => p.box);
  const wall = ([x, h, z, w, t, l]) => [x - 1, h, z - 1, w + 2, t, l + 2];
  const solid = [...volumes, ...[...rooms.map(r => r.box), ...passages.filter(p => p[1] === y)].map(wall)];
  const x0 = Math.min(...solid.map(b => b[0])), z0 = Math.min(...solid.map(b => b[2]));
  const wide = Math.max(...solid.map(b => b[0] + b[3])) - x0, long = Math.max(...solid.map(b => b[2] + b[5])) - z0;
  const put = ([x, , z, w, , l], kind) => rect((x - x0) * U, (z - z0) * U, w * U, l * U, kind);
  const flights = place.stairs.filter(s => y >= s.box[1] && y < s.box[1] + s.box[4] - 1);
  const hatch = ([x, , z, w, , l]) => { const along = w >= l; return Array.from({ length: (along ? w : l) - 1 }, (_, i) => (along ? line([[(x - x0 + i + 1) * U, (z - z0) * U], [(x - x0 + i + 1) * U, (z - z0 + l) * U]], 'step') : line([[(x - x0) * U, (z - z0 + i + 1) * U], [(x - x0 + w) * U, (z - z0 + i + 1) * U]], 'step'))).join(''); };
  const name = floor === 0 ? 'Ground floor' : floor > 0 ? `Floor ${floor}` : `Cellar ${-floor}`;
  // A number stands in the largest part of a room that has no stairs in it.
  const label = r => {
    const [x, , z, w, , l] = r.box, taken = flights.map(s => s.box);
    let best = [x + w / 2, z + l / 2], far = -1;
    for (let i = 0; i <= w - 2; i++) for (let k = 0; k <= l - 2; k++) {
      const cx = x + i + 1, cz = z + k + 1;
      if (taken.some(b => cx > b[0] - 1 && cx < b[0] + b[3] + 1 && cz > b[2] - 1 && cz < b[2] + b[5] + 1)) continue;
      const score = Math.min(i, w - 2 - i) + Math.min(k, l - 2 - k);
      if (score > far) { far = score; best = [cx, cz]; }
    }
    return `<text x="${round((best[0] - x0) * U)}" y="${round((best[1] - z0) * U + 5)}" text-anchor="middle" class="num">${r.spot + 1}</text>`;
  };
  const says = `${name}, seen from above: ${rooms.map(r => `${r.spot + 1} ${r.room.replaceAll('_', ' ')}`).join(', ')}`;
  return `<figure class="floor" style="--w:${wide}"><svg viewBox="0 0 ${wide * U} ${long * U}" role="img" aria-label="${escape(says)}">${solid.map(b => put(b, 'wall')).join('')}${rooms.map(r => put(r.box, `z-${r.zone}`)).join('')}${passages.filter(p => p[1] === y).map(p => put(p, 'hall')).join('')}${flights.map(s => put(s.box, 'stairs') + hatch(s.box)).join('')}${doors.map(d => put(d.box, `door ${d.mark}`)).join('')}${place.openings.filter(o => o.box[1] === y).map(o => put(o.box, 'in')).join('')}${rooms.map(label).join('')}</svg><figcaption>${name}</figcaption></figure>`;
}

/** Which rooms are connected, one row for each step from the entrance. */
export function roomMap(place) {
  const rows = [];
  for (const r of [...place.rooms].sort((a, b) => place.route.includes(b.spot) - place.route.includes(a.spot) || a.spot - b.spot)) (rows[r.steps] ||= []).push(r);
  const at = new Map(), GAP = 74;
  // The main route stays in the middle, the others go left and right of it by turns.
  rows.forEach((row, y) => row.forEach((r, i) => at.set(r.spot, [200 + (i % 2 ? 1 : -1) * Math.ceil(i / 2) * Math.min(78, 170 / Math.ceil((row.length - 1) / 2 || 1)), 24 + y * GAP])));
  const main = (a, b) => Math.abs(place.route.indexOf(a) - place.route.indexOf(b)) === 1 && place.route.includes(a) && place.route.includes(b);
  const ways = place.ways.map(w => {
    const [a, b] = [at.get(w.from), at.get(w.to)], kind = `way ${w.mark}${main(w.from, w.to) ? ' main' : ''}`;
    // A connection within a row, or past a row, goes round what is in between.
    const past = Math.abs(a[1] - b[1]) > GAP || (a[1] === b[1] && Math.abs(a[0] - b[0]) > 90);
    if (!past) return line([a, b], kind);
    const mid = [(a[0] + b[0]) / 2 + (a[1] === b[1] ? 0 : 60 * (a[0] + b[0] < 400 ? -1 : 1)), (a[1] + b[1]) / 2 + (a[1] === b[1] ? 40 : 0)];
    return `<path d="M${a.map(round).join(' ')}Q${mid.map(round).join(' ')} ${b.map(round).join(' ')}" class="${kind}"/>`;
  });
  return svg(rows.length * GAP - 26, `Which rooms are connected: ${place.ways.map(w => `${w.from + 1} and ${w.to + 1}${w.mark === 'open' ? '' : ` (${w.mark})`}`).join(', ')}.`,
    ways.join('') + place.rooms.map(r => { const [x, y] = at.get(r.spot); return `<circle cx="${round(x)}" cy="${y}" r="19" class="z-${r.zone}"/><text x="${round(x)}" y="${y + 5}" text-anchor="middle" class="num">${r.spot + 1}</text>`; }).join(''));
}
export { ZONES };
