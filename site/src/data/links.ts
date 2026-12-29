import type { Key, RoutePolicy } from '../contracts/data.ts';

const policies = (import.meta.env
  ? import.meta.glob('../features/navigation/route[s].ts', { eager: true }) : {}) as Record<string, { pathFor: RoutePolicy }>;
const policy = Object.values(policies)[0]?.pathFor;
export const proof = !policy;
if (proof && import.meta.env?.SSR && process.env.SLOP_RELEASE === '1') throw Error('Install the navigation route policy before release');
export const base = (import.meta.env?.BASE_URL || '/').replace(/\/*$/, '/');

export function destination(key: Key, resolve: RoutePolicy | undefined = policy) {
  const path = resolve ? resolve(key) : key === 'home:home' ? '' : key === '404:404' ? '404.html'
    : `proof/${key.replace(':', '/')}/`;
  const [page, fragment, ...extra] = path.split('#');
  if ((page !== '' && page !== '404.html' && !/^([a-z0-9_-]+\/)+$/.test(page)) ||
      extra.length || (fragment !== undefined && !/^[\w-]+$/.test(fragment))) throw Error(`${key}: invalid path ${path}`);
  return { page, fragment };
}
export function href(key: Key, fragment?: string) {
  const target = destination(key);
  const anchor = fragment || target.fragment;
  return base + target.page + (anchor ? '#' + encodeURIComponent(anchor) : '');
}
