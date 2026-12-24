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
