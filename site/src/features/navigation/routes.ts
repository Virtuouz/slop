import type { Kind, RoutePolicy } from '../../contracts/data.ts';

export const styleGuide = 'preview/style-guide/';
const indexes: Record<string, string> = {
  bestiary: 'bestiary', bosses: 'bestiary/bosses', mobs: 'bestiary/families', horrors: 'bestiary/horrors',
  gear: 'armory', weapons: 'armory/weapons', armor: 'armory/armor', sets: 'armory/armor/sets',
  gems: 'armory/gems', items: 'armory/items', finding: 'armory/finding',
  world: 'world', biomes: 'world/biomes', guide: 'guide', keywords: 'guide/keywords', mods: 'guide/mods',
  reference: 'guide/reference', makers: 'guide/reference/makers', settings: 'guide/reference/settings',
  commands: 'guide/reference/commands', development: 'development',
};

export const modelAnchor = (id: string) => 'model-' + id.replaceAll('_', '-');

export const pathFor: RoutePolicy = key => {
  const [kind, raw] = key.split(':') as [Kind, string];
  const id = raw.replaceAll('_', '-');
  const [owner, child] = id.split('/');
  switch (kind) {
    case 'home': return '';
    case '404': return '404.html';
    case 'search': return 'search/';
    case 'surprises': return 'veil/';
    case 'veil': return 'veil/' + id + '/';
    case 'index':
      if (!Object.hasOwn(indexes, id)) throw Error('Assign a section to ' + key);
      return indexes[id] + '/';
    case 'boss': return 'bestiary/bosses/' + id + '/';
    case 'follower': return 'bestiary/bosses/' + owner + '/#' + modelAnchor(child);
    case 'family':
    case 'tier': return 'bestiary/families/' + id + '/';
    case 'comparison': return 'bestiary/compare/';
    case 'weapon': return 'armory/weapons/' + id + '/';
    case 'set': return 'armory/armor/sets/' + id + '/';
    case 'gem': return 'armory/gems/#' + id;
    case 'recipe':
    case 'item': return 'armory/items/#' + kind + '-' + id;
    case 'part':
    case 'spell': return 'armory/weapons/#' + kind + '-' + id;
    case 'armor':
    case 'trim': return 'armory/armor/#' + kind + '-' + id;
    case 'material':
    case 'effect':
    case 'rarity':
      return 'armory/' + (owner === 'weapon' ? 'weapons' : 'armor') + '/#' + kind + '-' + child;
    case 'biome':
    case 'place':
    case 'event': return 'world/' + kind + 's/' + id + '/';
    case 'progression': return 'world/progression/';
    case 'guide': return (['places', 'events'].includes(id) ? 'world/' : 'guide/') + id + '/';
    case 'keyword': return 'guide/keywords/#' + id;
    case 'mod': return 'guide/mods/' + id + '/';
    case 'settings': return 'guide/reference/settings/' + id + '/';
    case 'maker':
    case 'command': return 'guide/reference/' + kind + 's/' + id + '/';
    case 'progress': return 'development/roadmap/';
    case 'changelog': return 'development/changelog/';
  }
};
