// node sheets.mjs [1 2 3 4]: the pictures for the owner, into OUT.
import { member, NAMES } from './cast.mjs';
import { dress } from './figure.mjs';
import { gear, hold } from './gear.mjs';
import { borrowedFace, illagerToday, longCoat, piglin, piglinToday, player } from './people.mjs';
import { pose } from './poses.mjs';
import { close, page, row } from './view.mjs';

const which = process.argv.slice(2), wanted = (n) => !which.length || which.includes(n);
const four = (...g) => gear(...(g.length === 1 ? [g[0], g[0], g[0], g[0]] : g)), of = (n, f) => four([n, f]);
const SETS = [['No armor', gear()], ['Leather', four('leather')], ['Iron', four('iron')], ['Diamond', four('diamond')], ['Netherite', four('netherite')], ['Ours: wrap', of('wrap_metal', 2)], ['Ours: mail', of('mail_metal', 3)], ['Ours: bone', of('plate_bone', 4)], ['Ours: plate', of('plate_metal', 5)], ['Ours: arcane', of('wrap_arcane', 5)]];
const P5 = ['plate_metal', 5], fig = (make, g, label, p = 'stand', o = {}) => ({ m: dress(make, g), label, pose: pose[p], ...o });
const armed = (make, g, label) => ({ ...fig(make, g, label, 'strike', { yaw: 225 }), m: dress(make, g, (m) => hold(m, 'r', 'sword', 'iron')) });
const line = (make, first, o = {}) => row([...(first ? [fig(player, gear(), 'Player')] : []), ...SETS.map(([l, g]) => fig(make, g, l))], { scale: 9, gap: 5.5, yaw: 206, ...o });
const face = (make, g, label, yaw = 206) => close(dress(make, g), [0, 27.5, -2], { W: 390, H: 380, scale: 19, yaw, label });
const moves = (make) => [row([fig(make, gear(), 'Walking', 'walk', { yaw: 250 }), fig(make, four('iron'), 'in iron', 'walk', { yaw: 250 }), fig(make, of(...P5), 'in plate', 'walk', { yaw: 250 }), armed(make, gear(), 'Striking'), armed(make, of('mail_metal', 3), 'in mail'), fig(make, gear(), 'Kneeling', 'kneel', { yaw: 235 }), fig(make, of('plate_bone', 4), 'in bone', 'kneel', { yaw: 235 })], { scale: 9, gap: 6 })];

if (wanted('1')) page('1-illager-body.png', 'The illager: a body that wears any armor', ['Same height, arms, legs and joints as a player, so every armor fits: vanilla (redrawn here in our own pixels) and ours.'], [
    { head: "Today: the game's own shape in armor", note: ['The robe is deeper than a chestplate and comes through it. The head is too tall for a helmet.'], strips: [line(illagerToday, true, { scale: 7 })] },
    { head: 'A   The Long Coat', note: ['Closest to the illager you know. Wrong about him: he never shuts his eyes, and his hands are a joint too long.'], strips: [line(longCoat, true)] },
    { head: 'B   The Borrowed Face', note: ['A thin body in a hood. Wrong about him: the face is of tallow and was somebody else\'s. In a closed helmet he laces it on outside.'], strips: [line(borrowedFace, true)] },
    { head: 'Faces', strips: [face(longCoat, gear(), 'A'), face(longCoat, four('iron'), 'A, iron'), face(longCoat, of(...P5), 'A, closed: a slot for the nose', 212), face(borrowedFace, gear(), 'B'), face(borrowedFace, four('iron'), 'B, iron'), face(borrowedFace, of(...P5), 'B, closed: face outside', 212)] },
    { head: 'How the robe gets out of the way', note: ['The robe is not one tube any more. Collar and cuffs go under a chestplate, the two front tails under leggings. The back tail stays outside, unless the armor brings a cloth of its own.'], strips: [
        row([fig(longCoat, gear(), 'Whole coat'), fig(longCoat, gear(null, 'iron'), 'Chestplate'), fig(longCoat, gear(null, null, 'iron'), 'Leggings'), fig(longCoat, four('iron'), 'All of it'), fig(longCoat, gear(), 'From behind', 'stand', { yaw: 28 }), fig(longCoat, four('iron'), 'iron', 'stand', { yaw: 28 }), fig(longCoat, of(...P5), 'plate', 'stand', { yaw: 28 }), fig(longCoat, of('mail_metal', 3), 'mail, walking', 'walk', { yaw: 60 })], { scale: 9, gap: 8, yaw: 206 })] },
    { head: 'A in motion: bent elbows and knees', strips: moves(longCoat) },
    { head: 'B in motion', strips: moves(borrowedFace) },
]);
if (wanted('2')) page('2-piglin-body.png', 'The piglin: armor made for somebody else', ['It saws holes for its ears and its snout. So a piglin stays a piglin in every helmet.'], [
    { head: 'Today', note: ['Vanilla armor nearly fits. Ours does not: the head is two pixels too broad, cheeks and ears come through the plates, closed helmets swallow the snout.'], strips: [line(piglinToday, true, { scale: 7 })] },
    { head: 'Repaired', note: ["The skull is a player's. Jowls and brow make it broad and go away under a helmet. The snout reaches as far as the visor is deep."], strips: [line(piglin, true)] },
    { head: 'Heads, today and repaired', strips: [[piglinToday, gear(), 'Today'], [piglin, gear(), 'Repaired'], [piglinToday, of('mail_metal', 3), 'Today, mail'], [piglin, of('mail_metal', 3), 'Repaired, mail'], [piglinToday, of(...P5), 'Today, plate'], [piglin, of(...P5), 'Repaired, plate']].map(([m, g, l]) => face(m, g, l, 218)) },
    { strips: [[piglinToday, four('iron'), 'Today, iron'], [piglin, four('iron'), 'Repaired, iron'], [piglinToday, of('plate_bone', 4), 'Today, bone'], [piglin, of('plate_bone', 4), 'Repaired, bone'], [piglinToday, of('wrap_arcane', 5), 'Today, arcane'], [piglin, of('wrap_arcane', 5), 'Repaired, arcane']].map(([m, g, l]) => face(m, g, l, 218)) },
    { head: 'In motion: bent elbows and knees', strips: moves(piglin) },
]);

