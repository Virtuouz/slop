// Who wears and holds what on the pictures: each occupation with poor and with strong gear, as it might be drawn.
import { dress } from './figure.mjs';
import { gear, hold } from './gear.mjs';
import { wood } from './paint.mjs';
import { longCoat, piglin } from './people.mjs';
import { pose } from './poses.mjs';
import { apron, door, lamp, quiver, standard, wings, yoke } from './trades.mjs';

const T = {
    guard: { who: longCoat, own: door, poor: [['leather', null, null, null], ['spear', 'wood']], strong: [[['plate_metal', 5], ['plate_metal', 4], ['plate_metal', 4], 'netherite'], ['halberd', 'netherite']] },
    marksman: { who: longCoat, own: quiver, poor: [[null, 'leather', null, 'leather'], ['crossbow', 'wood']], strong: [[['wrap_arcane', 4], ['mail_arcane', 4], ['wrap_arcane', 3], ['wrap_arcane', 4]], ['crossbow', 'diamond']] },
    miner: { who: longCoat, own: lamp, poor: [['iron', null, 'leather', null], ['pick', 'wood']], strong: [['diamond', ['plate_metal', 3], 'diamond', ['plate_metal', 4]], ['pick', 'diamond']] },
    flier: { who: longCoat, own: wings, poor: [[null, null, null, 'leather'], ['sword', 'wood']], strong: [[['mail_bone', 5], null, ['plate_bone', 5], ['plate_bone', 4]], ['sword', 'diamond']] },
    brewer: { who: longCoat, own: yoke, poor: [[null, null, null, 'leather'], ['flask', 'wood']], strong: [[['wrap_metal', 5], ['wrap_arcane', 5], ['wrap_arcane', 4], 'netherite'], ['flask', 'wood']] },
    butcher: { who: piglin, own: apron, poor: [[null, null, 'leather', 'leather'], ['cleaver', 'iron']], strong: [[['plate_bone', 4], ['plate_bone', 5], ['mail_bone', 3], 'netherite'], ['cleaver', 'netherite']] },
    royal: { who: (fit) => piglin(fit, { ears: false }), own: standard, poor: [['gold', 'iron', 'gold', 'iron'], ['spear', 'gold']], strong: [[['plate_metal', 5], ['plate_metal', 5], ['plate_metal', 5], ['plate_metal', 5]], ['halberd', 'gold']] },
};
export const NAMES = Object.keys(T);
/** One of them. o: who (another body), own (false: without its own thing), pose, or anything its own thing takes. */
export function member(name, kit, o = {}) {
    const t = T[name], [worn, held] = t[kit];
    const own = o.own === false ? null : t.own, who = o.who ?? t.who;
    const m = dress(who, gear(...worn), (b, fit) => { own?.(b, fit, o); if (o.beam) b.bone('beam', 'root', [0, 5, 0]).box('beam', [0, 6.4, 3.4], [34, 3, 3], wood([98, 74, 54])); if (o.held !== false) hold(b, 'r', ...held, { slide: ['spear', 'halberd'].includes(held[0]) ? 0.5 : held[0] === 'pick' ? 3.5 : 0 }); });
    const p = o.pose ?? pose[name];
    // The apron is pushed by whichever knee is further forward.
    return { m, pose: { ...p, apron: { r: [Math.max(p.leg_r?.r?.[0] ?? 0, p.leg_l?.r?.[0] ?? 0, 0) * 0.9, 0, 0] } } };
}
