import type { Attack, Card, Entry, Fight, Key, Kind, LootGroup, Media, Model, Phase, PhaseId, Projection, Theme, Tier, Snapshot } from './data.ts';
import type { Pose, Scope } from './events.ts';

export const home = ['opening', 'tiers', 'windows', 'combat', 'armory', 'world', 'development', 'invitation'] as const;
export const encounter = ['decoration', 'stage', 'dossier', 'observatory', 'phases', 'attacks', 'loot', 'interaction'] as const;
export const shell = ['header', 'preferences', 'search', 'main', 'footer'] as const;
export const slots = [...shell, ...home, ...encounter, 'tierExplorer', 'family', 'preview', 'icon', 'motion', 'media'] as const;
export type Slot = typeof slots[number];
export type IconId = `${string}/${string}`;
export interface Context { record: Entry; theme: Theme; projection: Projection }
export interface SiteProps { route: Key; title: string; description: string; theme: Theme; projection: Projection }
export interface Stage { record: Fight; media: Media; theme: Theme }
export interface Dossier { record: Fight; sections: string[] }
export interface Observatory { models: Model[]; initialPose?: Pose; scale: number }
export interface PhaseExplorer { phases: Phase[]; activeId?: PhaseId }
export interface AttackLibrary { attacks: Attack[]; phaseId?: PhaseId }
export interface Loot { groups: LootGroup[]; items: Entry<'item'>[] }
export interface TierExplorer {
  families: Entry<'family'>[]; initialFamily: Key<'family'>; initialTier: Tier; mode: 'home' | 'family'
}
export interface Family { family: Entry<'family'>; selectedTier?: Tier; theme: Theme }
export interface Preview { card: Card; media?: Media; icon?: IconId }
export interface Motion { enabled: boolean; signal: AbortSignal; root: HTMLElement }
export interface Inputs {
  stage: Stage; dossier: Dossier; observatory: Observatory; phases: PhaseExplorer;
  attacks: AttackLibrary; loot: Loot; tierExplorer: TierExplorer; family: Family;
  preview: Preview; icon: { id: IconId; label?: string }; media: { media: Media; role: string };
  motion: { effect: string; theme: Theme }
}
export type Props<S extends Slot> = S extends keyof Inputs ? Inputs[S] : Context;
export type View<P> = (props: P) => unknown;
export interface Island { mount(root: HTMLElement, scope: Scope, signal: AbortSignal): void | (() => void) }
export interface Client { file: `${string}.ts`; when: 'view' | 'click' }
export type Provider = {
  [S in Slot]: { slot: S; key?: Key; view: View<Props<S>>; client?: Client; order?: number }
}[Slot] | { route: Key | Kind; view: View<Context>; client?: Client };
export interface Feature { issue: number; providers: Provider[]; requires?: Key[] }
export interface LoaderInput {
  snapshot: Snapshot; root: string; problems: { add(where: string, remedy: string): void };
  read(file: string): JsonInput
}
export type JsonInput = import('./data.ts').Json;
export type Loader = (input: LoaderInput) => Promise<void> | void;
