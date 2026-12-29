// The metals: their colors and the line each belongs to. A color is changed here and nowhere else.
//
// ramp: seven steps, from the deepest shade to the shine. odd: what else is in it, such as light or a burnt skin.
// cloth: what is worn with it. spark: the light of the metal, where our weapons ask for one.
//
// The three lines are told apart by how things are made, so that it works without colors too:
//   steady    lies level, is cut square, closes with one heavy piece in the middle
//   quick     leans one way, and its ends run out behind
//   reckless  is torn and uneven, and something always stands off
import { png } from '../../mob-affixes/art/scripts/lib.mjs';
const hex = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));

export const metals = {
    // On the way to diamond.
    copper: { ramp: ['#20100B', '#482216', '#743A26', '#A15539', '#C67955', '#E3A680', '#FADAC0'], odd: ['#1E3A34', '#3F6E60'] },
    tin: { ramp: ['#191918', '#383733', '#5C5A52', '#838076', '#AAA698', '#CDCABB', '#F0EFE3'], odd: ['#2A2A26'] },
    bronze: { ramp: ['#1A0F09', '#3A2110', '#5F3B1C', '#87592B', '#AF7F40', '#D3AA68', '#F3DCA6'], odd: ['#23382F', '#3E5E4C'] },
    silver: { ramp: ['#14161F', '#2C3244', '#505970', '#7B869D', '#A6B1C5', '#D0D8E4', '#FAFCFF'], odd: ['#1B1A20'] },
    steel: { ramp: ['#0C0E13', '#1E232C', '#353C49', '#545E6F', '#7A8597', '#A5B0BF', '#DCE3EA'], odd: ['#15181E'] },

    // Vanilla's, only for what we build of them.
    netherite: { ramp: ['#0A0809', '#191416', '#2B2427', '#40383B', '#5C5253', '#857977', '#BEB1AC'], odd: ['#141012'] },

    // Cooled as slivers, all of them leaning like sleet.
    cobalt: { line: 'quick', ramp: ['#080B1A', '#141D3A', '#243560', '#3A5488', '#5F80B0', '#9CB6D6', '#E6EFF8'], odd: ['#0F1430', '#1C2A5C'], cloth: [62, 72, 100] },
    // Beaten into leaves so thin that one sees the next behind it.
    wraithsteel: { line: 'quick', ramp: ['#0A0D16', '#1A2130', '#303B4E', '#4D5C71', '#76889A', '#A8B8C2', '#E6F0F2'], odd: ['#1E343A', '#3F6A72', '#79AAB0', '#C0DEDE'], cloth: [84, 94, 104] },
    // Iron that took a million years to cool, grown in long crossing blades under a burnt skin.
    skyiron: { line: 'quick', ramp: ['#121216', '#26272D', '#43454D', '#686B72', '#92958F', '#C1BFB2', '#F1ECDA'], odd: ['#17110F', '#2C211C', '#48372D', '#6C5542'], cloth: [92, 84, 78] },

    // Vessels, thick as fingers, that ran through the rock.
    bloodiron: { line: 'reckless', ramp: ['#120405', '#300D10', '#571A1D', '#86302F', '#B5564B', '#DD917F', '#F8D2C0'], odd: ['#1E0507', '#6E1420', '#B42C36'], cloth: [78, 48, 46] },
    // Torn along those vessels, and stapled shut.
    wrathsteel: { line: 'reckless', ramp: ['#0A0708', '#1B1416', '#32282B', '#4F4145', '#746365', '#A18E8B', '#DACBC4'], odd: ['#2A060C', '#5C0E1A', '#98192B', '#D0555E'], cloth: [64, 52, 54] },
    // The black itself is the metal, and light only shows along its edge.
    eclipse: { line: 'reckless', ramp: ['#030305', '#0C0A0F', '#17141B', '#25212B', '#393440', '#575061', '#857C8B'], odd: ['#4A3A33', '#A08A6C', '#E8D9B4', '#FFFDF2'], cloth: [50, 45, 57], spark: '#E8D9B4' },

    // It crystallizes as hollow, stepped cubes, one in the other and through each other.
    riftsteel: { line: 'steady', ramp: ['#08090C', '#11171A', '#1D2829', '#2F403D', '#4C6159', '#8C9A86', '#E6E8CC'], odd: ['#121418', '#20242B', '#333944', '#525B66', '#808A90'], cloth: [66, 74, 70] },
};
for (const m of Object.values(metals)) { m.ramp = m.ramp.map(hex); m.odd = m.odd.map(hex); }

/** The metals that change how one plays, each with weapons and armor of its own, line by line. */
export const played = ['cobalt', 'wraithsteel', 'skyiron', 'bloodiron', 'wrathsteel', 'eclipse', 'riftsteel'];
export const hexOf = (c) => `#${c.map((v) => Math.round(v).toString(16).padStart(2, '0')).join('').toUpperCase()}`;
/** The color of a character in a drawing: 0 to 4 from outline to shine, a and on for what else is in the metal. */
export const colorOf = (metal, c) => {
    const m = typeof metal === 'string' ? metals[metal] : metal, i = '01234'.indexOf(c), s = i < 0 ? m.odd['abcde'.indexOf(c)] : m.ramp.length === 5 ? m.ramp[i] : m.ramp[[0, 2, 3, 5, 6][i]];
    if (!s) throw Error(`no color ${c}`);
    return typeof s === 'string' ? hex(s) : s;
};

/** The eight colors of a trim: the ramp from light to dark. */
export const trim = (id) => {
    // Wrathsteel shows its hot veins against the dark plate.
    const { ramp, odd } = metals[id], colors = id === 'wrathsteel' ? odd : ramp;
    const last = colors.length - 1, px = new Uint8Array(32);
    for (let i = 0; i < 8; i++) {
        const at = last * (7 - i) / 7, low = Math.floor(at), a = colors[low], b = colors[Math.ceil(at)];
        px.set([...a.map((c, k) => Math.round(c + (b[k] - c) * (at - low))), 255], i * 4);
    }
    return png(8, 1, px);
};
