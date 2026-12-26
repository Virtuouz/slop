// The pages about named armor sets: how they look in each rarity, their bonuses and the linings.

import { readShell } from './armor.mjs';
import { words } from './facts.mjs';
import { blocks, escape } from './html.mjs';
import { fill, number } from './texts.mjs';

const COLORS = { bone_set: '#4d3a2c', rift_set: '#2b2350' };
const HOME = 'gear/sets/';

/** What the text file has to tell about. */
export const setTexts = ({ shells, linings }) => new Map([
  ...shells.flatMap(s => [[s.id, `the set ${s.name}`], ...(s.two_pieces ? [[`${s.id}_two`, `two pieces of ${s.name}`]] : []), ...(s.four_pieces ? [[`${s.id}_four`, `four pieces of ${s.name}`]] : [])]),
  ...linings.map(l => [l.id, `the lining ${l.name}`]),
]);

/**
 * @param t the texts of `gear/sets.md`
 * @param rarities those of armor, from plain to grand
 */
export function setPages({ facts, problems, link, page, found, list, headLine, ability, filmed, creature, picture, viewer }, t, rarities) {
  const { shells, linings, assets } = facts.armor;
  const say = (id, values) => {
    const s = t.sections.get(id);
    return s ? fill(s.text, name => values[name], `${t.file}, "${id}"`, problems, true) : '';
  };
  const bonusName = b => facts.lang[`bonus.slop_armor.${b.type.replace(/^.*:/, '')}`] || words(b.type);
  const made = shells.map(s => {
    const address = s.id.replaceAll('_', '-'), to = `${HOME}${address}/`, text = say(s.id, s), color = COLORS[s.id] || '#33333c';
    const steps = rarities.map(r => creature(`armor-${address}-${r.id}`, null, readShell(assets, s.look, r.form), `${s.name}, ${r.name}`, () => ({ scale: 1 })));
    const bonus = (id, pieces, b) => {
      if (!b) return '';
      const about = say(id, b);
      found(`${bonusName(b)}, ${s.name}`, `${to}#${id}`, 'Set bonus', about);
      return ability({ id, name: bonusName(b), text: about, chips: [['Needs', `${pieces} pieces`]], clip: [`armor/${id}`] });
    };
    const bonuses = bonus(`${s.id}_two`, 2, s.two_pieces) + bonus(`${s.id}_four`, 4, s.four_pieces);
    page({
      to, title: s.name, about: text, color, image: steps.at(-1).picture, state: t.head.state,
      body: `${viewer(s.name, 'Pick a rarity under “Model”.', [...steps].reverse())}
<nav class="tiers" aria-label="${escape(s.name)} by rarity">${steps.map((c, i) => `<span>${picture(c)}${escape(rarities[i].name)}</span>`).join('')}</nav>
<div class="plain">${headLine(t.head.state, `<a href="${link(HOME)}">${escape(t.head.title)}</a>`)}${blocks(text, link)}${list([['Weight', words(s.weight)], ['Repaired with', words(s.repair.item || s.repair.tag)]])}</div>
<section class="part"><h2>Wearing it together</h2>${bonuses}</section>`,
    });
    return { image: steps.at(-1).picture, html: `<section class="family" id="${s.id}" style="--c:${color}"><h2><a href="${link(to)}">${escape(s.name)}</a></h2>${blocks(text, link)}<div class="steps">${steps.map((c, i) => `<a href="${link(to)}">${picture(c, ` style="width:${70 + i * 7}%"`)}<b>${escape(rarities[i].name)}</b></a>`).join('')}</div></section>` };
  });
  const sewn = linings.map(l => {
    const text = say(l.id, l);
    found(l.name, `${HOME}#${l.id}`, 'Lining', text);
    return `<article class="entry" id="${l.id}"><h3>${escape(l.name)}</h3><p class="soft">${number(l.cost)} ${escape(words(l.material.item || l.material.tag))}</p>${blocks(text, link)}${filmed(`armor/${l.id}`, l.name)}</article>`;
  });
  page({
    to: HOME, title: t.head.title, about: t.intro, state: t.head.state, image: made[0]?.image,
    body: `<div class="plain"><h1>${escape(t.head.title)}</h1>${headLine(t.head.state, `<a href="${link('gear/')}">Gear</a>`)}${blocks(fill(t.intro, () => undefined, t.file, problems), link)}</div>${made.map(m => m.html).join('')}
<section class="part" id="linings"><h2>Linings</h2><p>A lining fits any of these pieces and costs what is written under its name. The same one on a second piece adds half as much, on a third a quarter.</p><div class="entries">${sewn.join('')}</div></section>`,
  });
}
