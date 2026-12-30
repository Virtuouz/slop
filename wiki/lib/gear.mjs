// The pages about weapons, gems and armor, and where to find them. What there is comes from
// gearfacts.mjs, so a new part, gem or effect shows up by itself and asks for its text.
import { readShell } from './armor.mjs';
import fs from 'node:fs';
import { setPages, setTexts } from './sets.mjs';
import { Creature } from '../site/model.js';
import { forge } from '../site/weapon.js';
import { draw } from './draw.mjs';
import { TIERS, bossWeapon, isBoss, words } from './facts.mjs';
import { readGear } from './gearfacts.mjs';
import { blocks, escape, plain, table } from './html.mjs';
import { stateOf } from './issues.mjs';
import { writePng } from './png.mjs';
import { checkFields, checkSections, fill, number, readFolder } from './texts.mjs';

const bare = id => id.replace(/^#?.*:/, '');
const percent = share => `${number(share * 100)}%`;
/** Which form is shown before anyone chooses. */
const FIRST_FORM = 3;
const PAGES = { gear: 'gear/', weapons: 'gear/weapons/', gems: 'gear/gems/', armor: 'gear/armor/', sets: 'gear/sets/', finding: 'gear/finding/' };
const SOURCES = { chest: 'Chests, vaults, archaeology', fishing: 'Fishing', trade: 'Trading', crafted: 'Crafting', mob: 'A mob that came with it', boss: 'A boss' };

export function prepareGear(site) {
  const { facts, problems, warnings, use } = site;
  const gear = readGear(site.root, problems);
  const { settings } = gear;
  const say = (text, where, ...lookups) => fill(text, name => [...lookups, ofSettings].map(l => l(name)).find(v => typeof v === 'number'), where, problems, true);
  const ofSettings = name => walk(settings, name);
  /** `{bone.armor}` is what bone gives, `{bone.damage_loss%}` the part of the damage it takes. */
  const ofMaterials = name => {
    const [id, ...rest] = name.split('.'), trade = gear.materials.get(id)?.trade || {};
    return rest[0] === 'damage_loss' ? 1 - (trade.damage ?? 1) : walk(trade, rest.join('.'));
  };

  // Texts

  const files = readFolder(site.texts, 'gear', problems), perType = readFolder(site.texts, 'weapons', problems);
  const NONE = { file: '', head: {}, intro: '', sections: new Map() };
  const known = ['parts', 'spells', 'weapon_effects', 'armor_effects', 'trims', 'trim_materials', 'planned', ...Object.keys(PAGES)];
  for (const id of files.keys()) if (!known.includes(id)) problems.add(`wiki/texts/gear/${id}.md`, `no page reads this file. Known: ${known.join(', ')}`);
  function text(id, wanted, { from = files, folder = 'gear', fields = [], titled = id in PAGES } = {}) {
    const t = from.get(id), file = `wiki/texts/${folder}/${id}.md`;
    if (!t) { problems.add(file, 'the file is missing'); return { ...NONE, file }; }
    checkFields(t.head, titled ? ['title', 'state', 'color', ...fields] : fields, file, problems);
    if (titled && !['done', 'work', 'planned'].includes(t.head.state)) problems.add(file, 'needs "state: done", "state: work" or "state: planned"');
    if (titled && !(t.head.title && t.intro)) problems.add(file, 'needs a line "title: …" at the top and a text');
    if (wanted) {
      checkSections(t, wanted, problems);
      for (const s of t.sections.values()) checkFields(s.fields, ['trims', 'gems', 'weapon_effects'].includes(id) ? ['spoiler'] : [], `${file}, "${s.id}"`, problems);
    }
    return t;
  }
  const names = (map, what) => new Map([...map.values()].map(x => [x.id, `the ${what} ${x.name}`]));
  const partTexts = text('parts', names(gear.parts, 'part'));
  const spellTexts = text('spells', names(gear.spells, 'lesser spell'));
  const effectTexts = text('weapon_effects', names(gear.effects, 'effect')), armorTexts = text('armor_effects', names(gear.armorEffects, 'armor effect'));
  const listed = (map, what) => new Map([...map.values()].map(x => [x.id, `the ${what} ${words(x.id)}`]));
  const trimTexts = text('trims', listed(gear.trims, 'trim pattern')), trimMaterialTexts = text('trim_materials', listed(gear.trimMaterials, 'trim material'));
  const gemTexts = text('gems', names(gear.gems, 'gem'));
  const weaponPage = text('weapons', new Map([['strength', 'how strong weapons are'], ['rarity', 'the rarities'], ['effects', 'the effects'], ['spells', 'the lesser spells'], ['materials', 'the materials'], ['found', 'what found weapons roll'], ['others', 'the weapons of the game and of other mods'], ['named', 'the named weapons']]), { fields: ['material'] });
  const armorPage = text('armor', new Map([['found', 'how found armor varies'], ['rarity', 'the rarities'], ['effects', 'the effects'], ['trims', 'the trims'], ['trim_materials', 'the materials of trims'], ['weight', 'the weight']]));
  const findPage = text('finding', new Map([['rolls', 'what rolls by chance'], ['weapons', 'our own weapons'], ['strongest_armor', 'extra armor'], ['gems', 'the gems'], ['anvil', 'the anvil']]));
  const setsPage = text('sets', setTexts(facts.armor));
  const hub = text('gear', new Map());
  // What is planned. Once its issue is done it is left out here, as the data then shows it.

  const plans = [...text('planned').sections.values()].map(s => {
    const where = `wiki/texts/gear/planned.md, "${s.id}"`, issue = site.byNumber.get(+s.fields.issues);
    checkFields(s.fields, ['issues', 'page'], where, problems);
    if (!PAGES[s.fields.page]) problems.add(where, `needs "page:" with one of ${Object.keys(PAGES).join(', ')}`);
    if (!/^\d+$/.test(s.fields.issues || '')) problems.add(where, 'needs "issues:" with the number of its issue');
    else if (!issue) warnings.push(`${where}: issue #${s.fields.issues} isn't among the issues, so it is shown without its state`);
    if (issue && issue.state !== 'open') { warnings.push(`${where}: issue #${issue.number} is closed. Remove this text, and write about what there is now`); return null; }
    return { ...s, issue, name: s.name || words(s.id) };
  }).filter(Boolean);
  const secret = id => site.itemTexts?.sections.get(id)?.fields.spoiler != null;
  /** `{low}` and `{high}` are the weakest and strongest on crafted netherite, over all weapons that roll it; `{sword.low}` is for swords. */
  const strength = e => name => {
    const [, only, end] = /^(?:([a-z0-9_]+)\.)?(low|high)$/.exec(name) || [];
    if (!end) return undefined;
    const all = [...gear.types.values()].filter(t => (only ? t.id === only : fits(e, t))).map(t => gear.strengths[e.id]?.[t.id]).filter(Boolean);
    if (!all.length) return undefined;
    const value = end === 'low' ? Math.min(...all.map(r => r[0])) : Math.max(...all.map(r => r[1]));
    return +value.toFixed(value < 1 ? 2 : 1);
  };
  const fits = (e, t) => (!e.data.one_handed || (t.data.two_handed && t.ns !== 'slop_magic')) && (!e.data.types || gear.tag('slop_weapons/weapon_type', e.data.types).some(id => bare(id) === t.id));

  // What the pictures are made of. With many looks, the text says which stands for all.
  const firstMaterial = weaponPage.head.material;
  if (weaponPage.file && !gear.materials.has(firstMaterial)) problems.add(weaponPage.file, `needs "material:" with the one that the pictures show. Known: ${[...gear.materials.keys()].join(', ')}`);
  const types = [...gear.types.values()].map(type => ({ ...type, to: `gear/weapons/${type.id}/`, first: { blade: type.blades[0], handle: type.handles[0], material: firstMaterial, form: FIRST_FORM } }));
  for (const id of perType.keys()) if (!gear.types.has(id)) problems.add(`wiki/texts/weapons/${id}.md`, `there is no weapon type "${id}". Known: ${[...gear.types.keys()].join(', ')}`);
  /** How a named weapon is put together. */
  const recipe = n => ({ blade: bare(n.data.blade), handle: bare(n.data.handle), material: bare(n.data.material), handleMaterial: n.data.handle_material ? bare(n.data.handle_material) : '', form: gear.rarities.get(bare(n.data.rarity))?.form ?? 1 });
  for (const type of types) {
    const t = text(type.id, new Map([['combo', 'its light attacks'], ['heavy', 'its heavy attack']].filter(([id]) => type.moves && (id !== 'heavy' || type.moves.heavy))), { from: perType, folder: 'weapons', fields: ['color'] });
    type.text = t;
    if (!t.head.color || !t.intro) { problems.add(t.file, 'needs a line "color: …" at the top and a text about the weapon'); continue; }

    t.intro = say(t.intro, t.file, inside(type.data));
    for (const s of t.sections.values()) {
      s.text = say(s.text, t.file, inside(type.moves || {}));
      use([`${type.id}/${s.id}`]);
    }
  }
  const resolve = (t, lookup) => {
    t.intro = say(t.intro, t.file);
    for (const s of t.sections.values()) {
      const get = lookup(s.id);
      if (get) s.text = say(s.text, `${t.file}, "${s.id}"`, ...get);
    }
  };
  // With spells disabled the arcane family has no trades to substitute.
  if (!gear.hasSpells) weaponPage.sections.delete('spells');
  for (const page of [hub, weaponPage, armorPage, findPage]) resolve(page, () => [ofMaterials]);
  resolve(partTexts, id => [inside(gear.parts.get(id)?.data)]);
  resolve(spellTexts, id => [inside(gear.spells.get(id)?.data)]);
  resolve(effectTexts, id => {
    const e = gear.effects.get(id);
    return e && [strength(e), inside(e.data), inside(gear.named.get(id)?.data)];
  });
  resolve(armorTexts, id => {
    const [low, high] = gear.armorStrengths[id] || [];
    if (low == null && gear.armorEffects.get(id)?.data.weight !== 0) problems.add('wiki/facts/armor.json', `says nothing about the effect "${id}". Run ./gradlew :mods:armor:test, which writes it anew`);
    return [name => ({ low: +(+low).toFixed(2), high: +(+high).toFixed(2) })[name], inside(gear.armorEffects.get(id)?.data)];
  });
  resolve(gemTexts, id => {
    use([`gem/${id}`]);
    return [inside(gear.gems.get(id)?.data.behavior)];
  });
  resolve(trimTexts, id => {
    const d = gear.trims.get(id)?.data;
    use([`armor/${id}`]);
    return [inside(d?.rule || d)];
  });
  resolve(trimMaterialTexts, id => [inside(gear.trimMaterials.get(id)?.data)]);
  const { shells, linings, assets } = facts.armor;
  for (const shell of shells) {
    shell.models = [...gear.armorRarities.values()].map(r => site.creature(`armor-${shell.id.replaceAll('_', '-')}-${r.id}`, null,
      readShell(assets, shell.look, r.form), `${shell.name}, ${r.name}`, () => ({ scale: 1 })));
  }
  // sets.mjs still formats its own substitutions for the original writer.
  const originalSets = structuredClone(setsPage);
  resolve(setsPage, id => {
    const shell = shells.find(s => s.id === id || id === s.id + '_two' || id === s.id + '_four');
    if (shell?.id !== id) use([`armor/${id}`]);
    const values = shell?.id === id ? shell : shell ? shell[id.endsWith('_two') ? 'two_pieces' : 'four_pieces'] : linings.find(l => l.id === id);
    return [name => values?.[name]];
  });
  return { originalSets, gear, types, files, plans, partTexts, spellTexts, effectTexts, armorTexts, trimTexts, trimMaterialTexts, gemTexts, weaponPage, armorPage, findPage, setsPage, hub, firstMaterial, fits, recipe, secret };
}

/**
 * Writes the pages.
 * @param site what site.mjs lends: the facts, the parts pages are made of, and `page` and `write`
 * @returns `more`, what the page about items adds to an item of this ID
 */
export function gearPages(site) {
  const { facts, problems, warnings, link, page, found, list, headLine, badge, stage, ability, filmed, write, keep } = site;
  const before = problems.list.length, wrong = () => problems.list.length > before;
  const { originalSets, gear, types, files, plans, partTexts, spellTexts, effectTexts, armorTexts, trimTexts, trimMaterialTexts, gemTexts, weaponPage, armorPage, findPage, setsPage, hub, firstMaterial, fits, recipe, secret } = site.equipment;
  const { settings } = gear, ours = settings.weapons, others = ours.other_weapons, worn = settings.armor;
  const part = (t, id) => t.sections.get(id)?.text || '';
  const html = (t, id) => blocks(part(t, id), link);
  const planned = on => {
    const mine = plans.filter(p => !on || p.fields.page === on);
    return mine.length ? `<section class="part"><h2>Not in the game yet</h2><div class="entries">${mine.map(p => `<article class="entry"><h3>${escape(p.name)}</h3><p class="line">${badge(p.issue ? stateOf(p.issue) : 'planned')} <a href="https://github.com/${site.repository}/issues/${+p.fields.issues}">Issue #${+p.fields.issues}</a></p>${blocks(p.text, link)}</article>`).join('')}</div></section>` : '';
  };

  // Small parts

  const chipList = chips => (chips.length ? `<ul class="chips">${chips.map(([k, v]) => `<li><span>${escape(k)}</span> ${escape(v)}</li>`).join('')}</ul>` : '');
  const entry = ({ id, name, text: body, chips = [], image = '', button = '' }) => `<article class="entry"${id ? ` id="${id}"` : ''}>${image}<h3>${escape(name)}</h3>${chipList(chips)}${body}${button}</article>`;
  /** Long lists are set closer. */
  const entries = all => `<div class="entries${all.length > 6 && all[0].includes('<img') ? ' many' : ''}">${all.join('')}</div>`;
  const section = (title, body, id) => `<section class="part"${id ? ` id="${id}"` : ''}><h2>${title}</h2>${body}</section>`;
  const picture = (file, extra = '') => `<img src="${link(file)}" alt="" loading="lazy" width="260" height="260"${extra}>`;
  const show = (what, value) => `<button type="button" class="see" data-choose="${what}" data-value="${escape(value)}">Show in 3D</button>`;
  const range = ([low, high], digits = 1) => { const [a, b] = [low, high].map(n => String(+n.toFixed(digits))); return a === b ? a : `${a} to ${b}`; };
  const and = all => all.join(', ').replace(/, ([^,]*)$/, ' and $1');
  const odds = map => { const all = [...map.values()], sum = all.reduce((n, x) => n + (x.data.weight ?? 10), 0); return x => (sum ? `${+(((x.data.weight ?? 10) / sum) * 100).toFixed(1)}%` : '0%'); };

  function rarityTable(map, best) {
    const sorted = [...map.values()].sort((a, b) => b.data.weight - a.data.weight), limit = map.get(best);
    const crafted = new Map([...map].filter(([, r]) => limit && r.data.effects <= limit.data.effects && r.data.gems <= limit.data.gems));
    const all = odds(map), made = odds(crafted);
    return table(['Rarity', 'Effects', 'Gem sockets', 'How often', 'When crafted'], sorted.map(r => [`<b class="rarity" style="--r:${escape(r.data.color)}">${escape(r.name)}</b>`, r.data.effects, r.data.gems, all(r), crafted.has(r.id) ? made(r) : 'never']));
  }

  // Weapons and their pictures

  const pictures = new Map();
  function shot(name, kit, choice, { upright = false, lineup = 0 } = {}) {
    const file = `pictures/${name}.png`;
    if (pictures.has(file)) return pictures.get(file);
    const { model, look, picture: image } = forge(kit, choice, upright), c = new Creature(model, look), [lo, hi] = c.box();
    const map = { width: image.size, height: image.size, data: image.colors };
    // Beside others all are drawn at one scale, twice as fine as they are shown.
    const unit = 1 / lineup / 2, wide = hi[0] - lo[0], tall = hi[1] - lo[1];
    const view = lineup ? { yaw: 0, frame: [Math.ceil(wide / unit), Math.ceil(tall / unit), -hi[0], lo[1], unit] } : { yaw: 0.45, lift: 6.9, size: 260 };
    write(file, keep([JSON.stringify([model, look, view]), image.colors], () => writePng(draw(c, map, null, view))));
    const made = { file, wide, tall };
    pictures.set(file, made);
    return made;
  }
  const seconds = n => `${number(n)} s`;

  /** What an attack of a moveset looks like, by the same rule as the game's own poses. */
  function movement(shape, heavy) {
    if (shape.type === 'line') return 'Thrust';
    if (shape.type === 'arc') return shape.angle <= (heavy ? 100 : 60) ? 'Chop' : 'Sweep';
    return words(shape.type);
  }
  const attacks = (all, type, heavy) => `\n\n${[
    ['', 'Movement', 'Reach', 'Damage', 'Takes'],
    ...all.map((a, i) => [heavy ? 'Heavy' : `Hit ${i + 1}`, `${movement(a.shape, heavy)}${a.shape.angle ? `, ${a.shape.angle}°` : ''}`, `${number(a.shape.reach ?? a.shape.length ?? a.shape.radius ?? 0)} blocks`, percent(a.damage), seconds(a.duration / type.data.attack_speed)]),
  ].map(r => `| ${r.join(' | ')} |`).join('\n')}`;

  function partEntry(p, type, kit, slot) {
    const d = p.data, speed = (d.speed_factor ?? 1) - 1;
    const alone = shot(`weapon-${type.id}-${p.id}`, kit, { [slot]: p.id, material: firstMaterial, form: 1 });
    return entry({
      id: p.id, name: p.name, text: html(partTexts, p.id), image: picture(alone.file), button: show(slot, p.id),
      chips: [
        speed && ['Speed', `${speed > 0 ? '+' : '−'}${percent(Math.abs(speed))}`],
        d.reach && ['Reach', `+${number(d.reach)} blocks`],
        d.share && ['Costs', `${percent(d.share)} of its power`],
      ].filter(Boolean),
    });
  }

  const effectChips = e => {
    const d = e.data;
    return [d.chance != null && ['Chance', percent(d.chance)], d.cooldown && ['Cooldown', seconds(d.cooldown)]].filter(Boolean);
  };
  // One look for each family of materials, and for each form the rarities that have it.
  const looks = [...new Map([...gear.materials.values()].sort((a, b) => (a.data.weight ?? 10) - (b.data.weight ?? 10) || (b.id === firstMaterial ? -1 : 0)).map(m => [bare(m.data.family || 'metal'), m])).values()];
  const forms = [...new Set([...gear.rarities.values()].map(r => r.form))].map(form => [form, [...gear.rarities.values()].filter(r => r.form === form).map(r => r.name).join(', ')]);

  // Mistakes in the data or a missing file would only cause more messages below.
  if (wrong()) return { more: () => '' };

  const told = new Set();
  for (const type of types) {
    const t = type.text;
    const { kit, first } = type, open = type.named.filter(n => !secret(n.id));
    kit.named = Object.fromEntries(Object.entries(kit.named).filter(([id]) => open.some(n => n.id === id)));
    const file = `models/weapon-${type.id}`;
    write(`${file}.json`, JSON.stringify(kit));
    type.picture = shot(`weapon-${type.id}`, kit, first).file;
    const still = shot(`weapon-${type.id}-upright`, kit, first, { upright: true }).file;
    const intro = t.intro;
    const select = (label, name, all, chosen) => `<label>${label} <select data-choice="${name}">${all.map(([v, n]) => `<option value="${escape(v)}"${v === chosen ? ' selected' : ''}>${escape(n)}</option>`).join('')}</select></label>`;
    const of = id => [id, gear.parts.get(id).name];
    const ranged = type.data.ranged, casting = type.ns === 'slop_magic';
    const controls = [
      select(casting ? 'Ornament' : ranged ? 'Limbs' : 'Blade', 'blade', type.blades.map(of), first.blade), select(ranged ? 'Grip' : 'Handle', 'handle', type.handles.map(of), first.handle),
      select('Material', 'material', [...gear.materials.values()].map(m => [m.id, m.name]), first.material),
      ranged ? '' : select('Handle of', 'handleMaterial', [['', 'The same'], ...[...gear.materials.values()].map(m => [m.id, m.name])], ''),
      casting ? '' : select('Rarity', 'form', forms.map(([form, names]) => [form, names]), first.form),
      open.length ? select('Named', 'named', [['', 'None'], ...open.map(n => [n.id, n.name])], '') : '',
      '<label class="check"><input type="checkbox" data-set="turn"> Turn slowly</label>', '<label class="check"><input type="checkbox" data-set="person"> Player for scale</label>', '<label class="check"><input type="checkbox" data-set="night"> Night</label>',
    ].join('\n  ');
    const data = { models: [{ name: type.name, file: link(file), choice: first, named: Object.fromEntries(open.map(n => [n.id, recipe(n)])) }] };
    const draw = seconds(1 / type.data.attack_speed);
    const line = ranged ? `Two-handed, a full draw takes ${draw}` : `${type.data.two_handed ? 'Two-handed' : 'One-handed'}, ${number(type.data.attack_speed)} attacks a second`;
    const moves = type.moves;
    const lineups = casting ? [] : looks.map(m => ({
      family: words(bare(m.data.family || 'metal')),
      all: forms.map(([form, names]) => ({ names, ...shot(`weapon-${type.id}-${m.id}-form-${form}`, kit, { ...first, material: m.id, form }, { upright: true, lineup: LINEUP }) })),
    }));
    const namedOnes = type.named.map(n => {
      const s = site.itemTexts?.sections.get(n.id), made = recipe(n);
      if (!s) return '';
      const inner = `<div class="say"><h3>${escape(n.name)}</h3>${gear.lang[`named.${n.ns}.${n.id}.lore`] ? `<p class="soft"><q>${escape(gear.lang[`named.${n.ns}.${n.id}.lore`])}</q></p>` : ''}${blocks(s.text, link)}
${n.data.effects.map(e => gear.effects.get(bare(e.id))).filter(Boolean).map(e => `<p><b>${escape(e.name)}</b></p>${html(effectTexts, e.id)}`).join('')}
${list([['Rarity', escape(gear.rarities.get(bare(n.data.rarity))?.name || '')], ['Made of', escape(`${gear.parts.get(made.blade)?.name}, ${gear.parts.get(made.handle)?.name}, ${gear.materials.get(made.material)?.name}`)], ...dropsOf(n)])}
${secret(n.id) ? '' : show('named', n.id)}</div>`;
      if (secret(n.id)) return site.veil(`<article class="ability">${inner}</article>`, { teaser: s.fields.spoiler || undefined });
      return `<article class="ability" id="${n.id}">${inner}${picture(shot(`weapon-${n.id}`, kit, { ...made, named: n.id }).file, ' class="show"')}</article>`;
    }).join('');
    found(type.name, type.to, 'Weapon', intro);
    // Many kinds may share a part. The search finds it once.
    for (const id of [...type.blades, ...type.handles].filter(id => !told.has(id) && told.add(id))) found(gear.parts.get(id).name, `${type.to}#${id}`, 'Weapon part', part(partTexts, id));
    page({
      to: type.to, title: type.name, about: intro, color: t.head.color, image: type.picture, state: weaponPage.head.state,
      body: `${stage({ heading: type.name, about: escape(line), name: type.name, still, data, controls })}
<div class="plain">${headLine(weaponPage.head.state, `<a href="${link(PAGES.weapons)}">All weapons</a>`)}${blocks(intro, link)}
<h2>In numbers</h2>${list([['Hands', type.data.two_handed ? 'Both' : 'One'], ranged ? ['Full draw', draw] : ['Attack speed', `${number(type.data.attack_speed)} a second`], moves?.block && ['Blocks', `${percent(moves.block.reduction)} of a hit from the front, with Slop Combat`]])}
${table(['Made of', ranged ? 'Base arrow damage' : 'Damage per hit'], usual(type).map(([m, d]) => [escape(m.name), number(+d.toFixed(1))]))}
<p class="soft">${casting ? 'Base stats before the ornament modifies attack speed. Faster ornaments deal less damage per hit. Slower ones deal more.' : ranged ? 'A full draw with a plain arrow, before rounding. The arrow loses speed over distance.' : 'Made by hand, without effects and with parts that cost nothing. Both take a little of the damage. Found ones differ.'}</p></div>
${section(casting ? 'Ornaments' : ranged ? 'Limbs' : 'Blades and heads', entries(type.blades.map(id => partEntry(gear.parts.get(id), type, kit, 'blade'))))}
${section(ranged ? 'Grip' : 'Handles', entries(type.handles.map(id => partEntry(gear.parts.get(id), type, kit, 'handle'))))}
${moves ? section('How it fights', `<p>With <a href="${link('mods/combat/')}">Slop Combat</a>. Damage is compared with a plain hit, and the time is that of a weapon without a slower blade.</p>${[
    ability({ id: 'combo', name: 'The combo', text: part(t, 'combo') + attacks(moves.light, type, false), clip: [`${type.id}/combo`] }),
    moves.heavy ? ability({ id: 'heavy', name: 'Heavy attack', text: part(t, 'heavy') + attacks([moves.heavy], type, true), chips: moves.heavy.stagger ? [['Stagger', number(moves.heavy.stagger)]] : [], clip: [`${type.id}/heavy`] }) : '',
  ].join('')}`) : ''}
${casting ? '' : `<section class="part sizes" id="forms"><h2>As its rarity rises</h2><p>The rarer, the grander, whatever it is made of. It is only for the eye.</p>
${lineups.map(({ family, all }) => `<h3 class="group">${escape(family)}</h3><div class="scroll" tabindex="0" role="group" aria-label="The rarities compared: ${escape(family)}"><div class="lineup low"><div class="one"><svg width="${LINEUP * 0.9}" height="${LINEUP * 1.8}" viewBox="0 0 16 32" aria-hidden="true"><path fill="#f1e9e2" d="M4 0h8v8H4zM0 8h16v12h-4v12H4V20H0z"/></svg><span>Player</span></div>${all.map(l => `<div class="one"><img src="${link(l.file)}" alt="" loading="lazy" style="width:${Math.round(l.wide * LINEUP)}px;height:${Math.round(l.tall * LINEUP)}px"><span>${escape(l.names)}</span></div>`).join('')}</div></div>`).join('')}</section>`}
${namedOnes ? section('Named weapons', namedOnes) : ''}`,
    });
  }
  /** Which bosses give a named weapon, from the settings of their rewards. */
  function dropsOf(n) {
    const all = Object.entries(facts.config.rewards).flatMap(([tier, list]) => list.filter(r => r.weapon?.named && bare(r.weapon.named.id) === n.id).map(r => {
      const family = facts.families.find(f => f.title?.id === r.weapon.named.boss), form = family?.forms.find(f => f.tier === tier);
      return form && `<a href="${link(`mobs/${family.id}/${tier.replace('_', '-')}/`)}">${escape(form.name)}</a>, ${percent((r.chance ?? 1) * r.weapon.named.chance)} of the time`;
    }).filter(Boolean));
    return all.length ? [['Dropped by', all.join('<br>')]] : [];
  }
  if (wrong()) return { more: () => '' };

  const typeCard = t => `<a href="${link(t.to)}" class="card" style="--c:${escape(t.text.head.color)}">${picture(t.picture)}<b>${escape(t.name)}</b><span>${escape(plain(t.text.intro).split('. ')[0].replace(/\.?$/, '.'))}</span></a>`;
  const groups = [['One-handed', types.filter(t => !t.data.two_handed)], ['Two-handed', types.filter(t => t.data.two_handed)]].filter(([, all]) => all.length);
  const typeCards = groups.map(([name, all]) => `<h3 class="group">${name}</h3><div class="cards">${all.map(typeCard).join('')}</div>`).join('');
  const head = (t, extra = '') => `<div class="plain"><h1>${escape(t.head.title)}</h1>${headLine(t.head.state)}${blocks(t.intro, link)}${extra}</div>`;
  const back = t => ({ title: t.head.title, about: t.intro, state: t.head.state });

  // Effects that only a named weapon has are told with it.
  const rolled = [...gear.effects.values()].filter(e => e.data.weight !== 0);
  const weaponEffects = rolled.map(e => {
    const body = part(effectTexts, e.id);
    found(e.name, `${PAGES.weapons}#${e.id}`, 'Weapon effect', body);
    const only = types.filter(t => fits(e, t)), rest = types.filter(t => !only.includes(t)), heavyOnes = types.every(t => !!t.data.two_handed === only.includes(t));
    return entry({ id: e.id, name: e.name, text: blocks(body, link), chips: [...effectChips(e), ['Costs', `${number(e.data.share[0] * 100)} to ${percent(e.data.share[1])} of the power`], only.length < types.length && (!heavyOnes && rest.length < only.length ? ['Not on', and(rest.map(t => t.name))] : ['Only on', heavyOnes ? 'two-handed weapons' : and(only.map(t => t.name))])].filter(Boolean) });
  });
  const spells = [...gear.spells.values()].map(e => {
    const body = part(spellTexts, e.id);
    found(e.name, `${PAGES.weapons}#spell-${e.id}`, 'Lesser spell', body);
    return entry({ id: `spell-${e.id}`, name: e.name, text: blocks(body, link), chips: effectChips(e) });
  });
  const openNamed = types.flatMap(t => t.named.filter(n => !secret(n.id)).map(n => `<a href="${link(`${t.to}#${n.id}`)}" class="card" style="--c:${escape(t.text.head.color)}">${picture(`pictures/weapon-${n.id}.png`)}<b>${escape(n.name)}</b><span>${escape(t.name)}</span></a>`));
  page({
    to: PAGES.weapons, ...back(weaponPage), image: types[0].picture,
    body: `${head(weaponPage)}<section class="part"><h2>Kinds</h2><p>Pick one to turn it in 3D and to change its parts.</p>${typeCards}</section>
${section('How strong they are', html(weaponPage, 'strength') + table(['Damage per hit', ...usual(types[0]).map(([m]) => escape(m.name))], types.map(t => [`<a href="${link(t.to)}">${escape(t.name)}</a>`, ...usual(t).map(([, d]) => number(+d.toFixed(1)))])), 'strength')}
${section('Rarity', html(weaponPage, 'rarity') + rarityTable(gear.rarities, others.crafted_max_rarity), 'rarity')}
${section('Effects', html(weaponPage, 'effects') + entries(weaponEffects), 'effects')}
${section('Lesser spells', (gear.hasSpells ? html(weaponPage, 'spells') : '') + entries(spells), 'spells')}
${section('Materials', html(weaponPage, 'materials') + table(['Material', 'Family', 'Damage of a plain sword', 'Blocks let through', 'Blocks cost', 'Armor while held', 'Durability', 'Repaired with', 'A new part takes'], [...gear.materials.values()].map(m => [escape(m.name), escape(words(bare(m.data.family || 'metal'))), number((m.data.level ?? 6) * (m.trade.damage ?? 1)), ...['block_leak', 'block_cost'].map(f => percent(m.trade[f] ?? 1)), m.trade.armor ? `+${number(m.trade.armor)}` : '0', Math.round(m.data.durability * (m.trade.durability ?? 1)), escape(words(bare(m.data.items).split('/').reverse().join('_'))), m.data.swap_cost ?? 4])), 'materials')}
${openNamed.length ? section('Named weapons', `${html(weaponPage, 'named')}<div class="cards">${openNamed.join('')}</div>`, 'named') : ''}
${section('Found weapons', html(weaponPage, 'found'), 'found')}
${section('The game’s own weapons, and other mods’', html(weaponPage, 'others'), 'others')}
${planned('weapons')}`,
  });

  // Gems

  const SLOTS = { weapon: 'Melee weapons', ranged: 'Bows', magic: 'Casting items', head: 'Head', chest: 'Chest', legs: 'Legs', feet: 'Feet' };
  const gemPlaces = ours.gem_chests.map(chestName);
  const weaponGems = [...gear.gems.values()].filter(g => g.slots.some(s => ['weapon', 'ranged', 'magic'].includes(s))), often = odds(new Map(weaponGems.map(g => [g.id, g])));
  const gemEntry = g => {
    const body = part(gemTexts, g.id);
    const teaser = gemTexts.sections.get(g.id)?.fields.spoiler;
    if (teaser != null) return site.veil(entry({ id: g.id, name: g.name, text: blocks(body, link), chips: [] }), { teaser });
    let image = '';
    if (g.picture) {
      write(`pictures/gem-${g.id}.png`, fs.readFileSync(g.picture));
      image = picture(`pictures/gem-${g.id}.png`, ' class="pixels"');
    }
    found(g.name, `${PAGES.gems}#${g.id}`, 'Gem', body);
    return entry({ id: g.id, name: g.name, text: blocks(body, link) + filmed(`gem/${g.id}`, g.name), image, chips: [['Goes into', and(g.slots.map(s => SLOTS[s] || words(s)))], weaponGems.includes(g) && ['Among found gems', often(g)]].filter(Boolean) });
  };
  const armorGems = [...gear.gems.values()].filter(g => !weaponGems.includes(g));
  page({
    to: PAGES.gems, ...back(gemTexts), image: weaponGems.some(g => g.picture) ? `pictures/gem-${weaponGems.find(g => g.picture).id}.png` : undefined,
    body: `${head(gemTexts, `<h2>Where they are</h2><p>${percent(gear.gemChance)} of these chests hold a gem for weapons: ${escape(and(gemPlaces))}. <a href="${link(PAGES.finding)}">All places</a></p>`)}
${section('Gems for weapons', entries(weaponGems.map(gemEntry)))}${armorGems.length ? section('Gems for armor', entries(armorGems.map(gemEntry))) : ''}${planned('gems')}`,
  });

  // Armor

  const sets = id => [...new Set(gear.tag('item', id).map(i => words(bare(i).replace(/_(helmet|chestplate|leggings|boots)$/, ''))))];
  const setNames = id => { const all = sets(id); return all.length ? escape(and(all)) : 'None'; };
  const armorEffects = [...gear.armorEffects.values()].filter(e => e.data.weight !== 0).map(e => {
    const body = part(armorTexts, e.id);
    found(e.name, `${PAGES.armor}#${e.id}`, 'Armor effect', body);
    return entry({ id: e.id, name: e.name, text: blocks(body, link), chips: [['On', and((e.data.slots || []).map(s => SLOTS[s] || words(s)))], ...effectChips(e), ['Costs', `${range(e.data.share.map(s => s * worn.effects.armor), 2)} armor`]] });
  });
  const w = worn.weight, change = (f, less, more) => (f === 1 ? '' : `${percent(Math.abs(1 - f))} ${f < 1 ? less : more}`);
  const weights = [
    ['Which armor', setNames('slop_armor:weight/light'), 'All other armor', setNames('slop_armor:weight/heavy')],
    ...[
      ['A roll costs', k => change(k.roll_cost, 'less stamina', 'more stamina')], ['Stamina starts to come back', k => change(k.stamina_delay, 'sooner', 'later')],
      ['A weapon’s block lets through', k => change(k.block_leak, 'less', 'more')], ['A block costs', k => change(k.block_cost, 'less stamina', 'more stamina')],
      ['Knockback resistance', k => (k.knockback_resistance ? `${percent(Math.abs(k.knockback_resistance))} ${k.knockback_resistance > 0 ? 'more' : 'less'}` : '')], ['Armor points', k => change(k.armor, 'less', 'more')],
    ].map(([label, of]) => [label, of(w.light), '', of(w.heavy)]).filter(r => r[1] || r[3]),
  ];
  // Trims: the numbers of a pattern are the lists with one for each step.
  const everyNth = n => (n === 0 ? '' : n === 1 ? 'all' : `every ${n}${{ 2: 'nd', 3: 'rd' }[n] || 'th'}`);
  const blocksOf = n => `${number(n)} ${n === 1 ? 'block' : 'blocks'}`;
  const STEPS = {
    pull_items: ['Items come from', r => r.blocks.map(blocksOf)],
    walk_while_using: ['Your speed is', r => r.speed.map(percent)],
    shorten_harmful: ['Shorter by', r => r.part.map(percent)],
    share_potions: ['Longer by', r => r.more.map(percent)],
    leap: ['You fly up', r => r.height.map(blocksOf)],
    pass_walls: ['Through walls of', r => r.blocks.map(blocksOf)],
    beat_wings: ['Cooldown', r => r.rest.map(seconds)],
    long_run: ['Faster by', r => r.faster.map(percent)],
    water_born: ['Faster by', r => r.faster.map(percent)],
    fell_trees: ['Fells up to', r => r.logs.map(n => `${number(n)} logs`)],
    smelted_drops: ['One more', r => r.one_more_every.map(n => `${everyNth(n)} ore`)],
    show_ores: ['Shows ore within', r => r.blocks.map(blocksOf)],
    harvest_field: ['Harvests', r => r.width.map(n => `${number(n)} × ${number(n)} blocks`)],
    sense_movement: ['Senses within', r => r.blocks.map(blocksOf)],
    find_places: ['Finds within', r => r.blocks.map(blocksOf)],
    black_fire: ['Fire burns', r => r.seconds.map(seconds)],
    draw_together: ['Draws from', r => r.blocks.map(blocksOf)],
    step_in: ['Carries you', r => r.blocks.map(blocksOf)],
    leave_cloud: ['Cloud stays', r => r.seconds.map(seconds)],
    refill_hand: ['Also refills', r => [1, 2, 3, 4, 5].map(n => ({ [r.off_hand]: 'Off hand', [r.tools]: 'Broken tools', [r.boxes]: 'From shulker boxes', [r.bundles]: 'From bundles' })[n] || 'Main hand')],
    call_horse: ['Horse stays', r => r.seconds.map(n => (n ? seconds(n) : 'While ridden'))],
    night_eyes: ['Of Night Vision', r => r.sight.map(percent)],
    piglin_friend: ['Pays double', r => r.double_every.map((n, i) => [everyNth(n), r.triple_every[i] ? `${everyNth(r.triple_every[i])} triple` : ''].filter(Boolean).join(', '))],
  };
  const trimSteps = t => {
    if (t.data.strength) return ['Farther by', ...t.data.strength.map(blocksOf)];
    const steps = STEPS[bare(t.data.rule.type)];
    if (!steps) problems.add('wiki/lib/gear.mjs', `STEPS says nothing about the trim rule "${t.data.rule.type}"`);
    return steps ? [steps[0], ...steps[1](t.data.rule)] : [];
  };
  // A surprise, such as the trim of a hidden boss, is in no table and no search result, only behind its veil, with its numbers.
  const trimName = t => trimTexts.sections.get(t.id)?.name || words(t.id), veiled = t => trimTexts.sections.get(t.id)?.fields.spoiler ?? (site.bosses.some(b => b.secret && b.id === t.id) ? '' : undefined);
  const trimHead = ['Pattern', 'What grows', '1 piece', '2', '3', '4', '4 with material'], trimRow = t => [escape(trimName(t)), ...trimSteps(t).map(escape)];
  const patterns = [...gear.trims.values()].map(t => {
    const body = part(trimTexts, t.id);
    if (veiled(t) != null) return site.veil(`<h3>${escape(trimName(t))}</h3>${blocks(body, link)}${filmed(`armor/${t.id}`, `${trimName(t)} trim`, true)}${table(trimHead, [trimRow(t)])}`, { teaser: veiled(t) || undefined, kind: 'entry' });
    found(`${trimName(t)} trim`, `${PAGES.armor}#trim-${t.id}`, 'Armor trim', body);
    return entry({ id: `trim-${t.id}`, name: trimName(t), text: blocks(body, link) + filmed(`armor/${t.id}`, `${trimName(t)} trim`) });
  });
  const trimTable = table(trimHead, [...gear.trims.values()].filter(t => veiled(t) == null).map(trimRow));
  const trimMaterials = table(['Material', 'Counts as one piece more'], [...gear.trimMaterials.values()].map(m => [words(m.id), html(trimMaterialTexts, m.id).replace(/^<p>|<\/p>\s*$/g, '')]));

  page({
    to: PAGES.armor, ...back(armorPage),
    body: `${head(armorPage)}
${section('Found armor', html(armorPage, 'found'), 'found')}
${section('Rarity', html(armorPage, 'rarity') + rarityTable(gear.armorRarities, worn.crafted_max_rarity), 'rarity')}
${section('Effects', html(armorPage, 'effects') + entries(armorEffects), 'effects')}
${worn.trims.enabled ? section('Trims', html(armorPage, 'trims') + trimTable + entries(patterns), 'trims') + section('Materials of trims', html(armorPage, 'trim_materials') + trimMaterials, 'trim-materials') : ''}
${w.enabled ? section('Weight', html(armorPage, 'weight') + table(['', 'Light', 'Medium', 'Heavy'], weights), 'weight') : ''}
${planned('armor')}`,
  });

  // Where to find it

  const chances = c => Object.keys(SOURCES).map(s => c[`${s}_chance`]);
  const [forWeapons, forArmor] = [chances(others), chances(worn)];
  const best = c => (c ? `, ${words(c)} at most` : '');
  const inBag = bag => bag.find(line => line.startsWith('A weapon'))?.match(/[\d.]+%/)?.[0] ?? '';
  const mobRows = TIERS.flatMap(tier => (facts.config.rewards[tier] || []).filter(x => x.weapon).map(x => [`${words(tier)}${isBoss(tier) ? ' bosses' : ' mobs'}`, percent(x.chance ?? 1), isBoss(tier) ? inBag(facts.bags[tier]) : '']));
  const bossRows = site.bosses.filter(b => !b.secret && bossWeapon(b.settings)).map(b => [`<a href="${link(b.to)}">${escape(b.name.split(',')[0])}</a>`, percent(facts.bossConfig.weapon_drop_percent / 100), inBag(b.bag)]);
  const price = (count, tag) => `${count} ${escape(and(gear.tag('item', tag).map(words)))}`;
  page({
    to: PAGES.finding, ...back(findPage),
    body: `${head(findPage)}
${section('Any weapon or armor', html(findPage, 'rolls') + table(['Where it comes from', 'Weapons', 'Armor'], Object.entries(SOURCES).map(([id, name], i) => [name, percent(forWeapons[i]) + (id === 'crafted' ? best(others.crafted_max_rarity) : ''), percent(forArmor[i]) + (id === 'crafted' ? best(worn.crafted_max_rarity) : '')])), 'rolls')}
${section('Our own weapons', html(findPage, 'weapons') + table(['Who drops it', 'How often', 'In each player’s bag'], [...mobRows, ...bossRows]), 'weapons')}
${section('Extra armor', html(findPage, 'strongest_armor') + table(['Where', 'How often'], [['With a weapon from the strongest bosses', percent(worn.found.boss_chance)], ...worn.found.deep_chests.map(c => [`Chests: ${escape(chestName(c))}`, percent(worn.found.deep_chest_chance)])]), 'strongest-armor')}
${section('Gems', html(findPage, 'gems') + table(['Chests', 'How often'], gemPlaces.map(c => [escape(c), percent(gear.gemChance)])), 'gems')}
${section('A new roll at the anvil', html(findPage, 'anvil') + table(['', 'Takes', 'Levels'], [['Weapons', price(ours.reroll_materials, 'slop_weapons:reroll_material'), ours.reroll_levels], ['Armor', price(worn.reroll_materials, 'slop_armor:reroll_material'), worn.reroll_levels]]), 'anvil')}
${planned('finding')}`,
  });

  setPages(site, originalSets, [...gear.armorRarities.values()]);

  // All of it

  const firstLine = t => escape(plain(t.intro).split('. ')[0].replace(/\.?$/, '.'));
  page({
    to: PAGES.gear, ...back(hub), image: types[0].picture,
    body: `${head(hub)}<section class="part"><div class="cards">${[[weaponPage, 'weapons'], [gemTexts, 'gems'], [armorPage, 'armor'], [setsPage, 'sets'], [findPage, 'finding']].map(([t, id]) => `<a href="${link(PAGES[id])}" class="card wide"><b>${escape(t.head.title)}</b><span>${firstLine(t)}</span></a>`).join('')}</div></section>
${section('Weapons in 3D', typeCards)}${planned()}`,
  });

  const homes = new Map(types.flatMap(t => t.named.map(n => [n.id, t])));
  return {
    more: id => (homes.has(id) && !secret(id) ? `<p><a href="${link(`${homes.get(id).to}#${id}`)}">See it in 3D</a></p>` : ''),
  };
}

/** Pixels a block where weapons stand beside a player. */
const LINEUP = 110;
const walk = (json, name) => name.split('.').reduce((v, k) => v?.[k], json);
/** The damage of a kind of the materials that it is found of, weakest first. */
const usual = type => type.damage.filter(([m]) => (m.data.weight ?? 10) > 0).sort((a, b) => (a[0].data.level ?? 6) - (b[0].data.level ?? 6) || a[1] - b[1]);
const chestName = id => words(id.replace(/^.*\//, ''));

/** Finds a number in a data file by its path, or by its name alone if only one is called so. */
function inside(json) {
  return name => {
    const straight = walk(json, name);
    if (typeof straight === 'number') return straight;
    const all = new Set();
    const look = v => { if (v && typeof v === 'object') for (const [k, x] of Object.entries(v)) { if (k === name && typeof x === 'number') all.add(x); look(x); } };
    look(json);
    return all.size === 1 ? [...all][0] : undefined;
  };
}