const TEXT = {
    guard: ['Guard', 'Carries the door of a house that is gone, and still stands before it.', 'stands dead still beside a doorway, facing the wall, one hand on the wood.'],
    marksman: ['Marksman', 'Trusts only the strip of veil on his longest shaft. It lifts before he shoots.', 'aims for minutes at the place where somebody will come in.'],
    miner: ['Miner', 'His light hangs beside his face on a rod, as a deep fish has it. In the dark you see it first and walk towards it.', 'knocks on the rock and waits for an answer.'],
    flier: ['Flier', 'Wears wings on bones that are not his own. They take the place of a chestplate, so his chest is always open.', 'hangs from a beam by his knees, arms crossed, wings shut.'],
    brewer: ['Brewer', 'Bottles on a yoke. One has an eye in it, and it turns after you before he does.', 'holds a bottle to his ear and listens.'],
    butcher: ['Butcher', 'Apron down to the hooves, a rack of hooks. They are all clean. One holds a boot.', 'wipes a clean blade, over and over, with its back to you.'],
    royal: ['Royal guard', 'Bears an empty crown. Its ears are cut off, so that it cannot tell what is said at the throne.', 'does not move at all, until you are nearer to the throne than it is.'],
};
if (wanted('3')) {
    const block = (n, o = {}) => ({ ...row([{ ...member(n, 'poor'), label: 'Poor gear', ...o }, { ...member(n, 'strong'), label: 'Strong gear', ...o }], { scale: 9, gap: 5, H: 60, yaw: 207 }), cap: `<b>${TEXT[n][0]}</b>${TEXT[n][1]}<br><i>Before you are noticed: ${TEXT[n][2]}</i>` });
    const hang = member('flier', 'poor', { pose: pose.hanging, held: false, beam: true }), fly = member('flier', 'strong', { spread: 1, pose: pose.flying });
    page('3-occupations.png', 'Seven occupations', ['Armor and weapons are drawn by chance from the whole loot pool. Only what is carried on the back (the apron too) always belongs to the occupation.', 'Weapons are simple stand-ins. The first five are shown on illagers, the last two on piglins; each fits on both.'], [
        { strips: [row([fig(player, gear(), 'Player')], { scale: 9, H: 60, yaw: 207 }), ...['guard', 'marksman', 'miner'].map((n) => block(n))], cap: 250 },
        { strips: [block('flier'), row([{ ...hang, label: 'Waiting', lift: 13 }, { ...fly, label: 'In flight', lift: 16, yaw: 200 }], { scale: 9, gap: 5, H: 60, yaw: 207 }), block('brewer')], cap: 250 },
        { strips: [block('butcher'), block('royal'), row([{ ...member('guard', 'strong'), yaw: 30, label: '' }, { ...member('brewer', 'poor'), yaw: 25, label: 'From behind' }, { ...member('royal', 'strong'), yaw: 30, label: '' }], { scale: 9, gap: 5, H: 60 })], cap: 250 },
    ]);
}
if (wanted('4')) {
    // 20 blocks away on a screen 1080 pixels high at the game's normal field of view, a pixel of the model is this large.
    const real = (1080 / 2 / Math.tan((35 * Math.PI) / 180) / 20 / 16) * 0.9375, name = (n) => TEXT[n][0];
    const cast = (kit, o = {}) => [fig(player, gear(), 'Player'), ...NAMES.map((n) => ({ ...member(n, kit, o), label: name(n) }))], opt = { gap: 9, yaw: 200, min: 24 };
    const other = (kit) => NAMES.map((n) => ({ ...member(n, kit, { who: ['butcher', 'royal'].includes(n) ? longCoat : piglin }), label: name(n) }));
    page('4-from-20-blocks-and-at-night.png', 'From 20 blocks, and at night', [`Computed for a screen of 1080 lines and the normal field of view: a player is ${Math.round(32 * real)} pixels tall there.`], [
        { head: 'Outlines: poor gear above, strong gear below', strips: [row(cast('poor'), { ...opt, scale: 6, mode: 'black' })] },
        { strips: [row(cast('strong'), { ...opt, scale: 6, mode: 'black' })] },
        { head: 'As large as at 20 blocks', strips: [row(cast('poor').map((i) => ({ ...i, label: '' })), { ...opt, scale: real }), row(cast('strong').map((i) => ({ ...i, label: '' })), { ...opt, scale: real })] },
        { head: 'The same pixels, three times as large', strips: [row(cast('strong'), { ...opt, scale: real, show: 3 })] },
        { head: 'Night: lamp and bottles have light of their own (the violet is our arcane armor)', strips: [row(cast('strong'), { ...opt, scale: 6, mode: 'night' })] },
        { head: 'Night at 20 blocks, three times as large', strips: [row(cast('poor'), { ...opt, scale: real, show: 3, mode: 'night' })] },
        { head: 'The same things on the other people', strips: [row(other('poor'), { ...opt, scale: 6 })] },
    ]);
}
