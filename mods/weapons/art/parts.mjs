// Which parts each weapon has, where they meet, and where the hand takes them.
export const types = {
    sword: { blades: ['straight_blade', 'cleaver_blade'], handles: ['short_grip', 'long_grip'], socket: 14 },
    dagger: { blades: ['shiv_blade', 'hook_blade'], handles: ['short_grip', 'long_grip'], socket: 18 },
    hammer: { blades: ['maul_head', 'grave_slab'], handles: ['long_handle', 'short_haft'], socket: 32 },
};
// How far below the socket the hand takes each handle.
export const grips = { short_grip: 5, long_grip: 6, long_handle: 22, short_haft: 13 };
// A handle that brings the head lower, in whole pixels of the big picture along the diagonal.
export const lower = { short_haft: 4 };

// The kinds in metal and arcane, by the names of their items. Every handle ends 3.4 units wide at
// the socket and every head begins with a collar or guard over that, so that any two fit. `side` is
// how far the haft is moved to the back, to leave the front to a long blade; len is what of the
// handle shows, grip how far below the socket the hand is.
export const kinds = {
    dagger: { head: 'short', handle: 'short', socket: 17, len: 10, grip: 5 },
    sword: { head: 'straight', handle: 'short', socket: 14, len: 9.4, grip: 5 },
    sickle: { head: 'scythe', handle: 'short', socket: 20, side: 3, len: 13, grip: 8 },
    hatchet: { head: 'axe', handle: 'short', socket: 25, side: 2, len: 20, grip: 13 },
    mace: { head: 'hammer', handle: 'short', socket: 21, len: 16.4, grip: 9 },
    spear: { head: 'short', handle: 'long', socket: 30, len: 26, grip: 17 },
    greatsword: { head: 'straight', handle: 'long', socket: 18, len: 14, grip: 7, sword: true },
    scythe: { head: 'scythe', handle: 'long', socket: 32, side: 6, len: 25, grip: 17 },
    battle_axe: { head: 'axe', handle: 'long', socket: 27, side: 1.5, len: 23, grip: 14 },
    hammer: { head: 'hammer', handle: 'long', socket: 26, len: 21.6, grip: 14 },
};
// Our heads by class and handles by length. The first is the plain one.
export const heads = {
    straight: ['straight_blade', 'cleaver_blade'],
    short: ['shiv_blade', 'hook_blade'],
    scythe: ['scythe_blade', 'reaping_hook'],
    axe: ['axe_head', 'twin_axe'],
    hammer: ['maul_head', 'grave_slab'],
};
export const hafts = { short: ['short_grip', 'long_grip'], long: ['long_handle', 'short_haft'] };
