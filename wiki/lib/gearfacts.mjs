// What the wiki knows about weapons, gems and armor from the data files of all mods. A new file there
// shows up by itself.
import fs from 'node:fs';
import path from 'node:path';
import { readJson } from './models.mjs';
import { readPng } from './png.mjs';

const plainId = id => id.replace(/^#?.*:/, '');

export function readGear(root, problems) {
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
  const lengths = registry('slop_weapons/handle_length');
  const movesets = registry('slop_combat/moveset'), fights = [...registry('slop_combat/weapon').values()];
  const named = registry('slop_weapons/named', 'named');

  const types = new Map([...registry('slop_weapons/weapon_type')].map(([id, t]) => {
    // As in Kinds.java: the parts of its class or length, and those that its tags name.
    const fitting = (slot, of, key, wanted) => [...new Set([
      ...(of ? tag('slop_weapons/part', of).map(plainId).filter(p => parts.has(p) || problems.add(of, `there is no part "${p}"`)) : []),
      ...[...parts.values()].filter(p => p.data.slot === slot && wanted && p.data[key] === wanted).map(p => p.id),
    ])];
    const hands = t.data.two_handed ?? lengths.get(plainId(t.data.handle || ''))?.data.two_handed ?? false;
    const fight = fights.filter(f => f.data.items === t.data.item).sort((a, b) => (b.data.priority || 0) - (a.data.priority || 0))[0];
    const type = {
      ...t, data: { ...t.data, two_handed: hands }, name: name(`item.${t.data.item.replace(':', '.')}`),
      blades: fitting('blade', t.data.blades, 'class', t.data.head), handles: fitting('handle', t.data.handles, 'length', t.data.handle),
      damage: weapons.damage[id], moves: fight && movesets.get(plainId(fight.data.moveset))?.data,
      named: [...named.values()].filter(n => plainId(n.data.type) === id),
    };
    if (!type.damage) problems.add('wiki/facts/weapons.json', `says nothing about the weapon type "${id}". Run ./gradlew :mods:weapons:test, which writes it anew`);
    type.kit = kit(type);
    return [id, type];
  }));

  /** All layers of one kind of weapon, for weapon.js. */
  function kit(type) {
    const [ns, item] = type.data.item.split(':'), size = 32;
    const looks = (space, file) => under('assets', `weapon_looks/${file}`).find(x => x.ns === space)?.at;
    // A part's pictures for this weapon, else those it has for all.
    const folder = (space, file) => [item, 'part'].find(f => looks(space, `${f}/${file}.png`)) || item;
    const layer = (space, file, column = 0, row = 0) => {
      const dir = folder(space, file), at = looks(space, `${dir}/${file}.png`), thick = looks(space, `${dir}/${file}_depth.png`);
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
    // As in the game: what nobody has drawn shows as a blank.
    const drawn = (id, blank) => (looks(parts.get(id).ns, `${folder(parts.get(id).ns, id)}/${id}.png`) ? [parts.get(id).ns, id] : [ns, blank]);
    const blades = Object.fromEntries(type.blades.map(id => {
      const [space, file] = drawn(id, 'missing_blade');
      const grown = looks(space, `${folder(space, `growth/${file}`)}/growth/${file}.png`) ? [space, file] : [ns, 'missing_blade'];
      return [id, { layer: layer(space, file), growth: [0, 1, 2, 3, 4].map(c => [0, 1].map(r => layer(grown[0], `growth/${grown[1]}`, c, r) || [])) }];
    }));
    const handles = Object.fromEntries(type.handles.map(id => {
      const [space, file] = drawn(id, 'missing_handle'), at = looks(space, `${folder(space, file)}/${file}.json`);
      return [id, { layer: layer(space, file), at: (at && readJson(at).blade_offset) || [0, 0] }];
    }));
    if (![...Object.values(blades), ...Object.values(handles)].every(p => p.layer)) problems.add(`weapon_looks/${item}`, `the weapon type "${type.id}" has no pictures, not even missing_blade.png and missing_handle.png`);
    const model = under('assets', 'models/item/held_weapon.json')[0];
    const third = model ? readJson(model.at).display.thirdperson_righthand.scale[0] : 1;
    return {
      size, blades, handles,
      materials: Object.fromEntries([...materials.values()].map(m => {
        const own = looks(m.ns, `material/${m.id}.json`), look = own ? readJson(own) : {};
        return [m.id, { color: look.color || m.data.color, ...(look.fleck ? { fleck: look.fleck } : {}) }];
      })),
      named: Object.fromEntries(type.named.map(n => [n.id, { layer: layer(n.ns, `named/${n.id}`) || [] }])),
      // How large it is in a player's hand, in blocks, by tier.
      held: (weapons.held[type.id] || [1, 1, 1, 1, 1]).map(f => +(f * third).toFixed(4)),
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

  const chance = table => readJson(under('data', `loot_table/${plainId(table)}.json`).find(x => x.ns === table.split(':')[0]).at).pools[0].conditions?.find(c => c.condition === 'minecraft:random_chance')?.chance ?? 1;
  return {
    lang, name, tag, types, parts, materials, named, gems,
    effects: registry('slop_weapons/effect', 'effect'), armorEffects: registry('slop_armor/effect', 'effect'),
    rarities: registry('slop_weapons/rarity', 'rarity'), armorRarities: registry('slop_armor/rarity', 'rarity'),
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
