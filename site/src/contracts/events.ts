import type { AttackId, Key, Level, Model, ModelId, PhaseId, Tier, Vector } from './data.ts';
export interface Scope { record: Key; instance: string }
export type Source = 'user' | 'restore' | 'url' | 'sync';
export interface Changes {
  phase: { phaseId: PhaseId | null };
  attack: { attackId: AttackId | null };
  tier: { family: Key<'family'>; tier: Tier };
  reveal: { open: boolean; level: Level };
  effects: { enabled: boolean };
  fieldGuide: { enabled: boolean };
}
export type Detail<K extends keyof Changes> = Scope & Changes[K] & { source: Source };
export function emit<K extends keyof Changes>(name: K, detail: Detail<K>) {
  document.dispatchEvent(new CustomEvent('slop:' + name, { detail }));
}
export function listen<K extends keyof Changes>(name: K, scope: Scope, signal: AbortSignal,
  receive: (detail: Detail<K>) => void) {
  document.addEventListener('slop:' + name, event => {
    const d = (event as CustomEvent<Detail<K>>).detail;
    if (d.record === scope.record && d.instance === scope.instance) receive(d);
  }, { signal });
}
export interface Pose { model: ModelId; animation?: string; form?: string; seconds?: number }
export interface Camera { target: Vector; yaw: number; pitch: number; zoom: number }
export interface Lease {
  release(): void;
  pose(pose: Pose): void;
  seek(seconds: number): boolean;
  compare(models: Model[], player: boolean): void;
  tween(camera: Camera, milliseconds: number): Promise<void>;
  rear(enabled: boolean): void;
  inspect(subtree: number | null): void;
}
export interface Viewer {
  acquire(host: HTMLElement, models: Model[], scope: Scope, signal: AbortSignal): Promise<Lease>;
}
