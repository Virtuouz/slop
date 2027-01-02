// What the wiki knows about weapons, gems and armor from the data files of all mods. A new file there
// shows up by itself.
import fs from 'node:fs';
import path from 'node:path';
import { readJson } from './models.mjs';
import { readPng } from './png.mjs';

const FORMS = [1, 2, 3, 4, 5];
const plainId = id => id.replace(/^#?.*:/, '');

export function readGear(root, problems) {
  read.clear();
  const mods = ['core', ...fs.readdirSync(path.join(root, 'mods')).sort().map(m => `mods/${m}`)].map(m => path.join(root, m, 'src/main/resources')).filter(d => fs.existsSync(d));
  const under = (dir, of) => mods.flatMap(m => {
    const all = path.join(m, dir);
    return fs.existsSync(all) ? fs.readdirSync(all).sort().map(ns => ({ ns, at: path.join(all, ns, of) })).filter(x => fs.existsSync(x.at)) : [];
  });
  const lang = Object.assign({}, ...under('assets', 'lang/en_us.json').map(x => readJson(x.at)));
  const name = key => {
    if (!lang[key]) problems.add('language file', `the name ${key} is missing`);
    return lang[key] || key;
  };

  /** The files of a data pack registry, such as `slop_weapons/part`, by name. */
  const registry = (where, title) => new Map(under('data', where).flatMap(({ ns, at }) => fs.readdirSync(at).filter(f => f.endsWith('.json')).sort().map(f => {
    const id = f.slice(0, -5);
    return [id, { id, ns, data: readJson(path.join(at, f)), ...(title ? { name: name(`${title}.${ns}.${id}`) } : {}) }];
  })));
  /** The IDs in a tag, such as `item/found/1`, those of other tags with `#`. */
  const tag = (of, id) => {
    const [ns, file] = id.replace('#', '').split(':');
    return under('data', `tags/${of}/${file}.json`).filter(x => x.ns === ns).flatMap(x => readJson(x.at).values.map(v => v.id || v));
  };
  const texture = id => {
    const [ns, file] = id.split(':');
    return under('assets', `textures/${file}.png`).find(x => x.ns === ns)?.at;
  };

  const weapons = readJson(path.join(root, 'wiki/facts/weapons.json')), armor = readJson(path.join(root, 'wiki/facts/armor.json'));
  const parts = registry('slop_weapons/part', 'part'), materials = registry('slop_weapons/material', 'material');
  const lengths = registry('slop_weapons/handle_length'), families = registry('slop_weapons/material_family');
  // What a material gives and takes, as in TradeData.java: its own numbers, else its family's.
  for (const m of materials.values()) {
    const all = { ...families.get(plainId(m.data.family || 'metal'))?.data, ...m.data.trade };
    m.trade = all.only_with_spells && !weapons.spells ? {} : all;
  }
  const movesets = registry('slop_combat/moveset'), fights = [...registry('slop_combat/weapon').values()];
  const named = registry('slop_weapons/named', 'named');

  // The blades and limbs of the recipes.
  const crafted = new Set([...registry('recipe').values()].map(r => plainId(r.data.result?.components?.['slop_weapons:weapon']?.blade || '')));
  // Match WikiFactsTest. The command-only hammer and its two parts have no published rolls.
  const weaponTypes = registry('slop_weapons/weapon_type');
  weaponTypes.delete('great_hammer');
  parts.delete('great_haft');
  parts.delete('great_hammer_c');
  const types = new Map([...weaponTypes].map(([id, t]) => {
    // As in Kinds.java: the parts of its class or length, and those that its tags name.
    const fitting = (slot, of, key, wanted) => [...new Set([
      ...(of ? tag('slop_weapons/part', of).map(plainId).filter(p => parts.has(p) || problems.add(of, `there is no part "${p}"`)) : []),
      // The plain ones first, which cost nothing and can be crafted: the pictures show them.
      ...[...parts.values()].filter(p => p.data.slot === slot && wanted && p.data[key] === wanted).sort((a, b) => (a.data.share ?? 0) - (b.data.share ?? 0) || crafted.has(b.id) - crafted.has(a.id)).map(p => p.id),
    ])];
    const hands = t.data.two_handed ?? lengths.get(plainId(t.data.handle || ''))?.data.two_handed ?? false;
    const fight = fights.filter(f => f.data.items === t.data.item).sort((a, b) => (b.data.priority || 0) - (a.data.priority || 0))[0];
    const type = {
      ...t, data: { ...t.data, two_handed: hands, draw: weapons.draws[id] }, name: name(`item.${t.data.item.replace(':', '.')}`),
      blades: fitting(t.data.ranged ? 'limbs' : 'blade', t.data.blades, 'class', t.data.head), handles: fitting(t.data.ranged ? 'grip' : 'handle', t.data.handles, 'length', t.data.handle),
      damage: Object.entries(weapons.damage[id] || {}).map(([m, d]) => [materials.get(m), d * (materials.get(m)?.trade.damage ?? 1)]).filter(([m]) => m), moves: fight && movesets.get(plainId(fight.data.moveset))?.data,
      named: [...named.values()].filter(n => plainId(n.data.type) === id),
    };
    // The wand and staff given without parts start with the crystal.
    if (t.ns === 'slop_magic') type.blades.sort((a, b) => (b === 'pronged_crystal') - (a === 'pronged_crystal'));
    if (!type.damage.length) problems.add('wiki/facts/weapons.json', `says nothing about the weapon type "${id}". Run ./gradlew :mods:weapons:test, which writes it anew`);
    type.kit = kit(type);
    return [id, type];
  }));

  /** All layers of one kind of weapon, for weapon.js. */
  function kit(type) {
    const [ns, item] = type.data.item.split(':');
    const looks = (space, file) => under('assets', `weapon_looks/${file}`).find(x => x.ns === space)?.at;
    // A part's pictures for this weapon, else those it has for all.
    const folder = (space, file, family) => [item, 'part'].flatMap(f => (family ? [`${f}/${family}`, f] : [f])).find(f => looks(space, `${f}/${file}.png`)) || item;
    const grip = type.handles[0], space = parts.get(grip)?.ns;
    const picture = grip && looks(space, `${folder(space, grip)}/${grip}.png`);
    const size = picture && png(picture).height === 64 ? 64 : 32;
    const layer = (space, file, dir, column = 0, row = 0) => {
      const at = looks(space, `${dir}/${file}.png`), thick = looks(space, `${dir}/${file}_depth.png`);
      if (!at) return null;
      const image = png(at), depth = thick && png(thick), out = [];
      for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
          const o = ((row * size + y) * image.width + column * size + x) * 4, d = image.data;
          if (!(d[o + 3] >= 128)) continue;
          out.push(x, y, (d[o] << 16) | (d[o + 1] << 8) | d[o + 2], depth ? Math.max(1, Math.min(7, Math.floor(depth.data[o] / 32))) : 2);
        }
      }
      return out;
    };
    /** A part's picture: one for all forms, else one for each side by side, as in WeaponLook.java. */
    const drawing = (space, file, dir) => {
      const at = looks(space, `${dir}/${file}.png`);
      return at && png(at).width >= FORMS.length * size ? { forms: FORMS.map(f => layer(space, file, dir, f - 1)) } : { layer: layer(space, file, dir) };
    };
    // As in the game: what nobody has drawn shows as a blank.
    const drawn = (id, blank, family) => {
      const own = parts.get(id).ns, dir = folder(own, id, family);
      return looks(own, `${dir}/${id}.png`) ? [own, id, dir] : [ns, blank, folder(ns, blank)];
    };
    const growth = (space, file, dir) => [0, 1, 2, 3, 4].map(c => [0, 1].map(r => layer(space, `growth/${file}`, dir, c, r) || []));
    const blade = (id, family) => {
      const [space, file, dir] = drawn(id, 'missing_blade', family), grown = looks(space, `${dir}/growth/${file}.png`) ? [space, file, dir] : [ns, 'missing_blade', folder(ns, 'missing_blade')];
      return { ...drawing(space, file, dir), growth: growth(...grown) };
    };
    const handle = (id, family) => {
      const [space, file, dir] = drawn(id, 'missing_handle', family), at = looks(space, `${dir}/${file}.json`);
      return { ...drawing(space, file, dir), at: (at && readJson(at).blade_offset) || [0, 0], ...(looks(space, `${dir}/growth/${file}.png`) ? { growth: growth(space, file, dir) } : {}) };
    };
    // Pictures of their own for some families of materials, by the family's name.
    const families = [...new Set([...materials.values()].map(m => plainId(m.data.family || 'metal')))];
    const all = (ids, make, blank) => Object.fromEntries(ids.map(id => {
      const usual = drawn(id, blank)[2], own = families.filter(f => drawn(id, blank, f)[2] !== usual);
      return [id, { ...make(id), ...(own.length ? { families: Object.fromEntries(own.map(f => [f, make(id, f)])) } : {}) }];
    }));
    const blades = all(type.blades, blade, 'missing_blade'), handles = all(type.handles, handle, 'missing_handle');
    if (![...Object.values(blades), ...Object.values(handles)].every(p => p.layer || p.forms)) problems.add(`weapon_looks/${item}`, `the weapon type "${type.id}" has no pictures, not even missing_blade.png and missing_handle.png`);
    const model = under('assets', 'models/item/held_weapon.json')[0];
    const third = model ? readJson(model.at).display.thirdperson_righthand.scale[0] : 1;
    return {
      size, blades, handles, ranged: type.data.ranged,
      materials: Object.fromEntries([...materials.values()].map(m => {
        const own = looks(m.ns, `material/${m.id}.json`), look = own ? readJson(own) : {};
        return [m.id, { color: look.color || m.data.color, family: plainId(m.data.family || 'metal'), ...(look.fleck ? { fleck: look.fleck } : {}), ...(look.light || m.data.light ? { light: look.light || m.data.light } : {}) }];
      })),
      named: Object.fromEntries(type.named.map(n => [n.id, { layer: layer(n.ns, `named/${n.id}`, folder(n.ns, `named/${n.id}`)) || [], held: +((weapons.held_named[n.id] ?? 1) * third).toFixed(4) }])),
      // How large it is in a player's hand, in blocks.
      held: +((weapons.held[type.id] ?? 1) * third).toFixed(4),
    };
  }

  /** The picture of a gem, by the number its file gives in `model`. */
  const gemPicture = g => {
    const item = under('assets', 'models/item/gem.json').find(x => x.ns === g.ns);
    if (!item) return null;
    const base = readJson(item.at), wanted = `${g.ns}:gem`;
    const model = (base.overrides || []).filter(o => Math.abs((o.predicate[wanted] ?? 9) - (g.data.model || 0) / 100) < 1e-6)[0]?.model;
    const own = model && under('assets', `models/${plainId(model)}.json`).find(x => x.ns === g.ns);
    return texture((own ? readJson(own.at) : base).textures.layer0);
  };
  const gems = new Map([...registry('slop_weapons/gem', 'gem'), ...registry('slop_armor/gem', 'gem')].map(([id, g]) => [id, { ...g, slots: g.data.slots || ['weapon'], picture: gemPicture(g) }]));

  // As in Rarity.java: a file without a form has one more for each effect and gem slot.
  const rarities = where => new Map([...registry(where, 'rarity')].map(([id, r]) => [id, { ...r, form: r.data.form ?? Math.min(5, 1 + r.data.effects + r.data.gems) }]).sort(([, a], [, b]) => a.form - b.form || b.data.weight - a.data.weight));

  const chance = table => readJson(under('data', `loot_table/${plainId(table)}.json`).find(x => x.ns === table.split(':')[0]).at).pools[0].conditions?.find(c => c.condition === 'minecraft:random_chance')?.chance ?? 1;
  return {
    lang, name, tag, types, parts, materials, named, gems,
    hasSpells: weapons.spells, spells: registry('slop_weapons/spell', 'effect'),
    // What a part does for free has no price and never rolls. The part's own text tells of it.
    effects: new Map([...registry('slop_weapons/effect', 'effect')].filter(([, e]) => e.data.price)), armorEffects: registry('slop_armor/effect', 'effect'),
    rarities: rarities('slop_weapons/rarity'), armorRarities: rarities('slop_armor/rarity'),
    trims: registry('slop_armor/trim_pattern'), trimMaterials: registry('slop_armor/trim_material'),
    strengths: weapons.effects, armorStrengths: armor.effects,
    settings: { weapons: weapons.config, armor: armor.config },
    gemChance: chance('slop_weapons:gems'),
  };
}

const read = new Map();
function png(file) {
  if (!read.has(file)) read.set(file, readPng(fs.readFileSync(file), file));
  return read.get(file);
}
