export const levels = ['blind', 'guided', 'complete'] as const;
export type Level = typeof levels[number];
export type State = 'work' | 'planned' | 'done' | 'ready' | 'waiting' | 'dropped' | 'unknown';
export const tiers = ['leather', 'gold', 'iron', 'diamond', 'netherite', 'nether_star'] as const;
export type Tier = typeof tiers[number];
export const kinds = [
  'home', 'index', 'boss', 'follower', 'family', 'tier', 'keyword', 'comparison',
  'weapon', 'armor', 'part', 'effect', 'spell', 'trim', 'material', 'rarity', 'set', 'gem',
  'recipe', 'item', 'biome', 'place', 'event', 'mod', 'guide', 'maker', 'settings', 'command',
  'progression', 'progress', 'changelog', 'surprises', 'search', '404', 'veil'
] as const;
export type Kind = typeof kinds[number];
export type Key<K extends Kind = Kind> = `${K}:${string}`;
export type Share = `v-${string}`;
export type PhaseId = `phase-${number}`;
export type AttackId = string;
export type ModelId = string;
export type Json = string | number | boolean | null | readonly Json[] | { readonly [key: string]: Json };
export type Link = { label: string } & ({ key: Key; fragment?: string } | { external: string });
export type Block =
  | { type: 'text' | 'heading' | 'code'; text: string }
  | { type: 'list'; items: string[] }
  | { type: 'table'; rows: string[][] }
  | { type: 'reference'; tag: string; argument: string; value?: Json };
export interface Issue {
  number: number; title: string; labels: string[]; state: 'open' | 'done' | 'dropped';
  status: State; url: string; created?: string; updated?: string; closed?: string; visibility: Level
}
export type Gate = { hint?: string } & (
  { fact: string; target?: Key } | { all: Gate[] } | { any: Gate[] } | { at_least: number; of: Gate[] }
);
export type Vector = [number, number, number];
export interface Model {
  id: ModelId; name: string; bounds: [Vector, Vector]; unit: 'blocks'; forms: string[];
  animations: { id: string; seconds?: number }[]; file: string; poster: string; glow: boolean;
  look: Readonly<Record<string, Json>>; under?: ModelId
}
export interface Clip {
  id: string; width: number; height: number; filmed: string; outdated: boolean;
  state: 'video' | 'still' | 'missing'; still?: string; video?: string;
  asset?: string; sha256?: string; fingerprint: string
}
export interface Stat {
  id: string; value: number;
  unit: 'health' | 'armor' | 'toughness' | 'damage' | 'xp' | 'blocks' | 'seconds' | 'multiplier' | 'percent'
}
export interface Phase {
  id: PhaseId; upper: number; lower: number; form?: string; attackIds?: AttackId[];
  advice?: string; warning?: string
}
export interface Attack {
  id: AttackId; name: string; text: string; visibility: Level; watch?: string; response?: string;
  advice?: string; animation?: string; model?: ModelId; clipId?: string; phases?: PhaseId[];
  players?: [number, number]; chips: [string, string][]
}
export interface Drop {
  item: string; min: number; max: number; chance: number; requires?: string; level?: number;
  named?: { id: string; chance: number }
}
export interface LootGroup { audience: 'party' | 'player'; entries: Drop[] }
export interface Encounter {
  family?: Key<'family'>; tier?: Tier; boss?: Key<'boss'>; followers: Key<'follower'>[];
  models: Model[]; gate?: Gate; order: Key[]; implementation: State;
  natural: 'world' | 'unavailable' | 'unknown'; test: 'command' | 'unknown'; access?: string;
  stats: Stat[]; phases: Phase[]; attacks: Attack[]; loot: LootGroup[]
}
export interface Equipment {
  data: Record<string, Json>; blades?: string[]; handles?: string[]; slots?: string[];
  damage?: [string, number][]; moves?: Json; kit?: string; models?: Model[];
  bonuses?: { pieces: number; text: string; clipId?: string }[]
}
export interface Setting {
  id: string; key: string; group: string; text: string; display: string;
  defaults: { stars: string[]; value: Json }[]; secret: boolean
}
export interface Command {
  id: string; key: string; ways: string[]; level: number; permission: string; text: string; secret: boolean
}
export type Release = { status: 'unknown' } | { status: 'released'; url: string; version: string };
export interface Details {
  boss: Encounter; tier: Encounter; follower: Encounter; family: { tiers: Key<'tier'>[] };
  keyword: { category: string; mobs: string[] }; biome: { rare: boolean; facts: [string, string[]][]; colors: [string, string][] };
  place: { example: boolean; plan?: Json }; event: { sourceId: string };
  mod: { version?: string; requires: Record<string, string>; release: Release };
  settings: { name: string; owner: 'server' | 'player'; entries: Setting[] };
  command: { entries: Command[] }; item: { category: string; quote?: string; recipe?: Json };
  guide: { topic: string }; maker: { topic: string };
  weapon: Equipment; armor: Equipment; part: Equipment; effect: Equipment; spell: Equipment;
  trim: Equipment; material: Equipment; rarity: Equipment; set: Equipment; gem: Equipment;
  recipe: { ingredients: Json; result: Json };
}
export interface Card<K extends Kind = Kind> {
  kind: K; key: Key<K>; id: string; share: Share; title: string; summary: string; state: State
}
export type Entry<K extends Kind = Kind> = K extends Kind ? Card<K> & {
  source: string; blocks: Block[]; links: Link[]; related: Key[]; visibility: Level;
  issues: number[]; anchors: string[]; clips: string[]; color?: string;
  detail: K extends keyof Details ? Details[K] : null
} : never;
export type Fight = Entry<'boss' | 'tier' | 'follower'>;
export interface SearchDocument { key: Key; title: string; text: string; fragment?: string }
export interface Media {
  id: string; state: 'both' | 'model' | 'art' | 'animation' | 'text' | 'hidden';
  variants: { role: string; url: string; width: number; height: number; mime: string; alt: string;
    focal?: [number, number]; seconds?: number; poster?: string }[]
}
export interface Theme { id: string; tokens: Readonly<Record<string, string>>; media: string[]; effects: string[] }
export interface Snapshot {
  minecraft: string; date: string; saved: string; repository: string; release: Release;
  records: Entry[]; issues: Issue[]; clips: Clip[]; themes: Record<string, Theme>; media: Record<string, Media>
}
export interface Projection extends Snapshot {
  level: Level; cards: Card[]; search: SearchDocument[];
  get<K extends Kind>(key: Key<K>): Entry<K> | undefined;
  all<K extends Kind>(kind: K): Entry<K>[];
}
export interface Site { project(level?: Level): Projection }
export type RoutePolicy = (key: Key) => string;
