// Which parts each weapon takes, where the parts meet, and how a picture is put together. The same
// for both directions: a direction is only a set of part shapes and what grows on them.
import { moved, raster } from './pix.mjs';

export const types = {
    sword: { blades: ['straight_blade', 'cleaver_blade'], handles: ['short_grip', 'long_grip'], socket: 14 },
    dagger: { blades: ['shiv_blade', 'hook_blade'], handles: ['short_grip', 'long_grip'], socket: 18 },
    hammer: { blades: ['maul_head', 'grave_slab'], handles: ['long_handle', 'short_haft'], socket: 32 },
};
export const names = {
    straight_blade: 'Straight Blade', cleaver_blade: 'Cleaver Blade', shiv_blade: 'Shiv Blade',
    hook_blade: 'Hook Blade', maul_head: 'Maul Head', grave_slab: 'Grave Slab',
    short_grip: 'Short Grip', long_grip: 'Long Grip', long_handle: 'Long Handle', short_haft: 'Short Haft',
};
// A short haft also brings the head lower.
const socketOf = (type, handle) => (handle === 'short_haft' ? 27 : types[type].socket);

/** The shapes of a weapon: its handle, its blade, and what its tier grows on them. */
export function shapes(look, type, blade, handle, tier = 1) {
    const at = socketOf(type, handle);
    const h = moved(look.handles[handle]?.(type) ?? look.missing.handle(type), at);
    const b = moved(look.blades[blade]?.(type) ?? look.missing.blade(type), at);
    const extra = tier > 1 || look.always ? look.grow({ type, tier, at, blade: b, handle: h }) : { under: [], over: [] };
    return [...extra.under, ...h, ...b, ...extra.over];
}
export const cells = (...args) => raster(shapes(...args));
