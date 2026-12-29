import type { Media } from '../../contracts/data.ts';

// Button and Card accept a decorative "icon" slot. Divider takes "ornament".
export type Button = {
  label: string;
  children?: unknown;
  emphasis?: 'primary' | 'secondary';
  disabled?: boolean;
} & ({ href: string; action?: never } | { action: string; href?: never });

export interface Table {
  caption: string;
  columns: readonly { label: string; numeric?: boolean }[];
  rows: readonly (readonly (string | number)[])[];
  empty?: string;
}
export interface Card {
  heading: string;
  children?: unknown;
  href: string;
  summary: string;
  status: string;
  // Pass only a variant from the page's projected media.
  picture?: Media['variants'][number];
  veiled?: boolean;
}
export interface Tooltip { trigger: string; description: string; id: string }
export interface Divider { children?: unknown }
