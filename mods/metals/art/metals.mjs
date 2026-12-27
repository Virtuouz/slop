// The metals: their colors, and the one idea that shows in ore, ingot, blade and armor alike.
//
// The three lines are told apart by how they are drawn, so that it works without colors too:
//   steady    right angles: facets, slabs, steps
//   quick     everything leans one way, like something rushing past
//   reckless  round and branching: veins, wounds, a hole
// A ramp runs from outline to shine in five steps, as those of the weapons do.
export const metals = {
    tin: { line: 'gate', ramp: ['#1B1B1B', '#4B4A46', '#827F76', '#B9B6A8', '#EDEBDC'] },
    bronze: { line: 'gate', ramp: ['#20120B', '#563217', '#8E5B28', '#C08E44', '#EBC985'] },
    silver: { line: 'gate', ramp: ['#171924', '#4B5268', '#8A94AC', '#C6CFDE', '#FAFCFF'] },
    steel: { line: 'gate', ramp: ['#0E1016', '#2B313D', '#566072', '#8894A6', '#C6D0DB'] },

    diamond: { line: 'steady', level: 1, ramp: ['#0A2830', '#1B626E', '#3BA5AC', '#84DCD6', '#E6FFFB'], more: { k: '#0F3F4A' } },
    netherite: { line: 'steady', level: 2, ramp: ['#0C090B', '#282124', '#463B3F', '#6C5D5F', '#A39190'], more: { k: '#171215' } },
    // Steps that lead down into it, one inside the other, each blow another one.
    enderite: { line: 'steady', level: 3, ramp: ['#04110F', '#0F2F2B', '#27594F', '#5F9F88', '#CDEBCB'], more: { k: '#020807', w: '#F0FFE2' } },

    // Slivers like driven sleet.
    cobalt: { line: 'quick', level: 1, ramp: ['#0A0E24', '#1C2A5C', '#36519C', '#7898D4', '#DCEAFF'], more: { k: '#0F1838' } },
    // Every edge has a second one beside it, where it has just been.
    wraithsteel: { line: 'quick', level: 2, ramp: ['#0A0E1A', '#222C42', '#445470', '#8499B2', '#DCE8F0'], more: { k: '#121829', g: '#9CD3DE', h: '#4F8494' } },
    // Points with long tails, still falling.
    starmetal: { line: 'quick', level: 3, ramp: ['#050609', '#10131E', '#222737', '#434B63', '#8A95B2'], more: { k: '#030407', a: '#5C5749', b: '#A89B78', c: '#E6D9AE', w: '#FFFBEA' } },

    // Vessels that still run through the rock.
    bloodiron: { line: 'reckless', level: 1, ramp: ['#170506', '#421114', '#7E2428', '#BE5A4E', '#F0B8A2'], more: { k: '#260A0C', v: '#D23A3A' } },
    // Torn along its veins and hammered shut.
    wrathsteel: { line: 'reckless', level: 2, ramp: ['#0A0708', '#221A1D', '#3D2F33', '#665155', '#A98F8B'], more: { k: '#120A0C', q: '#5E0B1B', v: '#B5142F', w: '#F2697A' } },
    // Bleached, but for the round holes where the sun was.
    eclipse: { line: 'reckless', level: 3, ramp: ['#231A14', '#665239', '#A68D63', '#D9C797', '#FFF8DC'], more: { k: '#030205', q: '#120D16', r: '#8F6F3C' } },
};
export const steps = ['0', '1', '2', '3', '4'];
/** The color of a character in a drawing: a step of the ramp, or one of the metal's own. */
export const colorOf = (metal, c) => {
    const m = typeof metal === 'string' ? metals[metal] : metal, s = m.more?.[c] ?? m.ramp[c];
    if (!s) throw Error(`no color ${c}`);
    return [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));
};
